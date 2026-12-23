package com.salesmanager.core.business.repositories.customer;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.salesmanager.core.model.customer.CustomerSavedProduct;
import com.salesmanager.core.model.customer.CustomerSavedProduct.ListType;

/** A customer's saved lists (ADR 0042). Every query takes the owner's id. */
public interface CustomerSavedProductRepository extends JpaRepository<CustomerSavedProduct, Long> {

	@Query("select s from CustomerSavedProduct s where s.customerId = ?1 and s.listType = ?2 "
			+ "order by s.createdAt desc, s.id desc")
	List<CustomerSavedProduct> findByOwner(Long customerId, ListType list);

	@Query("select s from CustomerSavedProduct s where s.customerId = ?1 and s.listType = ?2 and s.productId = ?3")
	Optional<CustomerSavedProduct> findByOwnerAndProduct(Long customerId, ListType list, Long productId);

	@Query("select count(s) from CustomerSavedProduct s where s.customerId = ?1 and s.listType = ?2")
	long countByOwner(Long customerId, ListType list);

	@Modifying
	@Query("delete from CustomerSavedProduct s where s.customerId = ?1 and s.listType = ?2 and s.productId = ?3")
	int deleteByOwnerAndProduct(Long customerId, ListType list, Long productId);

	@Modifying
	@Query("delete from CustomerSavedProduct s where s.customerId = ?1")
	void deleteByCustomerId(Long customerId);
}
