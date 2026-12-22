package com.lylac.erp.audit.domain;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * One append-only audit record (plan V1.7, baseline 5.21). A database trigger refuses UPDATE and
 * DELETE on the table, whoever the database user is. Business id is null for platform events and
 * for failed sign-ins of unknown users.
 */
@Entity
@Table(name = "erp_audit_event", schema = "lylac_erp")
public class AuditEvent {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "business_id", updatable = false)
	private Integer businessId;

	@Column(name = "branch_id", updatable = false)
	private Integer branchId;

	@Column(name = "actor_user_id", updatable = false)
	private Long actorUserId;

	@Column(name = "actor_name", length = 120, updatable = false)
	private String actorName;

	@Column(name = "entity_type", nullable = false, length = 60, updatable = false)
	private String entityType;

	@Column(name = "entity_id", length = 60, updatable = false)
	private String entityId;

	@Column(name = "action", nullable = false, length = 40, updatable = false)
	private String action;

	@Column(name = "before_json", columnDefinition = "text", updatable = false)
	private String beforeJson;

	@Column(name = "after_json", columnDefinition = "text", updatable = false)
	private String afterJson;

	@Column(name = "ip_address", length = 64, updatable = false)
	private String ipAddress;

	@Column(name = "user_agent", length = 300, updatable = false)
	private String userAgent;

	@Column(name = "occurred_at", nullable = false, updatable = false)
	private Instant occurredAt = Instant.now();

	public Long getId() { return id; }
	public Integer getBusinessId() { return businessId; }
	public void setBusinessId(Integer businessId) { this.businessId = businessId; }
	public Integer getBranchId() { return branchId; }
	public void setBranchId(Integer branchId) { this.branchId = branchId; }
	public Long getActorUserId() { return actorUserId; }
	public void setActorUserId(Long actorUserId) { this.actorUserId = actorUserId; }
	public String getActorName() { return actorName; }
	public void setActorName(String actorName) { this.actorName = actorName; }
	public String getEntityType() { return entityType; }
	public void setEntityType(String entityType) { this.entityType = entityType; }
	public String getEntityId() { return entityId; }
	public void setEntityId(String entityId) { this.entityId = entityId; }
	public String getAction() { return action; }
	public void setAction(String action) { this.action = action; }
	public String getBeforeJson() { return beforeJson; }
	public void setBeforeJson(String beforeJson) { this.beforeJson = beforeJson; }
	public String getAfterJson() { return afterJson; }
	public void setAfterJson(String afterJson) { this.afterJson = afterJson; }
	public String getIpAddress() { return ipAddress; }
	public void setIpAddress(String ipAddress) { this.ipAddress = ipAddress; }
	public String getUserAgent() { return userAgent; }
	public void setUserAgent(String userAgent) { this.userAgent = userAgent; }
	public Instant getOccurredAt() { return occurredAt; }
}
