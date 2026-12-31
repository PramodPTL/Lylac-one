package com.salesmanager.shop.model.storefront.support;

import java.io.Serializable;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** What the platform admin does with a ticket; a missing field changes nothing. */
@JsonIgnoreProperties(ignoreUnknown = true)
public class SupportTicketUpdate implements Serializable {

	private static final long serialVersionUID = 1L;

	private String status;
	/** Shown to the visitor. */
	private String reply;
	/** For Lylac-One only. */
	private String note;

	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
	public String getReply() { return reply; }
	public void setReply(String reply) { this.reply = reply; }
	public String getNote() { return note; }
	public void setNote(String note) { this.note = note; }
}
