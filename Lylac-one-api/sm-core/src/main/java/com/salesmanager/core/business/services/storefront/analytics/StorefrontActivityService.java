package com.salesmanager.core.business.services.storefront.analytics;

import java.sql.Date;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.hibernate.Session;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.salesmanager.core.business.exception.StorefrontRuleException;
import com.salesmanager.core.business.exception.StorefrontRuleException.Reason;
import com.salesmanager.core.model.storefront.analytics.StorefrontEvent;
import com.salesmanager.core.model.storefront.analytics.StorefrontEventTarget;

/**
 * Storefront counters (storefront plan R6, §16.3, ADR 0048). Each event adds one to a counter for
 * the store, the day in India time, the event and its target. Nothing names a person: there is no
 * customer, session, address or device, and search words are kept only when they are the name of
 * one of the store's published products, its visible categories or its brands; any other search
 * is counted without its words.
 */
@Service
public class StorefrontActivityService {

	public static final int MAX_EVENTS = 20;
	public static final int MAX_DAYS = 90;
	private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
	private static final Pattern SECTION = Pattern.compile("^[A-Za-z0-9_:-]{1,60}$");
	private static final Pattern NUMBER = Pattern.compile("^[0-9]{1,18}$");
	private static final Pattern OFFER = Pattern.compile("^[A-Za-z0-9]{3,20}$");
	private static final int TERM_LENGTH = 120;

	@PersistenceContext
	private EntityManager entityManager;

	private volatile Boolean postgres;

	/** One event from the browser: its kind and what it was about (null when it is about nothing). */
	public record EventInput(String event, String target) {
	}

	/** A counter read back for the activity page. */
	public record Count(String event, String targetType, String targetId, long count) {
	}

	private static StorefrontRuleException invalid(String code, String message) {
		return new StorefrontRuleException(Reason.INVALID, code, message);
	}

	/** Search words as they are compared and kept: trimmed, single spaces, lower case. */
	static String term(String raw) {
		if (raw == null) {
			return "";
		}
		String value = raw.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
		return value.length() > TERM_LENGTH ? "" : value;
	}

	/**
	 * Adds the events to the store's counters for today. Refuses the whole request (400) when an
	 * event or target is not one this service knows; a search whose words are not a known name is
	 * counted without them.
	 */
	@Transactional
	public int record(Integer merchantId, List<EventInput> events) {
		if (events == null || events.isEmpty()) {
			return 0;
		}
		if (events.size() > MAX_EVENTS) {
			throw invalid("EVENT_TOO_MANY", "Send at most " + MAX_EVENTS + " events at a time.");
		}
		List<StorefrontEvent> kinds = new ArrayList<>();
		Set<Long> productIds = new HashSet<>();
		Set<String> offerCodes = new HashSet<>();
		Set<String> terms = new HashSet<>();
		for (EventInput input : events) {
			StorefrontEvent kind;
			try {
				kind = StorefrontEvent.valueOf(String.valueOf(input.event()));
			} catch (IllegalArgumentException e) {
				throw invalid("EVENT_UNKNOWN", "Unknown event.");
			}
			kinds.add(kind);
			String target = input.target() == null ? "" : input.target().trim();
			switch (kind.target()) {
				case NONE -> {
					if (!target.isEmpty()) {
						throw invalid("EVENT_TARGET", "This event takes no target.");
					}
				}
				case SECTION -> require(SECTION.matcher(target).matches());
				case PRODUCT -> {
					require(NUMBER.matcher(target).matches());
					productIds.add(Long.valueOf(target));
				}
				case OFFER -> {
					require(OFFER.matcher(target).matches());
					offerCodes.add(target.toUpperCase(Locale.ROOT));
				}
				case TERM -> {
					String term = term(target);
					if (!term.isEmpty()) {
						terms.add(term);
					}
				}
			}
		}
		Set<Long> knownProducts = productIds.isEmpty() ? Set.of() : new HashSet<>(entityManager.createQuery(
				"select p.id from Product p where p.merchantStore.id = :m and p.id in :ids and p.available = true", Long.class)
				.setParameter("m", merchantId).setParameter("ids", productIds).getResultList());
		Set<String> knownOffers = offerCodes.isEmpty() ? Set.of() : new HashSet<>(entityManager.createQuery(
				"select upper(o.code) from StoreOffer o where o.merchantId = :m and upper(o.code) in :codes", String.class)
				.setParameter("m", merchantId).setParameter("codes", offerCodes).getResultList());
		Set<String> knownTerms = knownNames(merchantId, terms);

		Map<List<String>, Long> counts = new LinkedHashMap<>();
		for (int i = 0; i < events.size(); i++) {
			StorefrontEvent kind = kinds.get(i);
			String raw = events.get(i).target() == null ? "" : events.get(i).target().trim();
			String targetType = kind.target().stored();
			String targetId = switch (kind.target()) {
				case NONE -> "";
				case SECTION -> raw;
				case PRODUCT -> {
					if (!knownProducts.contains(Long.valueOf(raw))) {
						throw invalid("EVENT_TARGET", "That product is not in this store.");
					}
					yield raw;
				}
				case OFFER -> {
					String code = raw.toUpperCase(Locale.ROOT);
					if (!knownOffers.contains(code)) {
						throw invalid("EVENT_TARGET", "That offer is not in this store.");
					}
					yield code;
				}
				case TERM -> knownTerms.contains(term(raw)) ? term(raw) : "";
			};
			if (kind.target() == StorefrontEventTarget.TERM && targetId.isEmpty()) {
				targetType = "";
			}
			counts.merge(List.of(kind.name(), targetType, targetId), 1L, Long::sum);
		}
		Date day = Date.valueOf(LocalDate.now(INDIA));
		counts.forEach((key, n) -> add(merchantId, day, key.get(0), key.get(1), key.get(2), n));
		return events.size();
	}

	private static void require(boolean ok) {
		if (!ok) {
			throw invalid("EVENT_TARGET", "The event's target is not valid.");
		}
	}

	/** The words that are, ignoring case, the name of a published product, visible category or brand of the store. */
	private Set<String> knownNames(Integer merchantId, Set<String> terms) {
		Set<String> known = new HashSet<>();
		if (terms.isEmpty()) {
			return known;
		}
		String[] queries = {
				"select distinct lower(d.name) from ProductDescription d where d.product.merchantStore.id = :m"
						+ " and d.product.available = true and lower(d.name) in :terms",
				"select distinct lower(d.name) from CategoryDescription d where d.category.merchantStore.id = :m"
						+ " and d.category.visible = true and lower(d.name) in :terms",
				"select distinct lower(d.name) from ManufacturerDescription d where d.manufacturer.merchantStore.id = :m"
						+ " and lower(d.name) in :terms" };
		for (String jpql : queries) {
			known.addAll(entityManager.createQuery(jpql, String.class).setParameter("m", merchantId)
					.setParameter("terms", terms).getResultList());
		}
		return known;
	}

	private boolean postgres() {
		if (postgres == null) {
			postgres = entityManager.unwrap(Session.class).doReturningWork(connection ->
					connection.getMetaData().getDatabaseProductName().toLowerCase(Locale.ROOT).contains("postgres"));
		}
		return postgres;
	}

	private void add(Integer merchantId, Date day, String event, String targetType, String targetId, long n) {
		String sql = postgres()
				? "insert into lylac_storefront.storefront_daily_count (merchant_id, \"day\", event, target_type, target_id, count)"
						+ " values (?1, ?2, ?3, ?4, ?5, ?6) on conflict (merchant_id, \"day\", event, target_type, target_id)"
						+ " do update set count = lylac_storefront.storefront_daily_count.count + excluded.count"
				: "merge into lylac_storefront.storefront_daily_count t using (values (?1, ?2, ?3, ?4, ?5, ?6))"
						+ " s(m, d, e, tt, ti, c) on t.merchant_id = s.m and t.\"day\" = s.d and t.event = s.e"
						+ " and t.target_type = s.tt and t.target_id = s.ti"
						+ " when matched then update set count = t.count + s.c"
						+ " when not matched then insert (merchant_id, \"day\", event, target_type, target_id, count)"
						+ " values (s.m, s.d, s.e, s.tt, s.ti, s.c)";
		entityManager.createNativeQuery(sql).setParameter(1, merchantId).setParameter(2, day).setParameter(3, event)
				.setParameter(4, targetType).setParameter(5, targetId).setParameter(6, n).executeUpdate();
	}

	/** The store's counters over the last {@code days} days in India time, today included, summed by event and target. */
	@Transactional(readOnly = true)
	public List<Count> counts(Integer merchantId, int days) {
		int span = Math.max(1, Math.min(MAX_DAYS, days));
		LocalDate to = LocalDate.now(INDIA);
		LocalDate from = to.minusDays(span - 1L);
		@SuppressWarnings("unchecked")
		List<Object[]> rows = entityManager.createNativeQuery("select event, target_type, target_id, sum(count) as total"
				+ " from lylac_storefront.storefront_daily_count where merchant_id = ?1 and \"day\" between ?2 and ?3"
				+ " group by event, target_type, target_id order by total desc")
				.setParameter(1, merchantId).setParameter(2, Date.valueOf(from)).setParameter(3, Date.valueOf(to)).getResultList();
		List<Count> counts = new ArrayList<>();
		for (Object[] row : rows) {
			counts.add(new Count(String.valueOf(row[0]), String.valueOf(row[1]), String.valueOf(row[2]), ((Number) row[3]).longValue()));
		}
		return counts;
	}

	public static LocalDate today() {
		return LocalDate.now(INDIA);
	}
}
