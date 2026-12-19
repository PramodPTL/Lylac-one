package com.salesmanager.shop.model.customer.shophistory;

import java.io.Serializable;

/** The public card of a store a guest asked for by code. */
public class ReadableShopCard implements Serializable {

	private static final long serialVersionUID = 1L;

	private String storeCode;
	private Integer storeId;
	private String storeName;
	private String slug;
	private String logo;
	private String status;

	public String getStoreCode() {
		return storeCode;
	}

	public void setStoreCode(String storeCode) {
		this.storeCode = storeCode;
	}

	public Integer getStoreId() {
		return storeId;
	}

	public void setStoreId(Integer storeId) {
		this.storeId = storeId;
	}

	public String getStoreName() {
		return storeName;
	}

	public void setStoreName(String storeName) {
		this.storeName = storeName;
	}

	public String getSlug() {
		return slug;
	}

	public void setSlug(String slug) {
		this.slug = slug;
	}

	public String getLogo() {
		return logo;
	}

	public void setLogo(String logo) {
		this.logo = logo;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}
}
