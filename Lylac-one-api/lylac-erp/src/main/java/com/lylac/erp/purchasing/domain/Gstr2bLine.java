package com.lylac.erp.purchasing.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** One invoice a supplier reported in a GSTR-2B file, and the purchase bill it was matched to. */
@Entity
@Table(name = "erp_gstr2b_line", schema = "lylac_erp")
public class Gstr2bLine extends BusinessScopedEntity {

	public static final String MATCHED = "MATCHED";
	public static final String NEAR = "NEAR";
	public static final String CONFIRMED = "CONFIRMED";
	public static final String REJECTED = "REJECTED";
	public static final String NOT_IN_BOOKS = "NOT_IN_BOOKS";

	@Column(name = "import_id", nullable = false, updatable = false)
	private Long importId;

	@Column(name = "supplier_gstin", nullable = false, length = 15, updatable = false)
	private String supplierGstin;

	@Column(name = "supplier_name", length = 200, updatable = false)
	private String supplierName;

	@Column(name = "invoice_no", nullable = false, length = 40, updatable = false)
	private String invoiceNo;

	@Column(name = "invoice_date", nullable = false, updatable = false)
	private LocalDate invoiceDate;

	@Column(name = "taxable", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal taxable;

	@Column(name = "cgst", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal cgst;

	@Column(name = "sgst", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal sgst;

	@Column(name = "igst", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal igst;

	@Column(name = "cess", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal cess;

	@Column(name = "itc_available", nullable = false, updatable = false)
	private boolean itcAvailable;

	@Column(name = "match_status", nullable = false, length = 14)
	private String matchStatus;

	@Column(name = "purchase_invoice_id")
	private Long purchaseInvoiceId;

	/** A stock transfer invoiced by another GSTIN of the business, matched instead of a bill (GST fix plan R4). */
	@Column(name = "stock_transfer_id")
	private Long stockTransferId;

	@Column(name = "note", length = 300)
	private String note;

	@Version
	@Column(name = "version", nullable = false)
	private long version;

	public BigDecimal tax() {
		return cgst.add(sgst).add(igst).add(cess);
	}

	public Long getImportId() { return importId; }
	public void setImportId(Long importId) { this.importId = importId; }
	public String getSupplierGstin() { return supplierGstin; }
	public void setSupplierGstin(String supplierGstin) { this.supplierGstin = supplierGstin; }
	public String getSupplierName() { return supplierName; }
	public void setSupplierName(String supplierName) { this.supplierName = supplierName; }
	public String getInvoiceNo() { return invoiceNo; }
	public void setInvoiceNo(String invoiceNo) { this.invoiceNo = invoiceNo; }
	public LocalDate getInvoiceDate() { return invoiceDate; }
	public void setInvoiceDate(LocalDate invoiceDate) { this.invoiceDate = invoiceDate; }
	public BigDecimal getTaxable() { return taxable; }
	public void setTaxable(BigDecimal taxable) { this.taxable = taxable; }
	public BigDecimal getCgst() { return cgst; }
	public void setCgst(BigDecimal cgst) { this.cgst = cgst; }
	public BigDecimal getSgst() { return sgst; }
	public void setSgst(BigDecimal sgst) { this.sgst = sgst; }
	public BigDecimal getIgst() { return igst; }
	public void setIgst(BigDecimal igst) { this.igst = igst; }
	public BigDecimal getCess() { return cess; }
	public void setCess(BigDecimal cess) { this.cess = cess; }
	public boolean isItcAvailable() { return itcAvailable; }
	public void setItcAvailable(boolean itcAvailable) { this.itcAvailable = itcAvailable; }
	public String getMatchStatus() { return matchStatus; }
	public void setMatchStatus(String matchStatus) { this.matchStatus = matchStatus; }
	public Long getPurchaseInvoiceId() { return purchaseInvoiceId; }
	public void setPurchaseInvoiceId(Long purchaseInvoiceId) { this.purchaseInvoiceId = purchaseInvoiceId; }
	public Long getStockTransferId() { return stockTransferId; }
	public void setStockTransferId(Long stockTransferId) { this.stockTransferId = stockTransferId; }
	public String getNote() { return note; }
	public void setNote(String note) { this.note = note; }
}
