package com.salesmanager.core.model.storefront.lead;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A pharmacy's request for a demo of Lylac-One (brand site plan, module 3.1). It belongs to no store. */
@Entity
@Table(name = "PHARMACY_LEAD", schema = "lylac_storefront")
public class PharmacyLead {

	public enum BestTime {
		ANY, MORNING, AFTERNOON, EVENING
	}

	public enum Status {
		NEW, CONTACTED, DEMO_DONE, JOINED, CLOSED
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "ID")
	private Long id;

	@Column(name = "NAME", nullable = false, length = 120)
	private String name;

	@Column(name = "PHARMACY_NAME", nullable = false, length = 160)
	private String pharmacyName;

	@Column(name = "CITY", nullable = false, length = 80)
	private String city;

	/** Ten digits, without the country code or a leading zero. */
	@Column(name = "PHONE", nullable = false, length = 10)
	private String phone;

	@Enumerated(EnumType.STRING)
	@Column(name = "BEST_TIME", nullable = false, length = 12)
	private BestTime bestTime = BestTime.ANY;

	@Enumerated(EnumType.STRING)
	@Column(name = "STATUS", nullable = false, length = 12)
	private Status status = Status.NEW;

	/** Lylac-One's own note; never shown to the public. */
	@Column(name = "NOTE", length = 1000)
	private String note;

	@Column(name = "CREATED_AT", nullable = false)
	private Instant createdAt;

	@Column(name = "UPDATED_AT", nullable = false)
	private Instant updatedAt;

	public Long getId() { return id; }
	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public String getPharmacyName() { return pharmacyName; }
	public void setPharmacyName(String pharmacyName) { this.pharmacyName = pharmacyName; }
	public String getCity() { return city; }
	public void setCity(String city) { this.city = city; }
	public String getPhone() { return phone; }
	public void setPhone(String phone) { this.phone = phone; }
	public BestTime getBestTime() { return bestTime; }
	public void setBestTime(BestTime bestTime) { this.bestTime = bestTime; }
	public Status getStatus() { return status; }
	public void setStatus(Status status) { this.status = status; }
	public String getNote() { return note; }
	public void setNote(String note) { this.note = note; }
	public Instant getCreatedAt() { return createdAt; }
	public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
	public Instant getUpdatedAt() { return updatedAt; }
	public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
