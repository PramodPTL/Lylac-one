package com.salesmanager.core.business.repositories.storefront.offer;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.salesmanager.core.model.storefront.offer.OrderProductDiscount;

public interface OrderProductDiscountRepository extends JpaRepository<OrderProductDiscount, Long> {

	List<OrderProductDiscount> findByOrderProductIdIn(Collection<Long> orderProductIds);
}
