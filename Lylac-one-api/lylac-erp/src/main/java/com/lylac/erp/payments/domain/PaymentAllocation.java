package com.lylac.erp.payments.domain;

import java.math.BigDecimal;

import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Part of a payment set against one invoice or bill (plan V7.1). */
@Entity
@Table(name = "erp_payment_allocation", schema = "lylac_erp")
public class PaymentAllocation extends BusinessScopedEntity {

	public static final String SALES_INVOICE = "SALES_INVOICE";
	public static final String PURCHASE_INVOICE = "PURCHASE_INVOICE";

	@Column(name = "payment_id", nullable = false, updatable = false)
	private Long paymentId;

	@Column(name = "document_type", nullable = false, length = 20, updatable = false)
	private String documentType;

	@Column(name = "document_id", nullable = false, updatable = false)
	private Long documentId;

	@Column(name = "amount", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal amount;

	@Column(name = "reversed", nullable = false)
	private boolean reversed;

	public Long getPaymentId() { return paymentId; }
	public void setPaymentId(Long v) { this.paymentId = v; }
	public String getDocumentType() { return documentType; }
	public void setDocumentType(String v) { this.documentType = v; }
	public Long getDocumentId() { return documentId; }
	public void setDocumentId(Long v) { this.documentId = v; }
	public BigDecimal getAmount() { return amount; }
	public void setAmount(BigDecimal v) { this.amount = v; }
	public boolean isReversed() { return reversed; }
	public void setReversed(boolean v) { this.reversed = v; }
}
