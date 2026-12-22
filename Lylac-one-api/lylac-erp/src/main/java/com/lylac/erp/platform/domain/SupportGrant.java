package com.lylac.erp.platform.domain;

import java.time.Instant;

import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * A pharmacy owner's permission for Lylac-One support to read its books for a limited time (plan
 * V11.3, baseline 13.9): granted and revoked by the owner, and every read under it is audited in the
 * pharmacy's own audit trail.
 */
@Entity
@Table(name = "erp_support_grant", schema = "lylac_erp")
public class SupportGrant extends BusinessScopedEntity {

	@Column(name = "reason", nullable = false, length = 300, updatable = false)
	private String reason;

	@Column(name = "granted_by_id", updatable = false)
	private Long grantedById;

	@Column(name = "granted_by_name", length = 120, updatable = false)
	private String grantedByName;

	@Column(name = "expires_at", nullable = false, updatable = false)
	private Instant expiresAt;

	@Column(name = "revoked_at")
	private Instant revokedAt;

	@Column(name = "revoked_by_name", length = 120)
	private String revokedByName;

	public boolean activeAt(Instant t) {
		return revokedAt == null && expiresAt.isAfter(t);
	}

	public String getReason() { return reason; }
	public void setReason(String v) { this.reason = v; }
	public Long getGrantedById() { return grantedById; }
	public void setGrantedById(Long v) { this.grantedById = v; }
	public String getGrantedByName() { return grantedByName; }
	public void setGrantedByName(String v) { this.grantedByName = v; }
	public Instant getExpiresAt() { return expiresAt; }
	public void setExpiresAt(Instant v) { this.expiresAt = v; }
	public Instant getRevokedAt() { return revokedAt; }
	public void setRevokedAt(Instant v) { this.revokedAt = v; }
	public String getRevokedByName() { return revokedByName; }
	public void setRevokedByName(String v) { this.revokedByName = v; }
}
