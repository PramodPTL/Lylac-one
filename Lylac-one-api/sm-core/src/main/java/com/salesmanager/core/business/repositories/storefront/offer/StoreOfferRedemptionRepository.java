package com.salesmanager.core.business.repositories.storefront.offer;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.salesmanager.core.model.storefront.offer.StoreOfferRedemption;

public interface StoreOfferRedemptionRepository extends JpaRepository<StoreOfferRedemption, Long> {

	Optional<StoreOfferRedemption> findByOrderId(Long orderId);

	@Query("select count(r) from StoreOfferRedemption r where r.offerId = ?1 and r.customerId = ?2"
			+ " and r.status = com.salesmanager.core.model.storefront.offer.StoreOfferRedemption.Status.USED")
	long usesByCustomer(Long offerId, Long customerId);
}
