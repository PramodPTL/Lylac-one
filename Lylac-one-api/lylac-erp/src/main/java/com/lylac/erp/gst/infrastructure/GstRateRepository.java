package com.lylac.erp.gst.infrastructure;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.gst.domain.GstRate;

public interface GstRateRepository extends JpaRepository<GstRate, Long> {

	List<GstRate> findByBusinessIdOrderByHsnCodeAscEffectiveFromDesc(Integer businessId);

	List<GstRate> findByBusinessIdAndHsnCodeOrderByEffectiveFromDesc(Integer businessId, String hsnCode);

	Optional<GstRate> findByBusinessIdAndId(Integer businessId, Long id);
}
