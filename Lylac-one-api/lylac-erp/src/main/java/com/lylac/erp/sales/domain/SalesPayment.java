package com.lylac.erp.sales.domain;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * How a counter sale was paid (plan V6.2): recorded, never processed. Card and UPI money is taken on
 * the pharmacy's own terminal; Lylac-One only records the method, amount and reference.
 */
@Entity
@Table(name = "erp_sales_payment", schema = "lylac_erp")
public class SalesPayment {

	public static final String CASH = "CASH";
	public static final String UPI = "UPI";
	public static final String CARD = "CARD";
	public static final String CREDIT = "CREDIT";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "invoice_id", nullable = false, updatable = false)
	private SalesInvoice invoice;

	@Column(name = "business_id", nullable = false, updatable = false)
	private Integer businessId;

	@Column(name = "method", nullable = false, length = 10, updatable = false)
	private String method;

	@Column(name = "amount", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal amount;

	@Column(name = "reference", length = 60, updatable = false)
	private String reference;

	public Long getId() { return id; }
	void setInvoice(SalesInvoice invoice) { this.invoice = invoice; }
	public Integer getBusinessId() { return businessId; }
	public void setBusinessId(Integer businessId) { this.businessId = businessId; }
	public String getMethod() { return method; }
	public void setMethod(String method) { this.method = method; }
	public BigDecimal getAmount() { return amount; }
	public void setAmount(BigDecimal amount) { this.amount = amount; }
	public String getReference() { return reference; }
	public void setReference(String reference) { this.reference = reference; }
}
