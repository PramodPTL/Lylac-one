package com.lylac.erp.catalog.domain;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * Platform-wide product master (plan V2.1, decisions D5, D6), curated by platform admins and seeded
 * from pharmacies' own products. Schedule, composition and HSN live here; a store may override only
 * its price and visibility, never the schedule.
 */
@Entity
@Table(name = "erp_global_product", schema = "lylac_erp")
public class GlobalProduct {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "name", nullable = false, length = 200)
	private String name;

	@Column(name = "generic_name", length = 200)
	private String genericName;

	@Column(name = "brand", length = 120)
	private String brand;

	@Column(name = "strength", length = 60)
	private String strength;

	@Column(name = "dosage_form", length = 60)
	private String dosageForm;

	@Column(name = "manufacturer", length = 160)
	private String manufacturer;

	@Column(name = "hsn_code", length = 8)
	private String hsnCode;

	@Column(name = "drug_schedule", length = 10)
	private String drugSchedule;

	@Column(name = "composition", length = 2000)
	private String composition;

	@Column(name = "prescription_required", nullable = false)
	private boolean prescriptionRequired;

	/** Barcode (GTIN) of the usual retail pack, if known. */
	@Column(name = "gtin", length = 20)
	private String gtin;

	@Column(name = "status", nullable = false, length = 20)
	private String status = "ACTIVE";

	@Column(name = "created_at", nullable = false)
	private Instant createdAt = Instant.now();

	@Version
	@Column(name = "version", nullable = false)
	private long version;

	public Long getId() { return id; }
	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public String getGenericName() { return genericName; }
	public void setGenericName(String v) { this.genericName = v; }
	public String getBrand() { return brand; }
	public void setBrand(String brand) { this.brand = brand; }
	public String getStrength() { return strength; }
	public void setStrength(String strength) { this.strength = strength; }
	public String getDosageForm() { return dosageForm; }
	public void setDosageForm(String dosageForm) { this.dosageForm = dosageForm; }
	public String getManufacturer() { return manufacturer; }
	public void setManufacturer(String manufacturer) { this.manufacturer = manufacturer; }
	public String getHsnCode() { return hsnCode; }
	public void setHsnCode(String hsnCode) { this.hsnCode = hsnCode; }
	public String getDrugSchedule() { return drugSchedule; }
	public void setDrugSchedule(String drugSchedule) { this.drugSchedule = drugSchedule; }
	public String getComposition() { return composition; }
	public void setComposition(String composition) { this.composition = composition; }
	public boolean isPrescriptionRequired() { return prescriptionRequired; }
	public void setPrescriptionRequired(boolean v) { this.prescriptionRequired = v; }
	public String getGtin() { return gtin; }
	public void setGtin(String gtin) { this.gtin = gtin; }
	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
	public Instant getCreatedAt() { return createdAt; }
}
