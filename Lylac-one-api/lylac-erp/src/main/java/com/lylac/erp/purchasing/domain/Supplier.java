package com.lylac.erp.purchasing.domain;

import java.math.BigDecimal;

import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** A distributor or wholesaler the pharmacy buys from (plan V5.1). Its balance lives in the ledger, not here. */
@Entity
@Table(name = "erp_supplier", schema = "lylac_erp")
public class Supplier extends BusinessScopedEntity {

	@Column(name = "name", nullable = false, length = 160)
	private String name;

	@Column(name = "gstin", length = 15)
	private String gstin;

	/** GST state code: from the GSTIN when there is one (place of supply for purchases). */
	@Column(name = "state_code", length = 2)
	private String stateCode;

	@Column(name = "phone", length = 20)
	private String phone;

	@Column(name = "email", length = 120)
	private String email;

	@Column(name = "address", length = 300)
	private String address;

	@Column(name = "drug_licence", length = 60)
	private String drugLicence;

	@Column(name = "payment_terms_days", nullable = false)
	private int paymentTermsDays = 30;

	/** What the pharmacy owed the supplier when it started using the ERP; posted once as a journal entry. */
	@Column(name = "opening_balance", nullable = false, precision = 18, scale = 2)
	private BigDecimal openingBalance = BigDecimal.ZERO;

	@Column(name = "active", nullable = false)
	private boolean active = true;

	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public String getGstin() { return gstin; }
	public void setGstin(String gstin) { this.gstin = gstin; }
	public String getStateCode() { return stateCode; }
	public void setStateCode(String stateCode) { this.stateCode = stateCode; }
	public String getPhone() { return phone; }
	public void setPhone(String phone) { this.phone = phone; }
	public String getEmail() { return email; }
	public void setEmail(String email) { this.email = email; }
	public String getAddress() { return address; }
	public void setAddress(String address) { this.address = address; }
	public String getDrugLicence() { return drugLicence; }
	public void setDrugLicence(String drugLicence) { this.drugLicence = drugLicence; }
	public int getPaymentTermsDays() { return paymentTermsDays; }
	public void setPaymentTermsDays(int paymentTermsDays) { this.paymentTermsDays = paymentTermsDays; }
	public BigDecimal getOpeningBalance() { return openingBalance; }
	public void setOpeningBalance(BigDecimal openingBalance) { this.openingBalance = openingBalance; }
	public boolean isActive() { return active; }
	public void setActive(boolean active) { this.active = active; }
}
