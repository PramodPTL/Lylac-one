package com.salesmanager.core.model.storefront.support;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A question or complaint sent to Lylac-One from its website (brand site plan, module 4.1). It
 * belongs to no store and links to no account or order.
 */
@Entity
@Table(name = "SUPPORT_TICKET", schema = "lylac_storefront")
public class SupportTicket {

	public enum Audience {
		CUSTOMER, PHARMACY
	}

	public enum Topic {
		ORDER, DELIVERY, PAYMENT, RETURN, ACCOUNT, WEBSITE, JOINING, STORE_SETUP, BILLING, COMPLAINT, OTHER
	}

	/** WAITING: Lylac-One waits for the visitor. */
	public enum Status {
		NEW, IN_PROGRESS, WAITING, RESOLVED
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "ID")
	private Long id;

	/** Random, so that nobody can guess the next one. */
	@Column(name = "TICKET_NUMBER", nullable = false, unique = true, length = 12)
	private String number;

	@Enumerated(EnumType.STRING)
	@Column(name = "AUDIENCE", nullable = false, length = 12)
	private Audience audience;

	@Enumerated(EnumType.STRING)
	@Column(name = "TOPIC", nullable = false, length = 20)
	private Topic topic;

	@Column(name = "NAME", nullable = false, length = 120)
	private String name;

	/** Ten digits, without the country code or a leading zero. */
	@Column(name = "PHONE", nullable = false, length = 10)
	private String phone;

	@Column(name = "EMAIL", length = 160)
	private String email;

	/** As the visitor wrote it; it is not checked against the stores. */
	@Column(name = "PHARMACY_NAME", length = 160)
	private String pharmacyName;

	/** As the visitor wrote it; it is not checked against the orders. */
	@Column(name = "ORDER_NUMBER", length = 20)
	private String orderNumber;

	/** Can hold health details: never log it. */
	@Column(name = "MESSAGE", nullable = false, length = 4000)
	private String message;

	@Enumerated(EnumType.STRING)
	@Column(name = "STATUS", nullable = false, length = 12)
	private Status status = Status.NEW;

	@Column(name = "CREATED_AT", nullable = false)
	private Instant createdAt;

	@Column(name = "UPDATED_AT", nullable = false)
	private Instant updatedAt;

	/** When Lylac-One first answered or took the ticket on. */
	@Column(name = "ACKNOWLEDGED_AT")
	private Instant acknowledgedAt;

	@Column(name = "RESOLVED_AT")
	private Instant resolvedAt;

	public Long getId() { return id; }
	public String getNumber() { return number; }
	public void setNumber(String number) { this.number = number; }
	public Audience getAudience() { return audience; }
	public void setAudience(Audience audience) { this.audience = audience; }
	public Topic getTopic() { return topic; }
	public void setTopic(Topic topic) { this.topic = topic; }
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
	public Status getStatus() { return status; }
	public void setStatus(Status status) { this.status = status; }
	public Instant getCreatedAt() { return createdAt; }
	public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
	public Instant getUpdatedAt() { return updatedAt; }
	public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
	public Instant getAcknowledgedAt() { return acknowledgedAt; }
	public void setAcknowledgedAt(Instant acknowledgedAt) { this.acknowledgedAt = acknowledgedAt; }
	public Instant getResolvedAt() { return resolvedAt; }
	public void setResolvedAt(Instant resolvedAt) { this.resolvedAt = resolvedAt; }
}
