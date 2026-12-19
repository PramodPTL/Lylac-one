package com.salesmanager.core.business.repositories.merchant;

import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import com.salesmanager.core.model.merchant.MerchantStore;

/** Counting queries for a store's dashboard. Every query is limited to the given store. */
public interface StoreStatisticsRepository extends Repository<MerchantStore, Integer> {

	@Query("select count(p.id) from Product p where p.merchantStore.id = ?1")
	long countProducts(Integer storeId);

	@Query("select count(p.id) from Product p where p.merchantStore.id = ?1 and p.available = true")
	long countListedProducts(Integer storeId);

	@Query("select count(p.id) from Product p where p.merchantStore.id = ?1 and not exists"
			+ " (select a.id from ProductAvailability a where a.product = p and a.productQuantity > 0)")
	long countOutOfStockProducts(Integer storeId);

	/** Rows of {status, count}. */
	@Query("select o.status, count(o.id) from Order o where o.merchant.id = ?1 group by o.status")
	List<Object[]> countOrdersByStatus(Integer storeId);

	@Query("select count(l) from CustomerStore l where l.id.merchantId = ?1")
	long countCustomers(Integer storeId);
}
