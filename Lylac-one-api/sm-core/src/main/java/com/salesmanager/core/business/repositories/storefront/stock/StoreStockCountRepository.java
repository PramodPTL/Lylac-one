package com.salesmanager.core.business.repositories.storefront.stock;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.salesmanager.core.model.storefront.StoreStockCount;

public interface StoreStockCountRepository extends JpaRepository<StoreStockCount, Long> {

	@Query("select c from StoreStockCount c where c.merchantStore.id = ?1 and c.sku = ?2")
	Optional<StoreStockCount> findByStoreIdAndSku(Integer storeId, String sku);

}
