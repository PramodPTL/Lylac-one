package com.salesmanager.core.model.customer;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/**
 * One saved address of a customer's address book (ADR 0041, customer frontend Phase 3b). Private
 * to the customer. The default address is mirrored into the customer's embedded billing and
 * delivery address by the address service. Schema in Flyway V26__customer_address_book.sql.
 */
@Entity
@Table(name = "CUSTOMER_ADDRESS", schema = "lylac_storefront",
		indexes = @Index(name = "IDX_CUSTOMER_ADDRESS_CUSTOMER", columnList = "CUSTOMER_ID"))
public class CustomerAddress {

	public enum Label {
		HOME, WORK, OTHER
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "CUSTOMER_ADDRESS_ID")
	private Long id;

	@Column(name = "CUSTOMER_ID", nullable = false)
	private Long customerId;

	@Enumerated(EnumType.STRING)
	@Column(name = "LABEL", nullable = false, length = 10)
	private Label label = Label.HOME;

	@Column(name = "CUSTOM_LABEL", length = 40)
	private String customLabel;

	@Column(name = "FIRST_NAME", nullable = false, length = 64)
	private String firstName;

	@Column(name = "LAST_NAME", length = 64)
	private String lastName;

	@Column(name = "PHONE", length = 32)
	private String phone;

	@Column(name = "ADDRESS_LINE", nullable = false, length = 256)
	private String addressLine;

	@Column(name = "LANDMARK", length = 128)
	private String landmark;

	@Column(name = "CITY", nullable = false, length = 100)
	private String city;

	@Column(name = "STATE_PROVINCE", length = 100)
	private String stateProvince;

	@Column(name = "COUNTRY_CODE", nullable = false, length = 2)
	private String countryCode;

	@Column(name = "POSTAL_CODE", nullable = false, length = 20)
	private String postalCode;

	@Column(name = "IS_DEFAULT", nullable = false)
	private boolean defaultAddress;

	@Column(name = "CREATED_AT", nullable = false)
	private Instant createdAt;

	@Column(name = "UPDATED_AT", nullable = false)
	private Instant updatedAt;

	public Long getId() { return id; }
	public Long getCustomerId() { return customerId; }
	public void setCustomerId(Long customerId) { this.customerId = customerId; }
	public Label getLabel() { return label; }
	public void setLabel(Label label) { this.label = label; }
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
	public String getCountryCode() { return countryCode; }
	public void setCountryCode(String countryCode) { this.countryCode = countryCode; }
	public String getPostalCode() { return postalCode; }
	public void setPostalCode(String postalCode) { this.postalCode = postalCode; }
	public boolean isDefaultAddress() { return defaultAddress; }
	public void setDefaultAddress(boolean defaultAddress) { this.defaultAddress = defaultAddress; }
	public Instant getCreatedAt() { return createdAt; }
	public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
	public Instant getUpdatedAt() { return updatedAt; }
	public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
