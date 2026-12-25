package com.salesmanager.core.business.repositories.storefront.sales;

import java.util.Collection;
import java.util.Date;
import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import com.salesmanager.core.model.order.orderproduct.OrderProduct;
import com.salesmanager.core.model.order.orderstatus.OrderStatus;

/** Reads a store's orders for its best sellers (storefront plan §7.3). Read only. */
public interface BestSellerRepository extends Repository<OrderProduct, Long> {

  /**
   * SKUs ordered at the store since the date by at least {@code minimum} distinct signed-in
   * customers, most customers first, leaving out orders in the given statuses.
   */
  @Query("select op.sku from OrderProduct op join op.order o where o.merchant.id = ?1 and o.datePurchased >= ?2 "
      + "and o.status not in ?3 and o.customerId is not null and op.sku is not null "
      + "group by op.sku having count(distinct o.customerId) >= ?4 order by count(distinct o.customerId) desc, op.sku")
  List<String> skusByDistinctCustomers(Integer merchantId, Date since, Collection<OrderStatus> leftOut, long minimum);
}
