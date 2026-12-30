package com.salesmanager.shop.model.storefront.support;

import java.io.Serializable;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** The ticket form of /contact. */
@JsonIgnoreProperties(ignoreUnknown = true)
public class PersistableSupportTicket implements Serializable {

	private static final long serialVersionUID = 1L;

	/** CUSTOMER or PHARMACY. */
	private String audience;
	private String topic;
	private String name;
	private String phone;
	private String email;
	private String pharmacyName;
	private String orderNumber;
	private String message;
	/** Hidden from people. A program that fills it in is not a visitor. */
	private String website;

	public String getAudience() { return audience; }
	public void setAudience(String audience) { this.audience = audience; }
	public String getTopic() { return topic; }
	public void setTopic(String topic) { this.topic = topic; }
	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public String getPhone() { return phone; }
	public void setPhone(String phone) { this.phone = phone; }
	public String getEmail() { return email; }
	public void setEmail(String email) { this.email = email; }
	public String getPharmacyName() { return pharmacyName; }
	public void setPharmacyName(String pharmacyName) { this.pharmacyName = pharmacyName; }
	public String getOrderNumber() { return orderNumber; }
	public void setOrderNumber(String orderNumber) { this.orderNumber = orderNumber; }
	public String getMessage() { return message; }
	public void setMessage(String message) { this.message = message; }
	public String getWebsite() { return website; }
	public void setWebsite(String website) { this.website = website; }
}
