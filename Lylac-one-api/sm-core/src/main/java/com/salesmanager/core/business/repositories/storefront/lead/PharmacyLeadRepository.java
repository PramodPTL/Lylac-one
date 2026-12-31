package com.salesmanager.core.business.repositories.storefront.lead;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.salesmanager.core.model.storefront.lead.PharmacyLead;

public interface PharmacyLeadRepository extends JpaRepository<PharmacyLead, Long> {

	Page<PharmacyLead> findByStatus(PharmacyLead.Status status, Pageable page);
}
