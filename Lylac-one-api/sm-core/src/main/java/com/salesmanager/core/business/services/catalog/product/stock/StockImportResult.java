package com.salesmanager.core.business.services.catalog.product.stock;

import java.util.List;

/**
 * What a stock import did (ADR 0022).
 *
 * @param received lines in the import
 * @param updated SKUs whose stock was set
 * @param olderThanLastCount SKUs left as they were because a later count was already imported
 * @param notFound SKUs the store does not sell; an import never creates products
 * @param noStockRow SKUs the store sells but that have no stock row to set
 * @param invalid lines that could not be read, each with the reason
 */
public record StockImportResult(int received, List<String> updated, List<String> olderThanLastCount,
        List<String> notFound, List<String> noStockRow, List<String> invalid) {
}
