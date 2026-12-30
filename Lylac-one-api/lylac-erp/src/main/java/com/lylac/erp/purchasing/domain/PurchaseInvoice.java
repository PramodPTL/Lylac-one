package com.lylac.erp.purchasing.domain;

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
import jakarta.persistence.Version;

/**
 * A supplier's bill entered by the pharmacy (plan V5.2). A draft changes nothing; receiving it books
 * the batches into stock through a goods receipt and posts the bill to the books, in one transaction.
 */
@Entity
@Table(name = "erp_purchase_invoice", schema = "lylac_erp")
public class PurchaseInvoice extends BranchScopedEntity {

	/** The GST registration it was issued under (ADR 0053); null for an unregistered business. */
	@Column(name = "registration_id")
	private Long registrationId;

	/** The business's GSTIN printed on it when issued (the seller GSTIN on a sale). */
	@Column(name = "own_gstin", length = 15)
	private String ownGstin;

	public static final String DRAFT = "DRAFT";
	public static final String RECEIVED = "RECEIVED";
	public static final String CANCELLED = "CANCELLED";

	@Column(name = "number", length = 40)
	private String number;

	@Column(name = "supplier_id", nullable = false)
	private Long supplierId;

	@Column(name = "supplier_invoice_no", nullable = false, length = 40)
	private String supplierInvoiceNo;

	@Column(name = "invoice_date", nullable = false)
	private LocalDate invoiceDate;

	@Column(name = "due_date")
	private LocalDate dueDate;

	@Column(name = "status", nullable = false, length = 12)
	private String status = DRAFT;

	@Column(name = "taxable_total", nullable = false, precision = 18, scale = 2)
	private BigDecimal taxableTotal = BigDecimal.ZERO;

	@Column(name = "tax_total", nullable = false, precision = 18, scale = 2)
	private BigDecimal taxTotal = BigDecimal.ZERO;

	@Column(name = "round_off", nullable = false, precision = 18, scale = 2)
	private BigDecimal roundOff = BigDecimal.ZERO;

	@Column(name = "grand_total", nullable = false, precision = 18, scale = 2)
	private BigDecimal grandTotal = BigDecimal.ZERO;

	@Column(name = "notes", length = 300)
	private String notes;

	@Column(name = "journal_entry_id")
	private Long journalEntryId;

	@Column(name = "received_by")
	private Long receivedBy;

	@Column(name = "received_at")
	private Instant receivedAt;

	@Version
	@Column(name = "version", nullable = false)
	private long version;

	@OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
	@OrderBy("lineNo")
	private List<PurchaseInvoiceLine> lines = new ArrayList<>();

	public void addLine(PurchaseInvoiceLine line) {
		line.setInvoice(this);
		line.setLineNo(lines.size() + 1);
		lines.add(line);
	}

	public boolean isDraft() { return DRAFT.equals(status); }

	public String getNumber() { return number; }
	public void setNumber(String number) { this.number = number; }
	public Long getSupplierId() { return supplierId; }
	public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
	public String getSupplierInvoiceNo() { return supplierInvoiceNo; }
	public void setSupplierInvoiceNo(String supplierInvoiceNo) { this.supplierInvoiceNo = supplierInvoiceNo; }
	public LocalDate getInvoiceDate() { return invoiceDate; }
	public void setInvoiceDate(LocalDate invoiceDate) { this.invoiceDate = invoiceDate; }
	public LocalDate getDueDate() { return dueDate; }
	public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
	public BigDecimal getTaxableTotal() { return taxableTotal; }
	public void setTaxableTotal(BigDecimal taxableTotal) { this.taxableTotal = taxableTotal; }
	public BigDecimal getTaxTotal() { return taxTotal; }
	public void setTaxTotal(BigDecimal taxTotal) { this.taxTotal = taxTotal; }
	public BigDecimal getRoundOff() { return roundOff; }
	public void setRoundOff(BigDecimal roundOff) { this.roundOff = roundOff; }
	public BigDecimal getGrandTotal() { return grandTotal; }
	public void setGrandTotal(BigDecimal grandTotal) { this.grandTotal = grandTotal; }
	public String getNotes() { return notes; }
	public void setNotes(String notes) { this.notes = notes; }
	public Long getJournalEntryId() { return journalEntryId; }
	public void setJournalEntryId(Long journalEntryId) { this.journalEntryId = journalEntryId; }
	public Long getReceivedBy() { return receivedBy; }
	public void setReceivedBy(Long receivedBy) { this.receivedBy = receivedBy; }
	public Instant getReceivedAt() { return receivedAt; }
	public void setReceivedAt(Instant receivedAt) { this.receivedAt = receivedAt; }
	public List<PurchaseInvoiceLine> getLines() { return lines; }

	public Long getRegistrationId() { return registrationId; }
	public void setRegistrationId(Long registrationId) { this.registrationId = registrationId; }
	public String getOwnGstin() { return ownGstin; }
	public void setOwnGstin(String ownGstin) { this.ownGstin = ownGstin; }
}
