package com.salesmanager.shop.model.customer.address;

/** A saved address of the signed-in customer's address book (ADR 0041). */
public class ReadableCustomerAddress extends PersistableCustomerAddress {

	private static final long serialVersionUID = 1L;

	private Long id;
	private String updatedAt;

	public Long getId() { return id; }
	public void setId(Long id) { this.id = id; }
	public String getUpdatedAt() { return updatedAt; }
	public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
