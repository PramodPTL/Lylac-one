package com.salesmanager.shop.model.customer.saved;

import java.io.Serializable;

import com.salesmanager.shop.model.catalog.product.ReadableProduct;

/** A product on one of the signed-in customer's saved lists (ADR 0042). */
public class ReadableSavedProduct implements Serializable {

	private static final long serialVersionUID = 1L;

	private Long productId;
	private String sku;
	private String list;
	private int quantity;
	private String savedAt;
	private String storeCode;
	private String storeName;
	private String storeSlug;
	/** False when the pharmacy no longer offers the product; {@code product} is then empty. */
	private boolean available;
	private String name;
	private ReadableProduct product;

	public Long getProductId() { return productId; }
	public void setProductId(Long productId) { this.productId = productId; }
	public String getSku() { return sku; }
	public void setSku(String sku) { this.sku = sku; }
	public String getList() { return list; }
	public void setList(String list) { this.list = list; }
	public int getQuantity() { return quantity; }
	public void setQuantity(int quantity) { this.quantity = quantity; }
	public String getSavedAt() { return savedAt; }
	public void setSavedAt(String savedAt) { this.savedAt = savedAt; }
	public String getStoreCode() { return storeCode; }
	public void setStoreCode(String storeCode) { this.storeCode = storeCode; }
	public String getStoreName() { return storeName; }
	public void setStoreName(String storeName) { this.storeName = storeName; }
	public String getStoreSlug() { return storeSlug; }
	public void setStoreSlug(String storeSlug) { this.storeSlug = storeSlug; }
	public boolean isAvailable() { return available; }
	public void setAvailable(boolean available) { this.available = available; }
	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public ReadableProduct getProduct() { return product; }
	public void setProduct(ReadableProduct product) { this.product = product; }
}
