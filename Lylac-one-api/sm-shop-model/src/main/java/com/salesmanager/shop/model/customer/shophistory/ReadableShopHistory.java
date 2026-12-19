package com.salesmanager.shop.model.customer.shophistory;

import java.io.Serializable;
import java.time.Instant;

/** A store in the signed-in customer's recently visited shops. */
public class ReadableShopHistory implements Serializable {

	private static final long serialVersionUID = 1L;

	private Integer storeId;
	private String storeName;
	private String slug;
	private String logo;
	private String status;
	private Instant lastInteractionAt;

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

	public Instant getLastInteractionAt() {
		return lastInteractionAt;
	}

	public void setLastInteractionAt(Instant lastInteractionAt) {
		this.lastInteractionAt = lastInteractionAt;
	}
}
