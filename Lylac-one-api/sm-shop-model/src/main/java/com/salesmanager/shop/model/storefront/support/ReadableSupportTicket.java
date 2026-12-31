package com.salesmanager.shop.model.storefront.support;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** A ticket for the platform admin, with both deadlines. */
public class ReadableSupportTicket implements Serializable {

	private static final long serialVersionUID = 1L;

	private Long id;
	private String number;
	private String audience;
	private String topic;
	private String status;
	private String name;
	private String phone;
	private String email;
	private String pharmacyName;
	private String orderNumber;
	/** Only when one ticket is read. */
	private String message;
	private String createdAt;
	private String updatedAt;
	/** Within 48 hours of the ticket. */
	private String acknowledgeBy;
	private String acknowledgedAt;
	private boolean acknowledgeLate;
	/** Within one month of the ticket. */
	private String resolveBy;
	private String resolvedAt;
	private boolean resolveLate;
	/** Only when one ticket is read. */
	private List<SupportTicketEntryView> entries = new ArrayList<>();

	public Long getId() { return id; }
	public void setId(Long id) { this.id = id; }
	public String getNumber() { return number; }
	public void setNumber(String number) { this.number = number; }
	public String getAudience() { return audience; }
	public void setAudience(String audience) { this.audience = audience; }
	public String getTopic() { return topic; }
	public void setTopic(String topic) { this.topic = topic; }
	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public String getPhone() { return phone; }
	public void setPhone(String phone) { this.phone = phone; }
	public String getEmail() { return email; }
	public void setEmail(String email) { this.email = email; }
	public String getPharmacyName() { return pharmacyName; }
	public void setPharmacyName(String pharmacyName) { this.pharmacyName = pharmacyName; }
	public String getOrderNumber() { return orderNumber; }
	public void setOrderNumber(String orderNumber) { this.orderNumber = orderNumber; }
	public String getMessage() { return message; }
	public void setMessage(String message) { this.message = message; }
	public String getCreatedAt() { return createdAt; }
	public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
	public String getUpdatedAt() { return updatedAt; }
	public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
	public String getAcknowledgeBy() { return acknowledgeBy; }
	public void setAcknowledgeBy(String acknowledgeBy) { this.acknowledgeBy = acknowledgeBy; }
	public String getAcknowledgedAt() { return acknowledgedAt; }
	public void setAcknowledgedAt(String acknowledgedAt) { this.acknowledgedAt = acknowledgedAt; }
	public boolean isAcknowledgeLate() { return acknowledgeLate; }
	public void setAcknowledgeLate(boolean acknowledgeLate) { this.acknowledgeLate = acknowledgeLate; }
	public String getResolveBy() { return resolveBy; }
	public void setResolveBy(String resolveBy) { this.resolveBy = resolveBy; }
	public String getResolvedAt() { return resolvedAt; }
	public void setResolvedAt(String resolvedAt) { this.resolvedAt = resolvedAt; }
	public boolean isResolveLate() { return resolveLate; }
	public void setResolveLate(boolean resolveLate) { this.resolveLate = resolveLate; }
	public List<SupportTicketEntryView> getEntries() { return entries; }
	public void setEntries(List<SupportTicketEntryView> entries) { this.entries = entries; }
}
