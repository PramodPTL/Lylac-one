package com.salesmanager.shop.model.customer.address;

import java.io.Serializable;

/**
 * A saved address the signed-in customer adds or edits (ADR 0041). The API checks every field;
 * {@code defaultAddress} is read only when the address is created.
 */
public class PersistableCustomerAddress implements Serializable {

	private static final long serialVersionUID = 1L;

	private String label;
	private String customLabel;
	private String firstName;
	private String lastName;
	private String phone;
	private String addressLine;
	private String landmark;
	private String city;
	private String stateProvince;
	private String country;
	private String postalCode;
	private boolean defaultAddress;

	public String getLabel() { return label; }
	public void setLabel(String label) { this.label = label; }
	public String getCustomLabel() { return customLabel; }
	public void setCustomLabel(String customLabel) { this.customLabel = customLabel; }
	public String getFirstName() { return firstName; }
	public void setFirstName(String firstName) { this.firstName = firstName; }
	public String getLastName() { return lastName; }
	public void setLastName(String lastName) { this.lastName = lastName; }
	public String getPhone() { return phone; }
	public void setPhone(String phone) { this.phone = phone; }
	public String getAddressLine() { return addressLine; }
	public void setAddressLine(String addressLine) { this.addressLine = addressLine; }
	public String getLandmark() { return landmark; }
	public void setLandmark(String landmark) { this.landmark = landmark; }
	public String getCity() { return city; }
	public void setCity(String city) { this.city = city; }
	public String getStateProvince() { return stateProvince; }
	public void setStateProvince(String stateProvince) { this.stateProvince = stateProvince; }
	public String getCountry() { return country; }
	public void setCountry(String country) { this.country = country; }
	public String getPostalCode() { return postalCode; }
	public void setPostalCode(String postalCode) { this.postalCode = postalCode; }
	public boolean isDefaultAddress() { return defaultAddress; }
	public void setDefaultAddress(boolean defaultAddress) { this.defaultAddress = defaultAddress; }
}
