package com.salesmanager.shop.model.storefront.support;

import java.io.Serializable;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** What a visitor gives to see a ticket. It is sent in the body, never in the address. */
@JsonIgnoreProperties(ignoreUnknown = true)
public class SupportTicketLookup implements Serializable {

	private static final long serialVersionUID = 1L;

	private String number;
	private String phone;
	/** Hidden from people. */
	private String website;

	public String getNumber() { return number; }
	public void setNumber(String number) { this.number = number; }
	public String getPhone() { return phone; }
	public void setPhone(String phone) { this.phone = phone; }
	public String getWebsite() { return website; }
	public void setWebsite(String website) { this.website = website; }
}
