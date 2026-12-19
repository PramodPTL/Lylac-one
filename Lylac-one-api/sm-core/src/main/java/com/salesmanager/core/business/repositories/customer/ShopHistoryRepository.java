package com.salesmanager.core.business.repositories.customer;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.salesmanager.core.model.customer.ShopHistory;
import com.salesmanager.core.model.customer.ShopHistoryEntry;

public interface ShopHistoryRepository extends JpaRepository<ShopHistory, Long> {

	/** Moves the row's time to {@code at}, only when it is no later than {@code notAfter}. */
	@Modifying
	@Query("update ShopHistory h set h.lastInteractionAt = :at where h.customerId = :customerId"
			+ " and h.merchantId = :merchantId and h.lastInteractionAt <= :notAfter")
	int touch(@Param("customerId") Long customerId, @Param("merchantId") Integer merchantId,
			@Param("at") Instant at, @Param("notAfter") Instant notAfter);

	boolean existsByCustomerIdAndMerchantId(Long customerId, Integer merchantId);

	/**
	 * The customer's stores, newest first, without the hidden ones. A projection, so no store
	 * entity (and its one-to-one configuration) is loaded.
	 */
	@Query(value = "select new com.salesmanager.core.model.customer.ShopHistoryEntry(m.id, m.code, m.storename,"
			+ " m.storeSlug, m.storeLogo, m.domainName, m.status, m.acceptingOrders, h.lastInteractionAt)"
			+ " from ShopHistory h, MerchantStore m where m.id = h.merchantId and h.customerId = :customerId"
			+ " and m.deletedAt is null and (m.status is null or upper(m.status) not in :hiddenStatuses)"
			+ " order by h.lastInteractionAt desc, h.id desc",
			countQuery = "select count(h.id) from ShopHistory h, MerchantStore m where m.id = h.merchantId"
					+ " and h.customerId = :customerId and m.deletedAt is null"
					+ " and (m.status is null or upper(m.status) not in :hiddenStatuses)")
	Page<ShopHistoryEntry> findRecent(@Param("customerId") Long customerId,
			@Param("hiddenStatuses") Collection<String> hiddenStatuses, Pageable pageable);

	/** The stores with these upper-case codes, without the hidden ones. */
	@Query("select new com.salesmanager.core.model.customer.ShopHistoryEntry(m.id, m.code, m.storename,"
			+ " m.storeSlug, m.storeLogo, m.domainName, m.status, m.acceptingOrders)"
			+ " from MerchantStore m where upper(m.code) in :codes and m.deletedAt is null"
			+ " and (m.status is null or upper(m.status) not in :hiddenStatuses)")
	List<ShopHistoryEntry> findStores(@Param("codes") Collection<String> codes,
			@Param("hiddenStatuses") Collection<String> hiddenStatuses);

	@Modifying
	@Query("delete from ShopHistory h where h.customerId = ?1")
	void deleteByCustomerId(Long customerId);
}
