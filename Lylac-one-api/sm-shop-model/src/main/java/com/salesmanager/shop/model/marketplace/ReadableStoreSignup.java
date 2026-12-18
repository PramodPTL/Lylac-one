package com.salesmanager.shop.model.marketplace;

import java.io.Serializable;

/** Result of a public store signup. Carries no credentials and no entity. */
public class ReadableStoreSignup implements Serializable {

	private static final long serialVersionUID = 1L;

	private String storeCode;
	private String storeName;
	private Long userId;
	private String email;

	public ReadableStoreSignup() {
	}

	public ReadableStoreSignup(String storeCode, String storeName, Long userId, String email) {
		this.storeCode = storeCode;
		this.storeName = storeName;
		this.userId = userId;
		this.email = email;
	}

	public String getStoreCode() {
		return storeCode;
	}

	public void setStoreCode(String storeCode) {
		this.storeCode = storeCode;
	}

	public String getStoreName() {
		return storeName;
	}

	public void setStoreName(String storeName) {
		this.storeName = storeName;
	}

	public Long getUserId() {
		return userId;
	}

	public void setUserId(Long userId) {
		this.userId = userId;
	}

	public String getEmail() {
		return email;
	}

	public void setEmail(String email) {
		this.email = email;
	}
}
