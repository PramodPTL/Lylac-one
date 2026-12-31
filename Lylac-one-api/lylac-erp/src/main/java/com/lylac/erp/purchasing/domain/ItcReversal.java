package com.lylac.erp.purchasing.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * Input tax credit reversed for stock that will never be sold or was refused by its supplier (GST fix plan E1,
 * E2): the share of the credit its purchase lines took, or the credit given for opening stock. Once per source.
 */
@Entity
@Table(name = "erp_itc_reversal", schema = "lylac_erp")
public class ItcReversal extends BusinessScopedEntity {

	public static final String PURCHASE = "PURCHASE";
	public static final String OPENING = "OPENING";

	@Column(name = "branch_id", nullable = false, updatable = false)
	private Integer branchId;

	@Column(name = "registration_id", updatable = false)
	private Long registrationId;

	@Column(name = "reason", nullable = false, length = 24, updatable = false)
	private String reason;

	@Column(name = "source_type", nullable = false, length = 30, updatable = false)
	private String sourceType;

	@Column(name = "source_id", updatable = false)
	private Long sourceId;

	@Column(name = "source_key", nullable = false, length = 120, updatable = false)
	private String sourceKey;

	@Column(name = "batch_id", nullable = false, updatable = false)
	private Long batchId;

	@Column(name = "units", nullable = false, updatable = false)
	private int units;

	@Column(name = "basis", nullable = false, length = 10, updatable = false)
	private String basis;

	@Column(name = "reversal_date", nullable = false, updatable = false)
	private LocalDate reversalDate;

	@Column(name = "cgst", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal cgst;

	@Column(name = "sgst", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal sgst;

	@Column(name = "igst", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal igst;

	@Column(name = "cess", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal cess;

	@Column(name = "journal_entry_id")
	private Long journalEntryId;

	public BigDecimal total() {
		return cgst.add(sgst).add(igst).add(cess);
	}

	public Integer getBranchId() { return branchId; }
	public void setBranchId(Integer branchId) { this.branchId = branchId; }
	public Long getRegistrationId() { return registrationId; }
	public void setRegistrationId(Long registrationId) { this.registrationId = registrationId; }
	public String getReason() { return reason; }
	public void setReason(String reason) { this.reason = reason; }
	public String getSourceType() { return sourceType; }
	public void setSourceType(String sourceType) { this.sourceType = sourceType; }
	public Long getSourceId() { return sourceId; }
	public void setSourceId(Long sourceId) { this.sourceId = sourceId; }
	public String getSourceKey() { return sourceKey; }
	public void setSourceKey(String sourceKey) { this.sourceKey = sourceKey; }
	public Long getBatchId() { return batchId; }
	public void setBatchId(Long batchId) { this.batchId = batchId; }
	public int getUnits() { return units; }
	public void setUnits(int units) { this.units = units; }
	public String getBasis() { return basis; }
	public void setBasis(String basis) { this.basis = basis; }
	public LocalDate getReversalDate() { return reversalDate; }
	public void setReversalDate(LocalDate reversalDate) { this.reversalDate = reversalDate; }
	public BigDecimal getCgst() { return cgst; }
	public void setCgst(BigDecimal cgst) { this.cgst = cgst; }
	public BigDecimal getSgst() { return sgst; }
	public void setSgst(BigDecimal sgst) { this.sgst = sgst; }
	public BigDecimal getIgst() { return igst; }
	public void setIgst(BigDecimal igst) { this.igst = igst; }
	public BigDecimal getCess() { return cess; }
	public void setCess(BigDecimal cess) { this.cess = cess; }
	public Long getJournalEntryId() { return journalEntryId; }
	public void setJournalEntryId(Long journalEntryId) { this.journalEntryId = journalEntryId; }
}
