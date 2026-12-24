package com.salesmanager.shop.store.facade.notification;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.repositories.order.OrderStatusHistoryRepository;
import com.salesmanager.core.business.services.customer.CommunicationPreferenceService;
import com.salesmanager.core.business.services.customer.CommunicationPreferenceService.Choice;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.customer.CustomerCommunicationPreference;
import com.salesmanager.core.model.customer.CustomerCommunicationPreference.Category;
import com.salesmanager.core.model.customer.CustomerCommunicationPreference.Channel;
import com.salesmanager.core.model.customer.CustomerCommunicationPreference.Source;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.orderstatus.OrderStatus;
import com.salesmanager.shop.model.customer.notification.PersistableCommunicationPreferences;
import com.salesmanager.shop.model.customer.notification.ReadableCommunicationPreferences;
import com.salesmanager.shop.model.customer.notification.ReadableOrderEvent;
import com.salesmanager.shop.model.customer.notification.ReadableOrderEventList;
import com.salesmanager.shop.store.api.exception.RestApiException;
import com.salesmanager.shop.store.api.exception.ServiceRuntimeException;

/**
 * The customer's order updates and promotional e-mail choices (customer frontend Phase 5b).
 * Order updates are derived from the orders' status history (D10: no stored feed) and list every
 * status change (N1). Choices are off unless the customer turns them on (D11), and no code here
 * sends a promotional message.
 */
@Component
public class CustomerNotificationFacade {

	/** How far back order updates go (the plan's proposed figure). */
	public static final Duration HISTORY_WINDOW = Duration.ofDays(90);
	public static final int MAX_COUNT = 100;

	/**
	 * PLACEHOLDER consent wording (decision D11: the wording is not decided and needs legal
	 * review). Kept clearly marked until approved text replaces it, with a new version.
	 */
	public static final String CONSENT_TEXT_VERSION = "placeholder-2026-12";
	public static final String CONSENT_TEXT = "[Placeholder wording, not yet approved] Send me offers and news by "
			+ "e-mail from the senders I turn on below. I can turn this off at any time. Order e-mails are always sent.";

	private final OrderStatusHistoryRepository history;
	private final MerchantStoreService stores;
	private final CommunicationPreferenceService preferences;

	public CustomerNotificationFacade(OrderStatusHistoryRepository history, MerchantStoreService stores,
			CommunicationPreferenceService preferences) {
		this.history = history;
		this.stores = stores;
		this.preferences = preferences;
	}

	/** Every status change of the customer's orders in the window, newest first, one page. */
	public ReadableOrderEventList orderEvents(Customer customer, int page, int count) {
		if (page < 0) {
			throw new RestApiException("page must be 0 or more");
		}
		if (count < 1 || count > MAX_COUNT) {
			throw new RestApiException("count must be between 1 and " + MAX_COUNT);
		}
		Date since = Date.from(Instant.now().minus(HISTORY_WINDOW));
		List<Object[]> rows = history.customerHistorySince(customer.getId(), since);
		List<Object[]> changes = new ArrayList<>();
		Long order = null;
		OrderStatus previous = null;
		for (Object[] row : rows) {
			Long orderId = ((Number) row[1]).longValue();
			OrderStatus status = (OrderStatus) row[3];
			if (!orderId.equals(order)) {
				order = orderId;
				previous = null;
			}
			// A note or the checkout comment adds a row with the same status: not a change.
			boolean changed = status != null && status != previous;
			if (status != null) {
				previous = status;
			}
			Date at = (Date) row[4];
			if (changed && at != null && !at.before(since)) {
				changes.add(row);
			}
		}
		changes.sort(Comparator.comparingLong((Object[] row) -> ((Number) row[0]).longValue()).reversed());

		ReadableOrderEventList list = new ReadableOrderEventList();
		int from = Math.min(page * count, changes.size());
		int to = Math.min(from + count, changes.size());
		Map<Integer, ReadableOrderEvent.EventStore> storeCache = new HashMap<>();
		for (Object[] row : changes.subList(from, to)) {
			ReadableOrderEvent event = new ReadableOrderEvent();
			event.setId(((Number) row[0]).longValue());
			event.setOrderId(((Number) row[1]).longValue());
			event.setStore(storeCache.computeIfAbsent((Integer) row[2], this::eventStore));
			event.setStatus(((OrderStatus) row[3]).name());
			event.setAt(Instant.ofEpochMilli(((Date) row[4]).getTime()).toString());
			list.getItems().add(event);
		}
		list.setRecordsTotal(changes.size());
		list.setNumber(list.getItems().size());
		list.setTotalPages((int) Math.ceil(changes.size() / (double) count));
		return list;
	}

	private ReadableOrderEvent.EventStore eventStore(Integer merchantId) {
		try {
			MerchantStore store = merchantId == null ? null : stores.getById(merchantId);
			return store == null ? null : new ReadableOrderEvent.EventStore(store.getCode(), store.getStorename(), store.getStoreSlug());
		} catch (RuntimeException e) {
			return null;
		}
	}

	/** The customer's choices: Lylac-One and each linked pharmacy, off unless set. */
	public ReadableCommunicationPreferences preferences(Customer customer) {
		List<CustomerCommunicationPreference> saved = preferences.list(customer.getId());
		ReadableCommunicationPreferences result = new ReadableCommunicationPreferences();
		result.setConsentTextVersion(CONSENT_TEXT_VERSION);
		result.setConsentText(CONSENT_TEXT);
		result.setConsentTextPlaceholder(true);
		List<Integer> senders = new ArrayList<>();
		senders.add(null);
		senders.addAll(preferences.linkedStores(customer.getId()));
		for (Integer merchantId : senders) {
			ReadableOrderEvent.EventStore store = null;
			if (merchantId != null) {
				store = eventStore(merchantId);
				if (store == null) {
					continue;
				}
			}
			for (Channel channel : Channel.values()) {
				for (Category category : Category.values()) {
					ReadableCommunicationPreferences.Choice choice = new ReadableCommunicationPreferences.Choice();
					choice.setStore(store);
					choice.setChannel(channel.name());
					choice.setCategory(category.name());
					saved.stream()
							.filter(row -> Objects.equals(row.getMerchantId(), merchantId) && row.getChannel() == channel
									&& row.getCategory() == category)
							.findFirst()
							.ifPresent(row -> {
								choice.setOptedIn(row.isOptedIn());
								choice.setUpdatedAt(row.getUpdatedAt() == null ? null : row.getUpdatedAt().toString());
							});
					result.getPreferences().add(choice);
				}
			}
		}
		return result;
	}

	/** Replaces the customer's choices; 400 for a wrong consent version, an unknown value or a pharmacy not used. */
	public ReadableCommunicationPreferences savePreferences(Customer customer, PersistableCommunicationPreferences body) {
		if (body == null || StringUtils.isBlank(body.getConsentTextVersion())) {
			throw new RestApiException("consentTextVersion is required");
		}
		if (!CONSENT_TEXT_VERSION.equals(body.getConsentTextVersion())) {
			throw new RestApiException("The consent wording has changed; please review it again");
		}
		List<Choice> choices = new ArrayList<>();
		for (PersistableCommunicationPreferences.Choice choice : body.getPreferences() == null
				? List.<PersistableCommunicationPreferences.Choice>of() : body.getPreferences()) {
			if (choice == null || choice.getOptedIn() == null) {
				throw new RestApiException("Each choice needs optedIn");
			}
			Integer merchantId = null;
			if (StringUtils.isNotBlank(choice.getStore())) {
				MerchantStore store = storeByCode(choice.getStore().trim());
				if (store == null) {
					throw new RestApiException("You can only choose for pharmacies you have used");
				}
				merchantId = store.getId();
			}
			choices.add(new Choice(merchantId, parse(Channel.class, choice.getChannel(), "channel"),
					parse(Category.class, choice.getCategory(), "category"), choice.getOptedIn()));
		}
		try {
			preferences.replace(customer, CONSENT_TEXT_VERSION, Source.ACCOUNT_SETTINGS, choices);
		} catch (CommunicationPreferenceService.InvalidChoiceException e) {
			throw new RestApiException(e.getMessage());
		}
		return preferences(customer);
	}

	private MerchantStore storeByCode(String code) {
		try {
			return stores.getByCode(code);
		} catch (ServiceException e) {
			throw new ServiceRuntimeException(e);
		}
	}

	private static <E extends Enum<E>> E parse(Class<E> type, String value, String field) {
		try {
			return Enum.valueOf(type, StringUtils.defaultString(value).trim().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			throw new RestApiException("Unknown " + field);
		}
	}
}
