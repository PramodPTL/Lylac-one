package com.lylac.erp.catalog.application;

import java.math.BigDecimal;

/**
 * Makes a shop product with its pharmacy details (plan V9.5 product import). Products belong to
 * the v1 catalogue, so the backend application provides this through v1 product management; the
 * ERP only calls it.
 */
public interface ProductCreator {

	/** {@code published} puts the product on the online store at once; otherwise the pharmacy publishes it later. */
	record NewProduct(String sku, String name, BigDecimal price, String hsnCode, BigDecimal gstRate,
			boolean prescriptionRequired, String drugSchedule, String composition, boolean published) {
	}

	/** Makes the product in the store, with no stock (stock comes from batches), and returns its id. */
	Long create(Integer storeId, NewProduct product);

	/**
	 * Sets the shop price of a product of the store: the price of one online unit, saved as typed (units plan,
	 * phase 1). Nothing else of the product changes.
	 */
	void setShopPrice(Integer storeId, Long productId, BigDecimal price);
}
