package com.salesmanager.shop.model.storefront.directory;

import java.util.List;

/** One page of products across pharmacies (ADR 0050). */
public record ReadableDirectoryProductList(List<ReadableDirectoryProduct> products, long recordsTotal, int totalPages) {
}
