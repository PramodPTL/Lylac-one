package com.lylac.erp.sales.domain;

import java.math.BigDecimal;
import java.time.Instant;

import com.lylac.erp.common.domain.BranchScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** A cashier's shift at a counter (plan V6.1): sales are rung up in an open session; phase 7 closes the cash. */
@Entity
@Table(name = "erp_pos_session", schema = "lylac_erp")
public class PosSession extends BranchScopedEntity {

	public static final String OPEN = "OPEN";
	public static final String CLOSED = "CLOSED";

	@Column(name = "number", nullable = false, length = 40, updatable = false)
	private String number;

	@Column(name = "counter_name", nullable = false, length = 40)
	private String counterName;

	@Column(name = "cashier_user_id", nullable = false, updatable = false)
	private Long cashierUserId;

	@Column(name = "cashier_name", length = 120, updatable = false)
	private String cashierName;

	@Column(name = "opening_float", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal openingFloat = BigDecimal.ZERO;

	@Column(name = "status", nullable = false, length = 10)
	private String status = OPEN;

	@Column(name = "closed_at")
	private Instant closedAt;

	/** Cash the drawer should hold at closing: float plus cash taken less cash refunded. */
	@Column(name = "expected_cash", precision = 18, scale = 2)
	private BigDecimal expectedCash;

	@Column(name = "counted_cash", precision = 18, scale = 2)
	private BigDecimal countedCash;

	@Version
	@Column(name = "version", nullable = false)
	private long version;

	public boolean isOpen() { return OPEN.equals(status); }

	public String getNumber() { return number; }
	public void setNumber(String number) { this.number = number; }
	public String getCounterName() { return counterName; }
	public void setCounterName(String counterName) { this.counterName = counterName; }
	public Long getCashierUserId() { return cashierUserId; }
	public void setCashierUserId(Long cashierUserId) { this.cashierUserId = cashierUserId; }
	public String getCashierName() { return cashierName; }
	public void setCashierName(String cashierName) { this.cashierName = cashierName; }
	public BigDecimal getOpeningFloat() { return openingFloat; }
	public void setOpeningFloat(BigDecimal openingFloat) { this.openingFloat = openingFloat; }
	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
	public Instant getClosedAt() { return closedAt; }
	public void setClosedAt(Instant closedAt) { this.closedAt = closedAt; }
	public BigDecimal getExpectedCash() { return expectedCash; }
	public void setExpectedCash(BigDecimal expectedCash) { this.expectedCash = expectedCash; }
	public BigDecimal getCountedCash() { return countedCash; }
	public void setCountedCash(BigDecimal countedCash) { this.countedCash = countedCash; }
}
