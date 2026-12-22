package com.lylac.erp.jobs.domain;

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
 * A unit of background work with retries (plan V1.9, baseline 10.3). The idempotency key is
 * unique, so enqueueing the same work twice creates one job (baseline 13.12).
 */
@Entity
@Table(name = "erp_background_job", schema = "lylac_erp")
public class BackgroundJob {

	public static final int MAX_ATTEMPTS = 5;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "business_id")
	private Integer businessId;

	@Column(name = "job_type", nullable = false, length = 60)
	private String type;

	@Column(name = "payload", columnDefinition = "text")
	private String payload;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 20)
	private JobStatus status = JobStatus.PENDING;

	@Column(name = "attempts", nullable = false)
	private int attempts;

	@Column(name = "next_run_at", nullable = false)
	private Instant nextRunAt = Instant.now();

	@Column(name = "idempotency_key", nullable = false, unique = true, length = 200)
	private String idempotencyKey;

	@Column(name = "result", columnDefinition = "text")
	private String result;

	@Column(name = "last_error", length = 1000)
	private String lastError;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt = Instant.now();

	@Column(name = "finished_at")
	private Instant finishedAt;

	public Long getId() { return id; }
	public Integer getBusinessId() { return businessId; }
	public void setBusinessId(Integer businessId) { this.businessId = businessId; }
	public String getType() { return type; }
	public void setType(String type) { this.type = type; }
	public String getPayload() { return payload; }
	public void setPayload(String payload) { this.payload = payload; }
	public JobStatus getStatus() { return status; }
	public int getAttempts() { return attempts; }
	public Instant getNextRunAt() { return nextRunAt; }
	public void setNextRunAt(Instant nextRunAt) { this.nextRunAt = nextRunAt; }
	public String getIdempotencyKey() { return idempotencyKey; }
	public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
	public String getResult() { return result; }
	public String getLastError() { return lastError; }
	public Instant getCreatedAt() { return createdAt; }
	public Instant getFinishedAt() { return finishedAt; }

	public void start() {
		status = JobStatus.RUNNING;
		attempts++;
	}

	public void succeed(String result) {
		status = JobStatus.DONE;
		this.result = result;
		finishedAt = Instant.now();
		lastError = null;
	}

	/** Back-off: 1, 2, 4, 8 minutes, then FAILED. */
	public void fail(String error) {
		lastError = error == null ? "error" : (error.length() > 1000 ? error.substring(0, 1000) : error);
		if (attempts >= MAX_ATTEMPTS) {
			status = JobStatus.FAILED;
			finishedAt = Instant.now();
		} else {
			status = JobStatus.PENDING;
			nextRunAt = Instant.now().plusSeconds(60L << (attempts - 1));
		}
	}
}
