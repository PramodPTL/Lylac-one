package com.salesmanager.core.business.repositories.storefront.pharmacy;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.salesmanager.core.model.storefront.PharmacyProduct;

public interface PharmacyProductRepository extends JpaRepository<PharmacyProduct, Long> {

	@Query("select p from PharmacyProduct p where p.product.id = ?1")
	Optional<PharmacyProduct> findByProductId(Long productId);

	@Query("select p from PharmacyProduct p join fetch p.product where p.product.id in ?1")
	List<PharmacyProduct> findByProductIds(Collection<Long> productIds);

	/** Products of the store with no pharmacy details saved, which the promotion guard leaves out. */
	@Query("select count(p) from Product p where p.merchantStore.id = ?1 "
			+ "and not exists (select pp.id from PharmacyProduct pp where pp.product = p)")
	long countUnclassified(Integer merchantId);

}
