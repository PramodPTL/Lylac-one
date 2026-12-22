package com.salesmanager.core.business.services.order.inventory;

import java.util.Date;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.order.orderstatus.OrderStatus;

/**
 * Lets the v2 ERP (module lylac-erp, ADR 0026) own stock for stores whose business has switched to
 * batch inventory (docs/v2 plan V2.7 to V2.9, ADR 0029). For every other store the v1 stock code
 * runs unchanged. The ERP provides the only implementation; without it nothing changes.
 *
 * Every method runs inside the caller's transaction, so a failure rolls the whole order back.
 */
public interface ErpInventoryHook {

	/** True when the store's stock is ERP batch inventory; then the v1 stock row is a read-only projection. */
	boolean manages(MerchantStore store);

	/**
	 * Before payment: refuses the order with EXCEPTION_INVENTORY_MISMATCH when a product cannot be
	 * reserved (not sold, no sellable batch, not enough available).
	 */
	void checkAvailable(Order order, MerchantStore store) throws ServiceException;

	/** After the order is saved (it has its id): reserves stock batch by batch (FEFO). */
	void reserve(Order order, MerchantStore store) throws ServiceException;

	/** An order status change: confirm, consume, release or return stock (baseline section 6). */
	void onStatusChange(Order order, OrderStatus from, OrderStatus to, MerchantStore store) throws ServiceException;

	/**
	 * A stock import line (ADR 0022, superseded by ADR 0029 for ERP stores): makes the product's
	 * available quantity equal to {@code availableQuantity} with adjustment movements.
	 */
	void applyCount(MerchantStore store, Product product, int availableQuantity, Date countedAt) throws ServiceException;
}
