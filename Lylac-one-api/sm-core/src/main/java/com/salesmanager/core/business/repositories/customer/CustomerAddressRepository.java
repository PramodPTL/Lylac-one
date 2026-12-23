package com.salesmanager.core.business.repositories.customer;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.salesmanager.core.model.customer.CustomerAddress;

/** A customer's address book (ADR 0041). Every query takes the owner's id. */
public interface CustomerAddressRepository extends JpaRepository<CustomerAddress, Long> {

	@Query("select a from CustomerAddress a where a.customerId = ?1 "
			+ "order by a.defaultAddress desc, a.updatedAt desc, a.id desc")
	List<CustomerAddress> findByOwner(Long customerId);

	@Query("select a from CustomerAddress a where a.customerId = ?1 and a.id = ?2")
	Optional<CustomerAddress> findByOwnerAndId(Long customerId, Long id);

	@Query("select count(a) from CustomerAddress a where a.customerId = ?1")
	long countByOwner(Long customerId);

	@Modifying
	@Query("delete from CustomerAddress a where a.customerId = ?1")
	void deleteByCustomerId(Long customerId);
}
