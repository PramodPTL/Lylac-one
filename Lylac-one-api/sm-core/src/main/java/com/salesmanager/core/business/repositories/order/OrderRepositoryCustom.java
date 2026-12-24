package com.salesmanager.core.business.repositories.order;

import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.OrderCriteria;
import com.salesmanager.core.model.order.OrderList;




public interface OrderRepositoryCustom {

	OrderList listByStore(MerchantStore store, OrderCriteria criteria);
	OrderList listOrders(MerchantStore store, OrderCriteria criteria);

	/** A customer's orders from every store, newest first (plan module 3.5, ADR 0017). */
	OrderList listByCustomer(Long customerId, int startIndex, int maxCount);

	/**
	 * The customer's orders, newest first, narrowed to these statuses and this store when given
	 * (null or empty means no narrowing). The customer filter always applies.
	 */
	OrderList listByCustomer(Long customerId, int startIndex, int maxCount,
			java.util.Collection<com.salesmanager.core.model.order.orderstatus.OrderStatus> statuses, Integer merchantId);
}
