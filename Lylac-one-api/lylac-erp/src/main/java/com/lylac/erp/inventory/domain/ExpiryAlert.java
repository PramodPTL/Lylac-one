package com.lylac.erp.inventory.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.lylac.erp.common.domain.BranchScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** The daily expiry scan's result for one branch (plan V8.1): what expires within the alert window and what has expired, in units and at cost. */
@Entity
@Table(name = "erp_expiry_alert", schema = "lylac_erp")
public class ExpiryAlert extends BranchScopedEntity {

	@Column(name = "scan_date", nullable = false, updatable = false)
	private LocalDate scanDate;

	@Column(name = "window_days", nullable = false, updatable = false)
	private int windowDays;

	@Column(name = "near_batches", nullable = false)
	private int nearBatches;

	@Column(name = "near_units", nullable = false)
	private int nearUnits;

	@Column(name = "near_value", nullable = false, precision = 18, scale = 2)
	private BigDecimal nearValue = BigDecimal.ZERO;

	@Column(name = "expired_batches", nullable = false)
	private int expiredBatches;

	@Column(name = "expired_units", nullable = false)
	private int expiredUnits;

	@Column(name = "expired_value", nullable = false, precision = 18, scale = 2)
	private BigDecimal expiredValue = BigDecimal.ZERO;

	public LocalDate getScanDate() { return scanDate; }
	public void setScanDate(LocalDate v) { this.scanDate = v; }
	public int getWindowDays() { return windowDays; }
	public void setWindowDays(int v) { this.windowDays = v; }
	public int getNearBatches() { return nearBatches; }
	public void setNearBatches(int v) { this.nearBatches = v; }
	public int getNearUnits() { return nearUnits; }
	public void setNearUnits(int v) { this.nearUnits = v; }
	public BigDecimal getNearValue() { return nearValue; }
	public void setNearValue(BigDecimal v) { this.nearValue = v; }
	public int getExpiredBatches() { return expiredBatches; }
	public void setExpiredBatches(int v) { this.expiredBatches = v; }
	public int getExpiredUnits() { return expiredUnits; }
	public void setExpiredUnits(int v) { this.expiredUnits = v; }
	public BigDecimal getExpiredValue() { return expiredValue; }
	public void setExpiredValue(BigDecimal v) { this.expiredValue = v; }
}
