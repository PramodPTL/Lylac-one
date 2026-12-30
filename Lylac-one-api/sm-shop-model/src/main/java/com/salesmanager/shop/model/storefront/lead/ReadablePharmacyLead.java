package com.salesmanager.shop.model.storefront.lead;

import java.io.Serializable;

/** A demo request for the platform admin. */
public class ReadablePharmacyLead implements Serializable {

	private static final long serialVersionUID = 1L;

	private Long id;
	private String name;
	private String pharmacyName;
	private String city;
	private String phone;
	private String bestTime;
	private String status;
	private String note;
	/** ISO date and time, UTC. */
	private String createdAt;
	private String updatedAt;

	public Long getId() { return id; }
	public void setId(Long id) { this.id = id; }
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
	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
	public String getNote() { return note; }
	public void setNote(String note) { this.note = note; }
	public String getCreatedAt() { return createdAt; }
	public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
	public String getUpdatedAt() { return updatedAt; }
	public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
