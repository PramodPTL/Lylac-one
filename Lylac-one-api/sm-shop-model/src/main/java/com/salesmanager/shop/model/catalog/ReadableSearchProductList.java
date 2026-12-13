package com.salesmanager.shop.model.catalog;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import com.salesmanager.shop.model.catalog.product.ReadableProduct;

/**
 * Response of POST /api/v1/search: the shape the storefront reads
 * ({@code data.products}, {@code data.count}). Products are the same
 * {@link ReadableProduct} items returned by GET /api/v1/products.
 */
public class ReadableSearchProductList implements Serializable {

	private static final long serialVersionUID = 1L;

	private List<ReadableProduct> products = new ArrayList<ReadableProduct>();
	private long count;

	public List<ReadableProduct> getProducts() {
		return products;
	}

	public void setProducts(List<ReadableProduct> products) {
		this.products = products;
	}

	public long getCount() {
		return count;
	}

	public void setCount(long count) {
		this.count = count;
	}
}
