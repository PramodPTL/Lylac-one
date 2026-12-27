package com.lylac.erp.sales.infrastructure;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.lylac.erp.sales.domain.CustomerAccount;

public interface CustomerAccountRepository extends JpaRepository<CustomerAccount, Long> {

	Optional<CustomerAccount> findByBusinessIdAndId(Integer businessId, Long id);

	Optional<CustomerAccount> findByBusinessIdAndWalkInTrue(Integer businessId);

	Optional<CustomerAccount> findByBusinessIdAndPlatformCustomerId(Integer businessId, Long platformCustomerId);

	Optional<CustomerAccount> findFirstByBusinessIdAndEmailIgnoreCaseAndPlatformCustomerIdIsNull(Integer businessId, String email);

	@Query("select a from CustomerAccount a where a.businessId = :businessId and (:q is null or lower(a.name) like :q "
			+ "or a.phone like :q) order by a.walkIn desc, a.name")
	List<CustomerAccount> search(Integer businessId, String q, Pageable page);

	/** One page of the business's customers matching {@code q}; the order comes from {@code page} (ADR 0050). */
	@Query("select a from CustomerAccount a where a.businessId = :businessId and (:q is null or lower(a.name) like :q "
			+ "or a.phone like :q)")
	org.springframework.data.domain.Page<CustomerAccount> page(Integer businessId, String q, Pageable page);
}
