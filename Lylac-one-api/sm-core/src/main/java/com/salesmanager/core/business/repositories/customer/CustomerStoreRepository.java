package com.salesmanager.core.business.repositories.customer;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.salesmanager.core.model.customer.CustomerStore;
import com.salesmanager.core.model.customer.CustomerStoreId;

public interface CustomerStoreRepository extends JpaRepository<CustomerStore, CustomerStoreId> {

	@Modifying
	@Query("delete from CustomerStore l where l.id.customerId = ?1")
	void deleteByCustomerId(Long customerId);
}
