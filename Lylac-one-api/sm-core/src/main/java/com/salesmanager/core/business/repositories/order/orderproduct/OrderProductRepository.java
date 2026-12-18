package com.salesmanager.core.business.repositories.order.orderproduct;

import java.util.Collection;
import java.util.Date;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.salesmanager.core.model.order.orderproduct.OrderProduct;
import com.salesmanager.core.model.order.orderstatus.OrderStatus;

public interface OrderProductRepository extends JpaRepository<OrderProduct, Long> {

	/**
	 * How many units of a SKU a store's orders placed after a time took, leaving out orders in the
	 * given statuses (a stock import takes these off the counted quantity, ADR 0022). An order is
	 * placed when its first status was added: its purchase date holds the day only.
	 */
	@Query("select coalesce(sum(op.productQuantity), 0) from OrderProduct op join op.order o "
			+ "where o.merchant.id = :storeId and op.sku = :sku and o.status not in :excluded "
			+ "and (select min(h.dateAdded) from OrderStatusHistory h where h.order = o) > :since")
	long quantityOrderedSince(@Param("storeId") Integer storeId, @Param("sku") String sku,
			@Param("since") Date since, @Param("excluded") Collection<OrderStatus> excluded);

}
