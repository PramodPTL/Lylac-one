package com.lylac.erp.organisation.infrastructure;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.organisation.domain.BusinessSettings;

public interface BusinessSettingsRepository extends JpaRepository<BusinessSettings, Long> {

	Optional<BusinessSettings> findByBusinessId(Integer businessId);
}
