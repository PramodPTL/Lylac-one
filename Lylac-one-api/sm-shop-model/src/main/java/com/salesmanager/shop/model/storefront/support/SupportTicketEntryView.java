package com.salesmanager.shop.model.storefront.support;

import java.io.Serializable;

/** An answer or a note on a ticket. The visitor's view has only answers, without author and kind. */
public class SupportTicketEntryView implements Serializable {

	private static final long serialVersionUID = 1L;

	/** REPLY or NOTE. */
	private String kind;
	private String author;
	private String message;
	private String createdAt;

	public String getKind() { return kind; }
	public void setKind(String kind) { this.kind = kind; }
	public String getAuthor() { return author; }
	public void setAuthor(String author) { this.author = author; }
	public String getMessage() { return message; }
	public void setMessage(String message) { this.message = message; }
	public String getCreatedAt() { return createdAt; }
	public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
