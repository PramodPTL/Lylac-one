package com.salesmanager.shop.model.storefront.lead;

import java.io.Serializable;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** What the platform admin changes on a demo request; a missing field stays as it is. */
@JsonIgnoreProperties(ignoreUnknown = true)
public class PharmacyLeadUpdate implements Serializable {

	private static final long serialVersionUID = 1L;

	private String status;
	private String note;

	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
	public String getNote() { return note; }
	public void setNote(String note) { this.note = note; }
}
