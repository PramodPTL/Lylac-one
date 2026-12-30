package com.lylac.erp.organisation.domain;

import java.time.LocalDate;

import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * One GST registration of a business: a state and its GSTIN (ADR 0053, GST fix plan phase 3). Every branch
 * belongs to the registration of its state. Documents keep the registration and the GSTIN they were issued
 * under, so a later change here changes no issued document.
 */
@Entity
@Table(name = "erp_gst_registration", schema = "lylac_erp")
public class GstRegistration extends BusinessScopedEntity {

	@Column(name = "state_code", nullable = false, length = 2, updatable = false)
	private String stateCode;

	@Column(name = "gstin", nullable = false, length = 15)
	private String gstin;

	@Column(name = "trade_name", length = 120)
	private String tradeName;

	/** Null when the start is not known (the registration copied from the old single GSTIN). */
	@Column(name = "active_from")
	private LocalDate activeFrom;

	@Column(name = "active_to")
	private LocalDate activeTo;

	@Version
	@Column(name = "version", nullable = false)
	private long version;

	public boolean activeOn(LocalDate day) {
		return (activeFrom == null || !day.isBefore(activeFrom)) && (activeTo == null || !day.isAfter(activeTo));
	}

	/** The PAN inside the GSTIN (characters 3 to 12); all registrations of a business share it. */
	public String pan() {
		return gstin.substring(2, 12);
	}

	public String getStateCode() { return stateCode; }
	public void setStateCode(String stateCode) { this.stateCode = stateCode; }
	public String getGstin() { return gstin; }
	public void setGstin(String gstin) { this.gstin = gstin; }
	public String getTradeName() { return tradeName; }
	public void setTradeName(String tradeName) { this.tradeName = tradeName; }
	public LocalDate getActiveFrom() { return activeFrom; }
	public void setActiveFrom(LocalDate activeFrom) { this.activeFrom = activeFrom; }
	public LocalDate getActiveTo() { return activeTo; }
	public void setActiveTo(LocalDate activeTo) { this.activeTo = activeTo; }
}
