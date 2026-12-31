package com.lylac.erp.catalog.application;

/** What the catalogue needs to know of stock when a product's units change; the inventory module answers. */
public interface ProductStock {

	/** Base units of the product physically held in the branch, whether sellable or not. */
	long held(Integer businessId, Integer branchId, Long productId);

	/** Whether any stock of the product has ever moved in the branch: received, sold, counted or returned. */
	boolean moved(Integer businessId, Integer branchId, Long productId);

	/** The product's packs changed, so the quantity the shop shows may have too. */
	void unitsChanged(Integer businessId, Integer branchId, Long productId);
}
