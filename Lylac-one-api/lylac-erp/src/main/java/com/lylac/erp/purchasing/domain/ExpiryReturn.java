package com.lylac.erp.purchasing.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.lylac.erp.common.domain.BranchScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** Expired stock sent back to a supplier (plan V8.2): written off when it leaves, and the supplier's credit note recovers what it gives back. */
@Entity
@Table(name = "erp_expiry_return", schema = "lylac_erp")
public class ExpiryReturn extends BranchScopedEntity {

	/** The GST registration it was issued under (ADR 0054); null for an unregistered business. */
	@Column(name = "registration_id")
	private Long registrationId;

	/** The business's GSTIN printed on it when issued (the seller GSTIN on a sale). */
	@Column(name = "own_gstin", length = 15)
	private String ownGstin;

	public static final String SENT = "SENT";
	public static final String CREDITED = "CREDITED";
	public static final String REJECTED = "REJECTED";

	@Column(name = "number", nullable = false, length = 40, updatable = false)
	private String number;

	@Column(name = "supplier_id", nullable = false, updatable = false)
	private Long supplierId;

	@Column(name = "return_date", nullable = false, updatable = false)
	private LocalDate returnDate;

	@Column(name = "note", length = 300)
	private String note;

	@Column(name = "status", nullable = false, length = 12)
	private String status = SENT;

	@Column(name = "cost_value", nullable = false, precision = 18, scale = 2)
	private BigDecimal costValue = BigDecimal.ZERO;

	@Column(name = "credit_note_no", length = 40)
	private String creditNoteNo;

	@Column(name = "credit_date")
	private LocalDate creditDate;

	@Column(name = "credit_taxable", nullable = false, precision = 18, scale = 2)
	private BigDecimal creditTaxable = BigDecimal.ZERO;

	@Column(name = "credit_tax", nullable = false, precision = 18, scale = 2)
	private BigDecimal creditTax = BigDecimal.ZERO;

	@Column(name = "journal_entry_id")
	private Long journalEntryId;

	@Column(name = "credit_entry_id")
	private Long creditEntryId;

	@Version
	@Column(name = "version", nullable = false)
	private long version;

	public String getNumber() { return number; }
	public void setNumber(String v) { this.number = v; }
	public Long getSupplierId() { return supplierId; }
	public void setSupplierId(Long v) { this.supplierId = v; }
	public LocalDate getReturnDate() { return returnDate; }
	public void setReturnDate(LocalDate v) { this.returnDate = v; }
	public String getNote() { return note; }
	public void setNote(String v) { this.note = v; }
	public String getStatus() { return status; }
	public void setStatus(String v) { this.status = v; }
	public BigDecimal getCostValue() { return costValue; }
	public void setCostValue(BigDecimal v) { this.costValue = v; }
	public String getCreditNoteNo() { return creditNoteNo; }
	public void setCreditNoteNo(String v) { this.creditNoteNo = v; }
	public LocalDate getCreditDate() { return creditDate; }
	public void setCreditDate(LocalDate v) { this.creditDate = v; }
	public BigDecimal getCreditTaxable() { return creditTaxable; }
	public void setCreditTaxable(BigDecimal v) { this.creditTaxable = v; }
	public BigDecimal getCreditTax() { return creditTax; }
	public void setCreditTax(BigDecimal v) { this.creditTax = v; }
	public Long getJournalEntryId() { return journalEntryId; }
	public void setJournalEntryId(Long v) { this.journalEntryId = v; }
	public Long getCreditEntryId() { return creditEntryId; }
	public void setCreditEntryId(Long v) { this.creditEntryId = v; }
	public long getVersion() { return version; }

	@jakarta.persistence.OneToMany(mappedBy = "expiryReturn", cascade = jakarta.persistence.CascadeType.ALL, orphanRemoval = false)
	@jakarta.persistence.OrderBy("id")
	private java.util.List<ExpiryReturnLine> lines = new java.util.ArrayList<>();

	public java.util.List<ExpiryReturnLine> getLines() { return lines; }

	public void addLine(ExpiryReturnLine line) {
		line.setExpiryReturn(this);
		lines.add(line);
	}

	public Long getRegistrationId() { return registrationId; }
	public void setRegistrationId(Long registrationId) { this.registrationId = registrationId; }
	public String getOwnGstin() { return ownGstin; }
	public void setOwnGstin(String ownGstin) { this.ownGstin = ownGstin; }
}
