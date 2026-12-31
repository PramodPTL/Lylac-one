package com.lylac.erp.gst.infrastructure;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.gst.domain.TaxClass;

/** The platform's tax classes (GST fix plan phase 2): one list for every pharmacy, so no business id. */
public interface TaxClassRepository extends JpaRepository<TaxClass, Long> {

	List<TaxClass> findAllByOrderByNameAsc();

	Optional<TaxClass> findByCode(String code);
}
