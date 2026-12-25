package com.salesmanager.core.model.storefront.article;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A registered pharmacist or doctor who approves health articles (storefront plan §9.4). Lylac-One
 * enters one only after checking the name, qualification and registration number; the number is
 * stored and never shown to the public.
 */
@Entity
@Table(name = "MEDICAL_REVIEWER", schema = "lylac_storefront")
public class MedicalReviewer {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "ID")
	private Long id;

	@Column(name = "NAME", nullable = false, length = 120)
	private String name;

	@Column(name = "QUALIFICATION", nullable = false, length = 120)
	private String qualification;

	@Column(name = "REGISTRATION_NO", nullable = false, length = 60)
	private String registrationNo;

	@Column(name = "COUNCIL", nullable = false, length = 120)
	private String council;

	/** When Lylac-One checked the registration; null until then, and an unchecked reviewer cannot approve. */
	@Column(name = "VERIFIED_AT")
	private Instant verifiedAt;

	@Column(name = "ACTIVE", nullable = false)
	private boolean active = true;

	@Column(name = "CREATED_AT", nullable = false)
	private Instant createdAt;

	public Long getId() { return id; }
	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public String getQualification() { return qualification; }
	public void setQualification(String qualification) { this.qualification = qualification; }
	public String getRegistrationNo() { return registrationNo; }
	public void setRegistrationNo(String registrationNo) { this.registrationNo = registrationNo; }
	public String getCouncil() { return council; }
	public void setCouncil(String council) { this.council = council; }
	public Instant getVerifiedAt() { return verifiedAt; }
	public void setVerifiedAt(Instant verifiedAt) { this.verifiedAt = verifiedAt; }
	public boolean isActive() { return active; }
	public void setActive(boolean active) { this.active = active; }
	public Instant getCreatedAt() { return createdAt; }
	public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
