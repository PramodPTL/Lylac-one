package com.salesmanager.shop.model.storefront.lead;

import java.io.Serializable;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** The demo request form of /for-pharmacies/demo. */
@JsonIgnoreProperties(ignoreUnknown = true)
public class PersistablePharmacyLead implements Serializable {

	private static final long serialVersionUID = 1L;

	private String name;
	private String pharmacyName;
	private String city;
	private String phone;
	/** ANY, MORNING, AFTERNOON or EVENING. */
	private String bestTime;
	/** Hidden from people. A program that fills it in is not a pharmacy. */
	private String website;

	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public String getPharmacyName() { return pharmacyName; }
	public void setPharmacyName(String pharmacyName) { this.pharmacyName = pharmacyName; }
	public String getCity() { return city; }
	public void setCity(String city) { this.city = city; }
	public String getPhone() { return phone; }
	public void setPhone(String phone) { this.phone = phone; }
	public String getBestTime() { return bestTime; }
	public void setBestTime(String bestTime) { this.bestTime = bestTime; }
	public String getWebsite() { return website; }
	public void setWebsite(String website) { this.website = website; }
}
