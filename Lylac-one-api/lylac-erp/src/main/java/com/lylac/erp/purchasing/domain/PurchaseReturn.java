package com.lylac.erp.purchasing.domain;

import java.math.BigDecimal;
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
 * Goods sent back to the supplier against a received bill (plan V5.4): stock leaves the batch, the
 * supplier owes the pharmacy the cost and the input tax back. Posted when saved.
 */
@Entity
@Table(name = "erp_purchase_return", schema = "lylac_erp")
public class PurchaseReturn extends BranchScopedEntity {

	/** The GST registration it was issued under (ADR 0054); null for an unregistered business. */
	@Column(name = "registration_id")
	private Long registrationId;

	/** The business's GSTIN printed on it when issued (the seller GSTIN on a sale). */
	@Column(name = "own_gstin", length = 15)
	private String ownGstin;

	@Column(name = "number", nullable = false, length = 40, updatable = false)
	private String number;

	@Column(name = "invoice_id", nullable = false, updatable = false)
	private Long invoiceId;

	@Column(name = "supplier_id", nullable = false, updatable = false)
	private Long supplierId;

	@Column(name = "return_date", nullable = false, updatable = false)
	private LocalDate returnDate;

	@Column(name = "reason", nullable = false, length = 200, updatable = false)
	private String reason;

	/** The supplier's credit note number, when it has sent one. */
	@Column(name = "supplier_credit_note", length = 40)
	private String supplierCreditNote;

	@Column(name = "total", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal total = BigDecimal.ZERO;

	@Column(name = "journal_entry_id")
	private Long journalEntryId;

	@OneToMany(mappedBy = "purchaseReturn", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
	@OrderBy("id")
	private List<PurchaseReturnLine> lines = new ArrayList<>();

	public void addLine(PurchaseReturnLine line) {
		line.setPurchaseReturn(this);
		lines.add(line);
	}

	public String getNumber() { return number; }
	public void setNumber(String number) { this.number = number; }
	public Long getInvoiceId() { return invoiceId; }
	public void setInvoiceId(Long invoiceId) { this.invoiceId = invoiceId; }
	public Long getSupplierId() { return supplierId; }
	public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
	public LocalDate getReturnDate() { return returnDate; }
	public void setReturnDate(LocalDate returnDate) { this.returnDate = returnDate; }
	public String getReason() { return reason; }
	public void setReason(String reason) { this.reason = reason; }
	public String getSupplierCreditNote() { return supplierCreditNote; }
	public void setSupplierCreditNote(String supplierCreditNote) { this.supplierCreditNote = supplierCreditNote; }
	public BigDecimal getTotal() { return total; }
	public void setTotal(BigDecimal total) { this.total = total; }
	public Long getJournalEntryId() { return journalEntryId; }
	public void setJournalEntryId(Long journalEntryId) { this.journalEntryId = journalEntryId; }
	public List<PurchaseReturnLine> getLines() { return lines; }

	public Long getRegistrationId() { return registrationId; }
	public void setRegistrationId(Long registrationId) { this.registrationId = registrationId; }
	public String getOwnGstin() { return ownGstin; }
	public void setOwnGstin(String ownGstin) { this.ownGstin = ownGstin; }
}
