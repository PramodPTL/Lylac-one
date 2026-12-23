package com.salesmanager.shop.model.shoppingcart;

import java.io.Serializable;

/** One of the signed-in customer's open carts (ADR 0042, Phase 2b): one per pharmacy. */
public class ReadableAccountCart implements Serializable {

	private static final long serialVersionUID = 1L;

	private String code;
	private String storeCode;
	private String storeName;
	private String storeSlug;
	private String currency;
	private int itemCount;
	private String updated;

	public String getCode() { return code; }
	public void setCode(String code) { this.code = code; }
	public String getStoreCode() { return storeCode; }
	public void setStoreCode(String storeCode) { this.storeCode = storeCode; }
	public String getStoreName() { return storeName; }
	public void setStoreName(String storeName) { this.storeName = storeName; }
	public String getStoreSlug() { return storeSlug; }
	public void setStoreSlug(String storeSlug) { this.storeSlug = storeSlug; }
	public String getCurrency() { return currency; }
	public void setCurrency(String currency) { this.currency = currency; }
	public int getItemCount() { return itemCount; }
	public void setItemCount(int itemCount) { this.itemCount = itemCount; }
	public String getUpdated() { return updated; }
	public void setUpdated(String updated) { this.updated = updated; }
}
