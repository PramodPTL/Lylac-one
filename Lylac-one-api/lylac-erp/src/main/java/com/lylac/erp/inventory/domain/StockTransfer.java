package com.lylac.erp.inventory.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * Stock moved from one branch to another (GST fix plan R4): on a delivery challan within one GSTIN, or on a tax invoice
 * with IGST between two GSTINs, whose credit the receiving GSTIN takes when it accepts the stock.
 */
@Entity
@Table(name = "erp_stock_transfer", schema = "lylac_erp")
public class StockTransfer extends BusinessScopedEntity {

	public static final String CHALLAN = "CHALLAN";
	public static final String TAX_INVOICE = "TAX_INVOICE";
	public static final String SENT = "SENT";
	public static final String RECEIVED = "RECEIVED";

	@Column(name = "number", nullable = false, length = 40, updatable = false)
	private String number;

	@Column(name = "kind", nullable = false, length = 12, updatable = false)
	private String kind;

	@Column(name = "status", nullable = false, length = 10)
	private String status;

	@Column(name = "from_branch_id", nullable = false, updatable = false)
	private Integer fromBranchId;

	@Column(name = "to_branch_id", nullable = false, updatable = false)
	private Integer toBranchId;

	@Column(name = "from_registration_id", updatable = false)
	private Long fromRegistrationId;

	@Column(name = "to_registration_id", updatable = false)
	private Long toRegistrationId;

	@Column(name = "from_gstin", length = 15, updatable = false)
	private String fromGstin;

	@Column(name = "to_gstin", length = 15, updatable = false)
	private String toGstin;

	@Column(name = "place_of_supply", length = 2, updatable = false)
	private String placeOfSupply;

	@Column(name = "transfer_date", nullable = false, updatable = false)
	private LocalDate transferDate;

	@Column(name = "received_date")
	private LocalDate receivedDate;

	@Column(name = "taxable_total", nullable = false, precision = 18, scale = 2)
	private BigDecimal taxableTotal = BigDecimal.ZERO;

	@Column(name = "cgst", nullable = false, precision = 18, scale = 2)
	private BigDecimal cgst = BigDecimal.ZERO;

	@Column(name = "sgst", nullable = false, precision = 18, scale = 2)
	private BigDecimal sgst = BigDecimal.ZERO;

	@Column(name = "igst", nullable = false, precision = 18, scale = 2)
	private BigDecimal igst = BigDecimal.ZERO;

	@Column(name = "cess", nullable = false, precision = 18, scale = 2)
	private BigDecimal cess = BigDecimal.ZERO;

	@Column(name = "grand_total", nullable = false, precision = 18, scale = 2)
	private BigDecimal grandTotal = BigDecimal.ZERO;

	@Column(name = "itc_status", length = 10)
	private String itcStatus;

	@Column(name = "itc_month")
	private LocalDate itcMonth;

	@Column(name = "note", length = 300)
	private String note;

	@Column(name = "journal_entry_id")
	private Long journalEntryId;

	@Column(name = "receive_journal_entry_id")
	private Long receiveJournalEntryId;

	@Version
	@Column(name = "version", nullable = false)
	private long version;

	@OneToMany(mappedBy = "transfer", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("lineNo")
	private List<StockTransferLine> lines = new ArrayList<>();

	public void addLine(StockTransferLine l) {
		l.setTransfer(this);
		lines.add(l);
	}

	public BigDecimal tax() {
		return cgst.add(sgst).add(igst).add(cess);
	}

	public String getNumber() { return number; }
	public void setNumber(String number) { this.number = number; }
	public String getKind() { return kind; }
	public void setKind(String kind) { this.kind = kind; }
	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
	public Integer getFromBranchId() { return fromBranchId; }
	public void setFromBranchId(Integer fromBranchId) { this.fromBranchId = fromBranchId; }
	public Integer getToBranchId() { return toBranchId; }
	public void setToBranchId(Integer toBranchId) { this.toBranchId = toBranchId; }
	public Long getFromRegistrationId() { return fromRegistrationId; }
	public void setFromRegistrationId(Long fromRegistrationId) { this.fromRegistrationId = fromRegistrationId; }
	public Long getToRegistrationId() { return toRegistrationId; }
	public void setToRegistrationId(Long toRegistrationId) { this.toRegistrationId = toRegistrationId; }
	public String getFromGstin() { return fromGstin; }
	public void setFromGstin(String fromGstin) { this.fromGstin = fromGstin; }
	public String getToGstin() { return toGstin; }
	public void setToGstin(String toGstin) { this.toGstin = toGstin; }
	public String getPlaceOfSupply() { return placeOfSupply; }
	public void setPlaceOfSupply(String placeOfSupply) { this.placeOfSupply = placeOfSupply; }
	public LocalDate getTransferDate() { return transferDate; }
	public void setTransferDate(LocalDate transferDate) { this.transferDate = transferDate; }
	public LocalDate getReceivedDate() { return receivedDate; }
	public void setReceivedDate(LocalDate receivedDate) { this.receivedDate = receivedDate; }
	public BigDecimal getTaxableTotal() { return taxableTotal; }
	public void setTaxableTotal(BigDecimal taxableTotal) { this.taxableTotal = taxableTotal; }
	public BigDecimal getCgst() { return cgst; }
	public void setCgst(BigDecimal cgst) { this.cgst = cgst; }
	public BigDecimal getSgst() { return sgst; }
	public void setSgst(BigDecimal sgst) { this.sgst = sgst; }
	public BigDecimal getIgst() { return igst; }
	public void setIgst(BigDecimal igst) { this.igst = igst; }
	public BigDecimal getCess() { return cess; }
	public void setCess(BigDecimal cess) { this.cess = cess; }
	public BigDecimal getGrandTotal() { return grandTotal; }
	public void setGrandTotal(BigDecimal grandTotal) { this.grandTotal = grandTotal; }
	public String getItcStatus() { return itcStatus; }
	public void setItcStatus(String itcStatus) { this.itcStatus = itcStatus; }
	public LocalDate getItcMonth() { return itcMonth; }
	public void setItcMonth(LocalDate itcMonth) { this.itcMonth = itcMonth; }
	public String getNote() { return note; }
	public void setNote(String note) { this.note = note; }
	public Long getJournalEntryId() { return journalEntryId; }
	public void setJournalEntryId(Long journalEntryId) { this.journalEntryId = journalEntryId; }
	public Long getReceiveJournalEntryId() { return receiveJournalEntryId; }
	public void setReceiveJournalEntryId(Long receiveJournalEntryId) { this.receiveJournalEntryId = receiveJournalEntryId; }
	public List<StockTransferLine> getLines() { return lines; }
}
