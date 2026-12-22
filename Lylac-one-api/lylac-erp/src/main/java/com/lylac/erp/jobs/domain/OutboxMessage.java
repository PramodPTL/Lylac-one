package com.lylac.erp.jobs.domain;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A message written in the same transaction as the business change that causes it (transactional
 * outbox, plan V1.9). The dispatcher sends it later through a channel adapter.
 */
@Entity
@Table(name = "erp_outbox_message", schema = "lylac_erp")
public class OutboxMessage {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "business_id")
	private Integer businessId;

	@Column(name = "channel", nullable = false, length = 20)
	private String channel;

	@Column(name = "recipient", nullable = false, length = 200)
	private String recipient;

	@Column(name = "subject", length = 200)
	private String subject;

	@Column(name = "body", columnDefinition = "text")
	private String body;

	@Column(name = "status", nullable = false, length = 20)
	private String status = "PENDING";

	@Column(name = "attempts", nullable = false)
	private int attempts;

	@Column(name = "idempotency_key", nullable = false, unique = true, length = 200)
	private String idempotencyKey;

	@Column(name = "last_error", length = 1000)
	private String lastError;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt = Instant.now();

	@Column(name = "sent_at")
	private Instant sentAt;

	public Long getId() { return id; }
	public Integer getBusinessId() { return businessId; }
	public void setBusinessId(Integer businessId) { this.businessId = businessId; }
	public String getChannel() { return channel; }
	public void setChannel(String channel) { this.channel = channel; }
	public String getRecipient() { return recipient; }
	public void setRecipient(String recipient) { this.recipient = recipient; }
	public String getSubject() { return subject; }
	public void setSubject(String subject) { this.subject = subject; }
	public String getBody() { return body; }
	public void setBody(String body) { this.body = body; }
	public String getStatus() { return status; }
	public int getAttempts() { return attempts; }
	public String getIdempotencyKey() { return idempotencyKey; }
	public void setIdempotencyKey(String key) { this.idempotencyKey = key; }
	public String getLastError() { return lastError; }
	public Instant getSentAt() { return sentAt; }

	public void sent() {
		attempts++;
		status = "SENT";
		sentAt = Instant.now();
		lastError = null;
	}

	public void failed(String error) {
		attempts++;
		lastError = error == null ? "error" : (error.length() > 1000 ? error.substring(0, 1000) : error);
		status = attempts >= BackgroundJob.MAX_ATTEMPTS ? "FAILED" : "PENDING";
	}
}
