package com.lylac.erp.purchasing.infrastructure;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.purchasing.domain.Gstr2bImport;

/** GSTR-2B files of a business (GST fix plan B4 matching). */
public interface Gstr2bRepository extends JpaRepository<Gstr2bImport, Long> {

	Optional<Gstr2bImport> findByBusinessIdAndId(Integer businessId, Long id);

	Optional<Gstr2bImport> findByBusinessIdAndRegistrationIdAndPeriod(Integer businessId, Long registrationId,
			LocalDate period);

	List<Gstr2bImport> findByBusinessIdAndRegistrationIdOrderByPeriodDesc(Integer businessId, Long registrationId);
}
