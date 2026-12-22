package com.lylac.erp.purchasing.domain;

import com.lylac.erp.common.domain.BranchScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * The record that goods on a bill were received and accepted into stock (plan V5.2), kept apart from
 * the bill so receipt and invoice stay separately traceable. Stock movements point at it.
 */
@Entity
@Table(name = "erp_goods_receipt", schema = "lylac_erp")
public class GoodsReceipt extends BranchScopedEntity {

	@Column(name = "number", nullable = false, length = 40, updatable = false)
	private String number;

	@Column(name = "invoice_id", nullable = false, updatable = false)
	private Long invoiceId;

	@Column(name = "supplier_id", nullable = false, updatable = false)
	private Long supplierId;

	@Column(name = "received_by", updatable = false)
	private Long receivedBy;

	@Column(name = "units", nullable = false, updatable = false)
	private int units;

	public String getNumber() { return number; }
	public void setNumber(String number) { this.number = number; }
	public Long getInvoiceId() { return invoiceId; }
	public void setInvoiceId(Long invoiceId) { this.invoiceId = invoiceId; }
	public Long getSupplierId() { return supplierId; }
	public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
	public Long getReceivedBy() { return receivedBy; }
	public void setReceivedBy(Long receivedBy) { this.receivedBy = receivedBy; }
	public int getUnits() { return units; }
	public void setUnits(int units) { this.units = units; }
}
