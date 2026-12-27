package com.salesmanager.core.model.catalog.product;

/**
 * Orders a shopper may ask for in a product list. Without one the store's own sort order applies.
 * Lylac-One (ADR 0050) adds the name orders, A to Z and Z to A, and the oldest first.
 */
public enum ProductSort {

	PRICE_ASC, PRICE_DESC, NEWEST, OLDEST, NAME_ASC, NAME_DESC
}
