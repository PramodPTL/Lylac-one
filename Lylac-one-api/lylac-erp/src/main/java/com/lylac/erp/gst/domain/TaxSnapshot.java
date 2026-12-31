package com.lylac.erp.gst.domain;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * GST of one document line, worked out once when the document is issued and never recomputed (plan
 * V4.4): a later rate change leaves issued documents as they were. Purchase, sales, return and
 * expense lines embed it.
 */
@Embeddable
public class TaxSnapshot {

	@Column(name = "hsn_code", length = 8)
	private String hsnCode;

	@Column(name = "taxable_value", nullable = false, precision = 18, scale = 2)
	private BigDecimal taxableValue = BigDecimal.ZERO;

	@Column(name = "gst_rate", nullable = false, precision = 5, scale = 2)
	private BigDecimal rate = BigDecimal.ZERO;

	@Column(name = "cgst", nullable = false, precision = 18, scale = 2)
	private BigDecimal cgst = BigDecimal.ZERO;

	@Column(name = "sgst", nullable = false, precision = 18, scale = 2)
	private BigDecimal sgst = BigDecimal.ZERO;

	@Column(name = "igst", nullable = false, precision = 18, scale = 2)
	private BigDecimal igst = BigDecimal.ZERO;

	@Column(name = "cess", nullable = false, precision = 18, scale = 2)
	private BigDecimal cess = BigDecimal.ZERO;

	/** TAXABLE, NIL, EXEMPT, NON_GST or COMPOSITION (a composition dealer charges no GST). */
	@Column(name = "tax_category", nullable = false, length = 12)
	private String category = "TAXABLE";

	protected TaxSnapshot() {
	}

	public TaxSnapshot(String hsnCode, BigDecimal taxableValue, BigDecimal rate, BigDecimal cgst, BigDecimal sgst,
			BigDecimal igst, BigDecimal cess, String category) {
		this.hsnCode = hsnCode;
		this.taxableValue = taxableValue;
		this.rate = rate;
		this.cgst = cgst;
		this.sgst = sgst;
		this.igst = igst;
		this.cess = cess;
		this.category = category;
	}

	/** The same figures in a new snapshot, for another record (a snapshot belongs to one row). */
	public TaxSnapshot copy() {
		return new TaxSnapshot(hsnCode, taxableValue, rate, cgst, sgst, igst, cess, category);
	}

	public BigDecimal tax() {
		return cgst.add(sgst).add(igst).add(cess);
	}

	public BigDecimal total() {
		return taxableValue.add(tax());
	}

	public boolean interState() {
		return igst.signum() != 0;
	}

	public String getHsnCode() { return hsnCode; }
	public BigDecimal getTaxableValue() { return taxableValue; }
	public BigDecimal getRate() { return rate; }
	public BigDecimal getCgst() { return cgst; }
	public BigDecimal getSgst() { return sgst; }
	public BigDecimal getIgst() { return igst; }
	public BigDecimal getCess() { return cess; }
	public String getCategory() { return category; }
}
