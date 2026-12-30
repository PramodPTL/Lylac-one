package com.lylac.erp.sales.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.lylac.erp.common.domain.BranchScopedEntity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

/**
 * Goods a customer brings back (plan V6.6): the credit note is posted at once and the units wait in
 * quarantine for inspection; only an inspection can put them back on sale (returned medicines are
 * never restocked automatically).
 */
@Entity
@Table(name = "erp_sales_return", schema = "lylac_erp")
public class SalesReturn extends BranchScopedEntity {

	/** The GST registration it was issued under (ADR 0054); null for an unregistered business. */
	@Column(name = "registration_id")
	private Long registrationId;

	/** The business's GSTIN printed on it when issued (the seller GSTIN on a sale). */
	@Column(name = "own_gstin", length = 15)
	private String ownGstin;

	public static final String PENDING_INSPECTION = "PENDING_INSPECTION";
	public static final String INSPECTED = "INSPECTED";

	@Column(name = "number", nullable = false, length = 40, updatable = false)
	private String number;

	@Column(name = "invoice_id", nullable = false, updatable = false)
	private Long invoiceId;

	@Column(name = "customer_account_id", nullable = false, updatable = false)
	private Long customerAccountId;

	@Column(name = "return_date", nullable = false, updatable = false)
	private LocalDate returnDate;

	@Column(name = "reason", nullable = false, length = 200, updatable = false)
	private String reason;

	/** CASH, UPI, CARD (money back) or CREDIT (reduces what the customer owes). */
	@Column(name = "refund_method", nullable = false, length = 10, updatable = false)
	private String refundMethod;

	/** The counter session whose drawer paid a cash refund. */
	@Column(name = "pos_session_id", updatable = false)
	private Long posSessionId;

	/** True when the units were already put in quarantine (a dispatched online order cancelled). */
	@Column(name = "stock_quarantined_by_order", nullable = false, updatable = false)
	private boolean stockQuarantinedByOrder;

	@Column(name = "total", nullable = false, precision = 18, scale = 2)
	private BigDecimal total = BigDecimal.ZERO;

	@Column(name = "status", nullable = false, length = 20)
	private String status = PENDING_INSPECTION;

	@Column(name = "inspected_by")
	private Long inspectedBy;

	@Column(name = "inspected_at")
	private Instant inspectedAt;

	@Column(name = "journal_entry_id")
	private Long journalEntryId;

	@OneToMany(mappedBy = "salesReturn", cascade = CascadeType.PERSIST, fetch = FetchType.LAZY)
	@OrderBy("id")
	private List<SalesReturnLine> lines = new ArrayList<>();

	@OneToMany(mappedBy = "salesReturn", cascade = CascadeType.PERSIST, fetch = FetchType.LAZY)
	@OrderBy("id")
	private List<SalesReturnCharge> charges = new ArrayList<>();

	public void addCharge(SalesReturnCharge charge) {
		charge.setSalesReturn(this);
		charges.add(charge);
	}

	public List<SalesReturnCharge> getCharges() { return charges; }

	public void addLine(SalesReturnLine line) {
		line.setSalesReturn(this);
		lines.add(line);
	}

	public String getNumber() { return number; }
	public void setNumber(String number) { this.number = number; }
	public Long getInvoiceId() { return invoiceId; }
	public void setInvoiceId(Long invoiceId) { this.invoiceId = invoiceId; }
	public Long getCustomerAccountId() { return customerAccountId; }
	public void setCustomerAccountId(Long customerAccountId) { this.customerAccountId = customerAccountId; }
	public LocalDate getReturnDate() { return returnDate; }
	public void setReturnDate(LocalDate returnDate) { this.returnDate = returnDate; }
	public String getReason() { return reason; }
	public void setReason(String reason) { this.reason = reason; }
	public String getRefundMethod() { return refundMethod; }
	public void setRefundMethod(String refundMethod) { this.refundMethod = refundMethod; }
	public Long getPosSessionId() { return posSessionId; }
	public void setPosSessionId(Long posSessionId) { this.posSessionId = posSessionId; }
	public boolean isStockQuarantinedByOrder() { return stockQuarantinedByOrder; }
	public void setStockQuarantinedByOrder(boolean v) { this.stockQuarantinedByOrder = v; }
	public BigDecimal getTotal() { return total; }
	public void setTotal(BigDecimal total) { this.total = total; }
	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
	public Long getInspectedBy() { return inspectedBy; }
	public void setInspectedBy(Long inspectedBy) { this.inspectedBy = inspectedBy; }
	public Instant getInspectedAt() { return inspectedAt; }
	public void setInspectedAt(Instant inspectedAt) { this.inspectedAt = inspectedAt; }
	public Long getJournalEntryId() { return journalEntryId; }
	public void setJournalEntryId(Long journalEntryId) { this.journalEntryId = journalEntryId; }
	public List<SalesReturnLine> getLines() { return lines; }

	public Long getRegistrationId() { return registrationId; }
	public void setRegistrationId(Long registrationId) { this.registrationId = registrationId; }
	public String getOwnGstin() { return ownGstin; }
	public void setOwnGstin(String ownGstin) { this.ownGstin = ownGstin; }
}
