package com.salesmanager.shop.model.customer.frequent;

import java.io.Serializable;

import com.salesmanager.shop.model.catalog.product.ReadableProduct;

/** A product the customer ordered before at this pharmacy (customer frontend 6.5, "Buy again"). */
public class ReadableFrequentProduct implements Serializable {

	private static final long serialVersionUID = 1L;

	/** The product as the store sells it now (current price and stock). */
	private ReadableProduct product;
	/** How many of the customer's orders at this store held it. */
	private long timesOrdered;
	/** The latest of those orders' purchase dates, as an ISO-8601 date. */
	private String lastOrdered;

	public ReadableProduct getProduct() { return product; }
	public void setProduct(ReadableProduct product) { this.product = product; }
	public long getTimesOrdered() { return timesOrdered; }
	public void setTimesOrdered(long timesOrdered) { this.timesOrdered = timesOrdered; }
	public String getLastOrdered() { return lastOrdered; }
	public void setLastOrdered(String lastOrdered) { this.lastOrdered = lastOrdered; }
}
