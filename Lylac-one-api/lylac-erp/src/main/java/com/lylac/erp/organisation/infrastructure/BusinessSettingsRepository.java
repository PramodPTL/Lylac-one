package com.lylac.erp.organisation.infrastructure;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.lylac.erp.common.tenant.PlatformQuery;

import com.lylac.erp.organisation.domain.BusinessSettings;

public interface BusinessSettingsRepository extends JpaRepository<BusinessSettings, Long> {

	Optional<BusinessSettings> findByBusinessId(Integer businessId);

	@PlatformQuery("scheduled jobs run for every activated business")
	@Query("select s.businessId from BusinessSettings s order by s.businessId")
	List<Integer> activatedBusinessIds();
}
