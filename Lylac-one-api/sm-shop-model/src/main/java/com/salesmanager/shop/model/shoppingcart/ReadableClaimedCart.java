package com.salesmanager.shop.model.shoppingcart;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * The account cart a device cart became (ADR 0042, Phase 2b), with the products whose quantity was
 * lowered or that could not be kept when it was merged into the account's cart for the same store.
 */
public class ReadableClaimedCart implements Serializable {

	private static final long serialVersionUID = 1L;

	private ReadableShoppingCart cart;
	private boolean merged;
	private List<String> reduced = new ArrayList<>();

	public ReadableShoppingCart getCart() { return cart; }
	public void setCart(ReadableShoppingCart cart) { this.cart = cart; }
	public boolean isMerged() { return merged; }
	public void setMerged(boolean merged) { this.merged = merged; }
	public List<String> getReduced() { return reduced; }
	public void setReduced(List<String> reduced) { this.reduced = reduced; }
}
