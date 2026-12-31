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

/**
 * A charge on an invoice that is not a product: the delivery charge of an online order, with its own tax (GST fix
 * plan S4). A cart with several rates has one row per rate, the charge shared across them by value.
 */
@Entity
@Table(name = "erp_sales_invoice_charge", schema = "lylac_erp")
public class SalesInvoiceCharge {

	public static final String DELIVERY = "DELIVERY";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "invoice_id", nullable = false, updatable = false)
	private SalesInvoice invoice;

	@Column(name = "business_id", nullable = false, updatable = false)
	private Integer businessId;

	@Column(name = "line_no", nullable = false, updatable = false)
	private int lineNo;

	@Column(name = "kind", nullable = false, length = 12, updatable = false)
	private String kind = DELIVERY;

	/** SAME_AS_GOODS or SEPARATE_SERVICE, the business's setting when it was invoiced. */
	@Column(name = "treatment", nullable = false, length = 20, updatable = false)
	private String treatment;

	/** What the customer paid for it, GST included. */
	@Column(name = "amount", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal amount;

	@Embedded
	private TaxSnapshot tax;

	@Column(name = "refunded", nullable = false)
	private boolean refunded;

	public Long getId() { return id; }
	public SalesInvoice getInvoice() { return invoice; }
	void setInvoice(SalesInvoice invoice) { this.invoice = invoice; }
	public Integer getBusinessId() { return businessId; }
	public void setBusinessId(Integer businessId) { this.businessId = businessId; }
	public int getLineNo() { return lineNo; }
	void setLineNo(int lineNo) { this.lineNo = lineNo; }
	public String getKind() { return kind; }
	public void setKind(String kind) { this.kind = kind; }
	public String getTreatment() { return treatment; }
	public void setTreatment(String treatment) { this.treatment = treatment; }
	public BigDecimal getAmount() { return amount; }
	public void setAmount(BigDecimal amount) { this.amount = amount; }
	public TaxSnapshot getTax() { return tax; }
	public void setTax(TaxSnapshot tax) { this.tax = tax; }
	public boolean isRefunded() { return refunded; }
	public void setRefunded(boolean refunded) { this.refunded = refunded; }
}
