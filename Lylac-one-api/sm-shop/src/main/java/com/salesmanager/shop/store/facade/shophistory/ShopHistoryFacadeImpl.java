package com.salesmanager.shop.store.facade.shophistory;

import java.time.Instant;
import java.util.List;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;

import com.salesmanager.core.business.services.customer.ShopHistoryService;
import com.salesmanager.core.business.services.merchant.StoreAvailability;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.customer.InteractionType;
import com.salesmanager.core.model.customer.ShopHistoryEntry;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.shop.model.customer.shophistory.ReadableShopCard;
import com.salesmanager.shop.model.customer.shophistory.ReadableShopHistory;
import com.salesmanager.shop.model.customer.shophistory.ShopInteractionRequest;
import com.salesmanager.shop.model.entity.ReadableEntityList;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;
import com.salesmanager.shop.store.api.exception.RestApiException;
import com.salesmanager.shop.utils.ImageFilePath;

@Service
public class ShopHistoryFacadeImpl implements ShopHistoryFacade {

	private static final Logger LOGGER = LoggerFactory.getLogger(ShopHistoryFacadeImpl.class);

	private final ShopHistoryService shopHistoryService;
	private final ImageFilePath imageUtils;

	public ShopHistoryFacadeImpl(ShopHistoryService shopHistoryService, @Qualifier("img") ImageFilePath imageUtils) {
		this.shopHistoryService = shopHistoryService;
		this.imageUtils = imageUtils;
	}

	@Override
	public void track(Customer customer, ShopInteractionRequest interaction) {
		if (StringUtils.isBlank(interaction.getStoreCode())) {
			throw new RestApiException("storeCode is required");
		}
		InteractionType type = clientType(interaction.getInteractionType());
		// Hidden and unknown stores answer alike.
		ShopHistoryEntry store = shopHistoryService.findStores(List.of(interaction.getStoreCode().trim())).stream()
				.findFirst()
				.orElseThrow(() -> new ResourceNotFoundException("Store not found"));
		record(customer.getId(), store.storeId(), type);
	}

	/** The types a client may report. */
	private static InteractionType clientType(String value) {
		for (InteractionType type : List.of(InteractionType.PRODUCT_VIEW, InteractionType.ADD_TO_CART)) {
			if (type.name().equals(value)) {
				return type;
			}
		}
		throw new RestApiException("interactionType must be PRODUCT_VIEW or ADD_TO_CART");
	}

	private void record(Long customerId, Integer merchantId, InteractionType type) {
		Instant now = Instant.now();
		shopHistoryService.record(customerId, merchantId, now, ShopHistoryService.notAfter(type, now));
	}

	@Override
	public ReadableEntityList<ReadableShopHistory> list(Customer customer, int page, int count) {
		if (page < 0 || count < 1 || count > MAX_PAGE_SIZE) {
			throw new RestApiException("page must be 0 or more and count between 1 and " + MAX_PAGE_SIZE);
		}
		Page<ShopHistoryEntry> entries = shopHistoryService.list(customer.getId(), page, count);
		ReadableEntityList<ReadableShopHistory> list = new ReadableEntityList<>();
		list.setItems(entries.getContent().stream().map(this::readableHistory).toList());
		// The repo convention: the number of records on this page, not the page index.
		list.setNumber(entries.getNumberOfElements());
		list.setTotalPages(entries.getTotalPages());
		list.setRecordsTotal(entries.getTotalElements());
		return list;
	}

	@Override
	public List<ReadableShopCard> cards(List<String> codes) {
		if (codes == null || codes.isEmpty() || codes.size() > MAX_CODES) {
			throw new RestApiException("Between 1 and " + MAX_CODES + " store codes are required");
		}
		return shopHistoryService.findStores(codes.stream().filter(StringUtils::isNotBlank).map(String::trim).toList())
				.stream()
				.map(this::readableCard)
				.toList();
	}

	@Override
	public void recordOrder(Customer customer, MerchantStore store, Long orderId) {
		try {
			if (customer == null || customer.getId() == null || customer.isAnonymous()
					|| StoreAvailability.of(store).isEmpty()) {
				return;
			}
			record(customer.getId(), store.getId(), InteractionType.ORDER_PLACED);
		} catch (Exception e) {
			LOGGER.warn("Shop history not recorded for order {} at store {}", orderId,
					store == null ? null : store.getCode(), e);
		}
	}

	private ReadableShopHistory readableHistory(ShopHistoryEntry entry) {
		ReadableShopHistory readable = new ReadableShopHistory();
		readable.setStoreId(entry.storeId());
		readable.setStoreName(entry.storeName());
		readable.setSlug(entry.slug());
		readable.setLogo(logo(entry));
		readable.setStatus(status(entry));
		readable.setLastInteractionAt(entry.lastInteractionAt());
		return readable;
	}

	private ReadableShopCard readableCard(ShopHistoryEntry entry) {
		ReadableShopCard card = new ReadableShopCard();
		card.setStoreCode(entry.storeCode());
		card.setStoreId(entry.storeId());
		card.setStoreName(entry.storeName());
		card.setSlug(entry.slug());
		card.setLogo(logo(entry));
		card.setStatus(status(entry));
		return card;
	}

	/** Entries come from queries that leave hidden stores out, so there is always a status. */
	private static String status(ShopHistoryEntry entry) {
		return StoreAvailability.of(entry.status(), false, entry.acceptingOrders()).orElseThrow().name();
	}

	private String logo(ShopHistoryEntry entry) {
		if (StringUtils.isBlank(entry.logo())) {
			return null;
		}
		MerchantStore store = new MerchantStore();
		store.setCode(entry.storeCode());
		store.setStoreLogo(entry.logo());
		store.setDomainName(entry.domainName());
		return imageUtils.buildStoreLogoFilePath(store);
	}
}
