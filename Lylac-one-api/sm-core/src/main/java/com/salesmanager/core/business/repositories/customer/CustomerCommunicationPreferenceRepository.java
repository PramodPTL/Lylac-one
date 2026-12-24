package com.salesmanager.core.business.repositories.customer;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.salesmanager.core.model.customer.CustomerCommunicationPreference;

public interface CustomerCommunicationPreferenceRepository extends JpaRepository<CustomerCommunicationPreference, Long> {

	List<CustomerCommunicationPreference> findByCustomerIdOrderByIdAsc(Long customerId);

	@Modifying
	@Query("delete from CustomerCommunicationPreference p where p.customerId = ?1")
	void deleteByCustomerId(Long customerId);
}
