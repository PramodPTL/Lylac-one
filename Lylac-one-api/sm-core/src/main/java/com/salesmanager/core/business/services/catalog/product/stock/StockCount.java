package com.salesmanager.core.business.services.catalog.product.stock;

/** One line of a stock import: a SKU and the quantity the pharmacy counted (ADR 0022). */
public record StockCount(String sku, Integer quantity) {
}
