package com.salesmanager.core.business.repositories.storefront.stock;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.salesmanager.core.model.storefront.StoreStockSettings;

public interface StoreStockSettingsRepository extends JpaRepository<StoreStockSettings, Long> {

	@Query("select s from StoreStockSettings s where s.merchantStore.id = ?1")
	Optional<StoreStockSettings> findByStoreId(Integer storeId);

}
