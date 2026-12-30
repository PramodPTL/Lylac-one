package com.lylac.erp.organisation.infrastructure;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.organisation.domain.GstRegistration;

/** The GST registrations of a business, one per state (ADR 0054). */
public interface GstRegistrationRepository extends JpaRepository<GstRegistration, Long> {

	List<GstRegistration> findByBusinessIdOrderByStateCodeAsc(Integer businessId);

	Optional<GstRegistration> findByBusinessIdAndId(Integer businessId, Long id);

	Optional<GstRegistration> findByBusinessIdAndStateCode(Integer businessId, String stateCode);

	boolean existsByBusinessId(Integer businessId);
}
