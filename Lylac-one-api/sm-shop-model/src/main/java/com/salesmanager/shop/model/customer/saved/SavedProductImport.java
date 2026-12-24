package com.salesmanager.shop.model.customer.saved;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** The device's saved list, imported once into the account at sign-in (ADR 0042, D4 and N2). */
public class SavedProductImport implements Serializable {

	private static final long serialVersionUID = 1L;

	public static class Item implements Serializable {
		private static final long serialVersionUID = 1L;
		private Long productId;
		private String storeCode;
		private Integer quantity;

		public Long getProductId() { return productId; }
		public void setProductId(Long productId) { this.productId = productId; }
		public String getStoreCode() { return storeCode; }
		public void setStoreCode(String storeCode) { this.storeCode = storeCode; }
		public Integer getQuantity() { return quantity; }
		public void setQuantity(Integer quantity) { this.quantity = quantity; }
	}

	private String list;
	private List<Item> items = new ArrayList<>();

	public String getList() { return list; }
	public void setList(String list) { this.list = list; }
	public List<Item> getItems() { return items; }
	public void setItems(List<Item> items) { this.items = items; }
}
