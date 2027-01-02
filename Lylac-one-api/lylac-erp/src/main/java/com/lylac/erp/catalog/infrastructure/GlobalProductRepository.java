package com.lylac.erp.catalog.infrastructure;

import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.lylac.erp.catalog.domain.GlobalProduct;

public interface GlobalProductRepository extends JpaRepository<GlobalProduct, Long> {

	/** Medicines whose name, generic name, brand, composition or barcode matches; an empty text matches all. */
	@Query("select g from GlobalProduct g where g.status in :statuses and (lower(g.name) like lower(concat('%', :q, '%')) "
			+ "or lower(coalesce(g.genericName, '')) like lower(concat('%', :q, '%')) "
			+ "or lower(coalesce(g.brand, '')) like lower(concat('%', :q, '%')) "
			+ "or lower(coalesce(g.composition, '')) like lower(concat('%', :q, '%')) or g.gtin = :q)")
	Page<GlobalProduct> page(Collection<String> statuses, String q, Pageable page);

	/** The same medicine: name, strength and maker, given in lower case; an unknown one is an empty text. */
	@Query("select g from GlobalProduct g where lower(g.name) = :name and lower(coalesce(g.strength, '')) = :strength "
			+ "and lower(coalesce(g.manufacturer, '')) = :manufacturer")
	List<GlobalProduct> same(String name, String strength, String manufacturer);

	/** What tells one medicine from another. */
	interface Known {
		String getName();

		String getStrength();

		String getManufacturer();
	}

	/** Every medicine that has one of these names, given in lower case: one query for all lines of a file. */
	@Query("select g.name as name, g.strength as strength, g.manufacturer as manufacturer from GlobalProduct g "
			+ "where lower(g.name) in :names")
	List<Known> known(Collection<String> names);

	List<GlobalProduct> findByNameIgnoreCaseAndStrengthIgnoreCase(String name, String strength);
}
