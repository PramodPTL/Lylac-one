package com.salesmanager.shop.model.storefront.support;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** A ticket for the visitor: never the phone, the email, the message or Lylac-One's notes. */
public class PublicSupportTicket implements Serializable {

	private static final long serialVersionUID = 1L;

	private String number;
	private String topic;
	private String status;
	private String createdAt;
	private String updatedAt;
	private List<SupportTicketEntryView> replies = new ArrayList<>();

	public String getNumber() { return number; }
	public void setNumber(String number) { this.number = number; }
	public String getTopic() { return topic; }
	public void setTopic(String topic) { this.topic = topic; }
	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
	public String getCreatedAt() { return createdAt; }
	public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
	public String getUpdatedAt() { return updatedAt; }
	public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
	public List<SupportTicketEntryView> getReplies() { return replies; }
	public void setReplies(List<SupportTicketEntryView> replies) { this.replies = replies; }
}
