package com.lylac.erp.sales.domain;

import java.math.BigDecimal;

import com.lylac.erp.gst.domain.TaxSnapshot;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** An invoice charge refunded on a credit note, with the tax it carried (GST fix plan S4); refunded once. */
@Entity
@Table(name = "erp_sales_return_charge", schema = "lylac_erp")
public class SalesReturnCharge {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "return_id", nullable = false, updatable = false)
	private SalesReturn salesReturn;

	@Column(name = "business_id", nullable = false, updatable = false)
	private Integer businessId;

	@Column(name = "invoice_charge_id", nullable = false, updatable = false)
	private Long invoiceChargeId;

	@Column(name = "amount", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal amount;

	@Embedded
	private TaxSnapshot tax;

	public Long getId() { return id; }
	void setSalesReturn(SalesReturn salesReturn) { this.salesReturn = salesReturn; }
	public Integer getBusinessId() { return businessId; }
	public void setBusinessId(Integer businessId) { this.businessId = businessId; }
	public Long getInvoiceChargeId() { return invoiceChargeId; }
	public void setInvoiceChargeId(Long invoiceChargeId) { this.invoiceChargeId = invoiceChargeId; }
	public BigDecimal getAmount() { return amount; }
	public void setAmount(BigDecimal amount) { this.amount = amount; }
	public TaxSnapshot getTax() { return tax; }
	public void setTax(TaxSnapshot tax) { this.tax = tax; }
}
