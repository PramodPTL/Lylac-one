package com.salesmanager.shop.model.storefront.directory;

import com.salesmanager.shop.model.catalog.product.ReadableProduct;

/** A product and the pharmacy that sells it. */
public record ReadableDirectoryProduct(ReadableDirectoryStore store, ReadableProduct product) {
}
