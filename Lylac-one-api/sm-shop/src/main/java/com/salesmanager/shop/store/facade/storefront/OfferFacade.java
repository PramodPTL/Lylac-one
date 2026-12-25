package com.salesmanager.shop.store.facade.storefront;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.salesmanager.core.business.repositories.storefront.offer.StoreOfferRepository;
import com.salesmanager.core.business.services.catalog.category.CategoryService;
import com.salesmanager.core.business.services.storefront.StorefrontFeatures;
import com.salesmanager.core.business.services.storefront.offer.StoreOfferService;
import com.salesmanager.core.model.catalog.category.Category;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.storefront.offer.StoreOffer;
import com.salesmanager.shop.model.storefront.offer.PersistableOffer;
import com.salesmanager.shop.model.storefront.offer.ReadableOffer;
import com.salesmanager.shop.model.storefront.offer.ReadableOfferList;
import com.salesmanager.shop.model.storefront.offer.ReadablePublicOffer;
import com.salesmanager.shop.store.api.exception.ConflictException;
import com.salesmanager.shop.store.api.exception.FeatureOffException;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;
import com.salesmanager.shop.store.api.exception.ServiceRuntimeException;

/**
 * The pharmacy's offers (storefront plan R3, §11.3): a live list for shoppers, and a list, form
 * and "end now" for staff. Every offer is the store's own; another store's answers 404. Money
 * fields lock once an offer has been used. Every route answers 404 while the offers switch is off.
 */
@Component
public class OfferFacade {

	private static final Pattern CODE = Pattern.compile("[A-Z0-9]{3,20}");
	private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
	private static final BigDecimal MAX_PERCENT = BigDecimal.valueOf(90);

	private final StoreOfferRepository offers;
	private final StoreOfferService service;
	private final CategoryService categories;
	private final StorefrontFeatures features;

	public OfferFacade(StoreOfferRepository offers, StoreOfferService service, CategoryService categories,
			StorefrontFeatures features) {
		this.offers = offers;
		this.service = service;
		this.categories = categories;
		this.features = features;
	}

	/** Refuses every offer route while the switch is off (ADR 0044). */
	public void requireOn() {
		if (!features.offers()) {
			throw new FeatureOffException();
		}
	}

	@Transactional(readOnly = true)
	public List<ReadablePublicOffer> live(MerchantStore store) {
		requireOn();
		Instant now = Instant.now();
		return offers.listByStatus(store.getId(), StoreOffer.Status.ACTIVE).stream()
				.filter(o -> live(o, now))
				.map(o -> new ReadablePublicOffer(o.getCode(), o.getTitle(), o.getTerms(), o.getKind().name(),
						o.getValue(), o.getMinOrder(), o.getMaxDiscount(), minute(o.getEndsAt()),
						new ArrayList<>(o.getCategoryIds()), o.getCustomerLimit() != null))
				.toList();
	}

	@Transactional(readOnly = true)
	public ReadableOfferList list(MerchantStore store, String status, int page, int count) {
		requireOn();
		PageRequest request = PageRequest.of(Math.max(0, page), Math.min(50, Math.max(1, count)));
		Page<StoreOffer> found = StringUtils.isBlank(status)
				? offers.findByMerchantIdOrderByIdDesc(store.getId(), request)
				: offers.findByMerchantIdAndStatusOrderByIdDesc(store.getId(), status(status), request);
		ReadableOfferList list = new ReadableOfferList();
		found.forEach(o -> list.getOffers().add(readable(o)));
		list.setRecordsTotal(found.getTotalElements());
		list.setTotalPages(found.getTotalPages());
		list.setNumber(list.getOffers().size());
		return list;
	}

	@Transactional(readOnly = true)
	public ReadableOffer get(MerchantStore store, Long id) {
		requireOn();
		return readable(own(store, id));
	}

	@Transactional
	public ReadableOffer create(MerchantStore store, PersistableOffer body) {
		requireOn();
		StoreOffer offer = new StoreOffer();
		offer.setMerchantId(store.getId());
		offer.setCreatedAt(Instant.now());
		apply(store, offer, body, true);
		offer.setStatus(body.getStatus() == null ? StoreOffer.Status.ACTIVE : status(body.getStatus()));
		offer.setUpdatedAt(Instant.now());
		return readable(offers.save(offer));
	}

	@Transactional
	public ReadableOffer update(MerchantStore store, Long id, PersistableOffer body) {
		requireOn();
		StoreOffer offer = own(store, id);
		if (offer.getUsedCount() > 0 && moneyChanged(store, offer, body)) {
			throw new ConflictException("OFFER_LOCKED",
					"This offer has been used, so its code, value, minimum, maximum and categories cannot change. End it and create a new one.");
		}
		apply(store, offer, body, false);
		if (body.getStatus() != null) {
			offer.setStatus(status(body.getStatus()));
		}
		offer.setUpdatedAt(Instant.now());
		return readable(offers.save(offer));
	}

	private StoreOffer own(MerchantStore store, Long id) {
		return offers.findByIdAndMerchantId(id, store.getId())
				.orElseThrow(() -> new ResourceNotFoundException("Offer not found"));
	}

	private boolean moneyChanged(MerchantStore store, StoreOffer offer, PersistableOffer body) {
		String code = StringUtils.upperCase(StringUtils.trimToNull(body.getCode()));
		return (code != null && !code.equals(offer.getCode()))
				|| (body.getKind() != null && !body.getKind().trim().equalsIgnoreCase(offer.getKind().name()))
				|| (body.getValue() != null && body.getValue().compareTo(offer.getValue()) != 0)
				|| !sameAmount(body.getMinOrder(), offer.getMinOrder())
				|| !sameAmount(body.getMaxDiscount(), offer.getMaxDiscount())
				|| (body.getCategoryIds() != null && !new LinkedHashSet<>(body.getCategoryIds()).equals(offer.getCategoryIds()));
	}

	private static boolean sameAmount(BigDecimal a, BigDecimal b) {
		return a == null ? b == null : b != null && a.compareTo(b) == 0;
	}

	/** Checks every field (400 naming the first problem) and copies it onto the offer. */
	private void apply(MerchantStore store, StoreOffer offer, PersistableOffer body, boolean creating) {
		if (body == null) {
			throw bad("Send the offer.");
		}
		String code = StringUtils.upperCase(StringUtils.trimToEmpty(body.getCode()));
		if (!CODE.matcher(code).matches()) {
			throw bad("The code is 3 to 20 capital letters and digits.");
		}
		service.find(store, code).filter(other -> !Objects.equals(other.getId(), offer.getId())).ifPresent(other -> {
			throw new ConflictException("Another offer of this pharmacy already uses the code " + code + ".");
		});
		String title = StringUtils.trimToEmpty(body.getTitle());
		if (title.isEmpty() || title.length() > 80) {
			throw bad("The title is 1 to 80 characters.");
		}
		String terms = StringUtils.trimToNull(body.getTerms());
		if (terms != null && terms.length() > 500) {
			throw bad("The terms are at most 500 characters.");
		}
		StoreOffer.Kind kind;
		try {
			kind = StoreOffer.Kind.valueOf(StringUtils.trimToEmpty(body.getKind()).toUpperCase());
		} catch (IllegalArgumentException e) {
			throw bad("The kind is PERCENT or FLAT.");
		}
		BigDecimal value = body.getValue();
		if (value == null || value.signum() <= 0 || value.scale() > 2) {
			throw bad("The value is above 0, with at most 2 decimals.");
		}
		if (kind == StoreOffer.Kind.PERCENT && value.compareTo(MAX_PERCENT) > 0) {
			throw bad("A percent offer is at most 90%.");
		}
		if (body.getMinOrder() != null && (body.getMinOrder().signum() < 0 || body.getMinOrder().scale() > 2)) {
			throw bad("The minimum order is 0 or more, with at most 2 decimals.");
		}
		if (body.getMaxDiscount() != null && (body.getMaxDiscount().signum() <= 0 || body.getMaxDiscount().scale() > 2)) {
			throw bad("The maximum discount is above 0, with at most 2 decimals.");
		}
		Instant starts = instant(body.getStartsAt(), "start");
		Instant ends = instant(body.getEndsAt(), "end");
		if (!ends.isAfter(starts)) {
			throw bad("The end is after the start.");
		}
		if (body.getTotalLimit() != null && body.getTotalLimit() < 1) {
			throw bad("The total limit is 1 or more.");
		}
		if (body.getTotalLimit() != null && body.getTotalLimit() < offer.getUsedCount()) {
			throw bad("The total limit cannot be below the " + offer.getUsedCount() + " uses so far.");
		}
		if (body.getCustomerLimit() != null && body.getCustomerLimit() < 1) {
			throw bad("The limit per customer is 1 or more.");
		}
		Set<Long> categoryIds = new LinkedHashSet<>(body.getCategoryIds() == null ? List.of() : body.getCategoryIds());
		for (Long id : categoryIds) {
			Category category = id == null ? null : categories.getById(id, store.getId());
			if (category == null) {
				throw bad("A chosen category is not one of this pharmacy's.");
			}
		}
		offer.setCode(code);
		offer.setTitle(title);
		offer.setTerms(terms);
		offer.setKind(kind);
		offer.setValue(value);
		offer.setMinOrder(body.getMinOrder());
		offer.setMaxDiscount(body.getMaxDiscount());
		offer.setStartsAt(starts);
		offer.setEndsAt(ends);
		offer.setTotalLimit(body.getTotalLimit());
		offer.setCustomerLimit(body.getCustomerLimit());
		offer.getCategoryIds().clear();
		offer.getCategoryIds().addAll(categoryIds);
	}

	private static StoreOffer.Status status(String value) {
		try {
			return StoreOffer.Status.valueOf(value.trim().toUpperCase());
		} catch (IllegalArgumentException e) {
			throw bad("The status is ACTIVE or ENDED.");
		}
	}

	private static Instant instant(String value, String which) {
		try {
			return LocalDateTime.parse(StringUtils.trimToEmpty(value), MINUTE).atZone(StoreOfferService.INDIA).toInstant();
		} catch (DateTimeParseException e) {
			throw bad("Give the " + which + " as India time, for example 2027-01-31T23:59.");
		}
	}

	static String minute(Instant instant) {
		return instant == null ? null : MINUTE.format(LocalDateTime.ofInstant(instant, StoreOfferService.INDIA));
	}

	static boolean live(StoreOffer o, Instant now) {
		return o.getStatus() == StoreOffer.Status.ACTIVE && !now.isBefore(o.getStartsAt())
				&& now.isBefore(o.getEndsAt().plusSeconds(60))
				&& (o.getTotalLimit() == null || o.getUsedCount() < o.getTotalLimit());
	}

	private static ReadableOffer readable(StoreOffer o) {
		ReadableOffer r = new ReadableOffer();
		r.setId(o.getId());
		r.setCode(o.getCode());
		r.setTitle(o.getTitle());
		r.setTerms(o.getTerms());
		r.setKind(o.getKind().name());
		r.setValue(o.getValue());
		r.setMinOrder(o.getMinOrder());
		r.setMaxDiscount(o.getMaxDiscount());
		r.setStartsAt(minute(o.getStartsAt()));
		r.setEndsAt(minute(o.getEndsAt()));
		r.setTotalLimit(o.getTotalLimit());
		r.setCustomerLimit(o.getCustomerLimit());
		r.setCategoryIds(new ArrayList<>(o.getCategoryIds()));
		r.setStatus(o.getStatus().name());
		r.setUsedCount(o.getUsedCount());
		r.setLocked(o.getUsedCount() > 0);
		r.setLive(live(o, Instant.now()));
		return r;
	}

	private static ServiceRuntimeException bad(String message) {
		return new ServiceRuntimeException("400", message);
	}
}
