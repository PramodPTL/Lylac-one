package com.salesmanager.core.business.repositories.customer;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.salesmanager.core.model.customer.CustomerFavouriteStore;

/** A customer's favourite pharmacies (brand site plan 6.6). Every query takes the owner's id. */
public interface CustomerFavouriteStoreRepository extends JpaRepository<CustomerFavouriteStore, Long> {

	@Query("select f from CustomerFavouriteStore f where f.customerId = ?1 order by f.createdAt desc, f.id desc")
	List<CustomerFavouriteStore> findByOwner(Long customerId);

	@Query("select count(f) > 0 from CustomerFavouriteStore f where f.customerId = ?1 and f.merchantId = ?2")
	boolean existsByOwnerAndStore(Long customerId, Integer merchantId);

	@Query("select count(f) from CustomerFavouriteStore f where f.customerId = ?1")
	long countByOwner(Long customerId);

	@Modifying
	@Query("delete from CustomerFavouriteStore f where f.customerId = ?1 and f.merchantId = ?2")
	int deleteByOwnerAndStore(Long customerId, Integer merchantId);

	@Modifying
	@Query("delete from CustomerFavouriteStore f where f.customerId = ?1")
	void deleteByCustomerId(Long customerId);
}
