package com.salesmanager.shop.store.facade.shophistory;

import java.util.List;

import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.shop.model.customer.shophistory.ReadableShopCard;
import com.salesmanager.shop.model.customer.shophistory.ReadableShopHistory;
import com.salesmanager.shop.model.customer.shophistory.ShopInteractionRequest;
import com.salesmanager.shop.model.entity.ReadableEntityList;

/** Recently visited shops (ADR 0025). The customer always comes from the security context. */
public interface ShopHistoryFacade {

	int MAX_PAGE_SIZE = 50;
	int MAX_CODES = 20;

	/** Records a view or an add to cart. Orders are recorded by checkout only. */
	void track(Customer customer, ShopInteractionRequest interaction);

	ReadableEntityList<ReadableShopHistory> list(Customer customer, int page, int count);

	List<ReadableShopCard> cards(List<String> codes);

	/**
	 * Records an order that was just placed. Never throws: the order exists, so a history
	 * failure must not reach the checkout.
	 */
	void recordOrder(Customer customer, MerchantStore store, Long orderId);
}
