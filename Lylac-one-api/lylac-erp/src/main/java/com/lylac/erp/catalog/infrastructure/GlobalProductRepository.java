package com.lylac.erp.catalog.infrastructure;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.lylac.erp.catalog.domain.GlobalProduct;

public interface GlobalProductRepository extends JpaRepository<GlobalProduct, Long> {

	@Query("select g from GlobalProduct g where g.status = 'ACTIVE' and (lower(g.name) like lower(concat('%', :q, '%')) "
			+ "or lower(coalesce(g.genericName, '')) like lower(concat('%', :q, '%')) or g.gtin = :q) order by g.name")
	List<GlobalProduct> search(String q, Pageable page);

	List<GlobalProduct> findByStatusOrderByNameAsc(String status, Pageable page);

	List<GlobalProduct> findByNameIgnoreCaseAndStrengthIgnoreCase(String name, String strength);
}
