package com.lylac.erp.platform.domain;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One platform permission held by one platform (SUPERADMIN) user (plan V11.3); separate from pharmacy roles. */
@Entity
@Table(name = "erp_platform_permission", schema = "lylac_erp")
public class PlatformPermissionGrant {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "user_id", nullable = false, updatable = false)
	private Long userId;

	@Column(name = "permission", nullable = false, length = 40, updatable = false)
	private String permission;

	@Column(name = "granted_by_id", updatable = false)
	private Long grantedById;

	@Column(name = "granted_at", nullable = false, updatable = false)
	private Instant grantedAt = Instant.now();

	public Long getId() { return id; }
	public Long getUserId() { return userId; }
	public void setUserId(Long v) { this.userId = v; }
	public String getPermission() { return permission; }
	public void setPermission(String v) { this.permission = v; }
	public Long getGrantedById() { return grantedById; }
	public void setGrantedById(Long v) { this.grantedById = v; }
	public Instant getGrantedAt() { return grantedAt; }
}
