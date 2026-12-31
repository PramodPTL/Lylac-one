package com.lylac.erp.gst.infrastructure;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.gst.domain.TaxClassRate;

/** Dated rates of the platform's tax classes, newest first. */
public interface TaxClassRateRepository extends JpaRepository<TaxClassRate, Long> {

	List<TaxClassRate> findByTaxClassIdOrderByEffectiveFromDesc(Long taxClassId);

	List<TaxClassRate> findByTaxClassIdInOrderByEffectiveFromDesc(Collection<Long> taxClassIds);
}
