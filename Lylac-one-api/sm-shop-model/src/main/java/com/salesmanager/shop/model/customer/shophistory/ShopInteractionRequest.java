package com.salesmanager.shop.model.customer.shophistory;

import java.io.Serializable;

/** Something the signed-in customer did at a store. */
public class ShopInteractionRequest implements Serializable {

	private static final long serialVersionUID = 1L;

	private String storeCode;
	private String interactionType;

	public String getStoreCode() {
		return storeCode;
	}

	public void setStoreCode(String storeCode) {
		this.storeCode = storeCode;
	}

	public String getInteractionType() {
		return interactionType;
	}

	public void setInteractionType(String interactionType) {
		this.interactionType = interactionType;
	}
}
