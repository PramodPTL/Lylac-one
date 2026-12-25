package com.salesmanager.core.business.repositories.storefront.offer;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.salesmanager.core.model.storefront.offer.StoreOffer;

public interface StoreOfferRepository extends JpaRepository<StoreOffer, Long> {

	@Query("select o from StoreOffer o where o.merchantId = ?1 and upper(o.code) = upper(?2)")
	Optional<StoreOffer> findByStoreAndCode(Integer merchantId, String code);

	Optional<StoreOffer> findByIdAndMerchantId(Long id, Integer merchantId);

	Page<StoreOffer> findByMerchantIdOrderByIdDesc(Integer merchantId, Pageable page);

	Page<StoreOffer> findByMerchantIdAndStatusOrderByIdDesc(Integer merchantId, StoreOffer.Status status, Pageable page);

	@Query("select o from StoreOffer o where o.merchantId = ?1 and o.status = ?2 order by o.endsAt asc, o.id asc")
	List<StoreOffer> listByStatus(Integer merchantId, StoreOffer.Status status);

	/**
	 * Takes one use, inside the checkout's transaction: no row changes when the last use is gone, as
	 * when two customers order at once (storefront plan §9.2, the same pattern as taking stock).
	 */
	@Modifying(flushAutomatically = true, clearAutomatically = false)
	@Query("update StoreOffer o set o.usedCount = o.usedCount + 1 where o.id = ?1"
			+ " and (o.totalLimit is null or o.usedCount < o.totalLimit)")
	int takeUse(Long offerId);

	/** Gives a use back when the order is cancelled before delivery. */
	@Modifying(flushAutomatically = true, clearAutomatically = false)
	@Query("update StoreOffer o set o.usedCount = o.usedCount - 1 where o.id = ?1 and o.usedCount > 0")
	int giveUseBack(Long offerId);

	@Query("select o.usedCount from StoreOffer o where o.id = ?1")
	int usedCount(Long offerId);
}
