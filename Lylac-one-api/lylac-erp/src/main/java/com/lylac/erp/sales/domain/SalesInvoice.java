package com.lylac.erp.sales.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.lylac.erp.common.domain.BranchScopedEntity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

/**
 * A GST sales invoice (plan V6.3), from the counter (POS) or for an online order at dispatch. Issued
 * when saved and never edited; returns go through a sales return (credit note).
 */
@Entity
@Table(name = "erp_sales_invoice", schema = "lylac_erp")
public class SalesInvoice extends BranchScopedEntity {

	/** The GST registration it was issued under (ADR 0054); null for an unregistered business. */
	@Column(name = "registration_id")
	private Long registrationId;

	/** The business's GSTIN printed on it when issued (the seller GSTIN on a sale). */
	@Column(name = "own_gstin", length = 15)
	private String ownGstin;

	public static final String POS = "POS";
	public static final String ONLINE = "ONLINE";

	@Column(name = "number", nullable = false, length = 40, updatable = false)
	private String number;

	@Column(name = "channel", nullable = false, length = 10, updatable = false)
	private String channel;

	@Column(name = "customer_account_id", nullable = false, updatable = false)
	private Long customerAccountId;

	@Column(name = "pos_session_id", updatable = false)
	private Long posSessionId;

	@Column(name = "order_id", updatable = false)
	private Long orderId;

	@Column(name = "invoice_date", nullable = false, updatable = false)
	private LocalDate invoiceDate;

	@Column(name = "place_of_supply", length = 2, updatable = false)
	private String placeOfSupply;

	/** For an online order: DELIVERY or PICKUP, which decides the place of supply (GST fix plan S1). */
	@Column(name = "delivery_method", length = 10, updatable = false)
	private String deliveryMethod;

	@Column(name = "taxable_total", nullable = false, precision = 18, scale = 2)
	private BigDecimal taxableTotal = BigDecimal.ZERO;

	@Column(name = "tax_total", nullable = false, precision = 18, scale = 2)
	private BigDecimal taxTotal = BigDecimal.ZERO;

	@Column(name = "discount_total", nullable = false, precision = 18, scale = 2)
	private BigDecimal discountTotal = BigDecimal.ZERO;

	@Column(name = "round_off", nullable = false, precision = 18, scale = 2)
	private BigDecimal roundOff = BigDecimal.ZERO;

	@Column(name = "grand_total", nullable = false, precision = 18, scale = 2)
	private BigDecimal grandTotal = BigDecimal.ZERO;

	/** Sold on credit: what the customer still owes on this invoice (payments in phase 7 reduce it). */
	@Column(name = "credit_amount", nullable = false, precision = 18, scale = 2)
	private BigDecimal creditAmount = BigDecimal.ZERO;

	@Column(name = "due_date")
	private LocalDate dueDate;

	// prescription details (V6.4, D18)
	@Column(name = "prescriber_name", length = 120, updatable = false)
	private String prescriberName;

	@Column(name = "prescriber_registration", length = 40, updatable = false)
	private String prescriberRegistration;

	@Column(name = "patient_name", length = 120, updatable = false)
	private String patientName;

	@Column(name = "prescription_ref", length = 60, updatable = false)
	private String prescriptionRef;

	@Column(name = "journal_entry_id")
	private Long journalEntryId;

	@Column(name = "issued_by", updatable = false)
	private Long issuedBy;

	/** The counter's own key for the bill: sending the same sale again returns this invoice. */
	@Column(name = "idempotency_key", length = 80, updatable = false)
	private String idempotencyKey;

	/** SHA-256 of the sale as it was sent, so a key reused for a different bill is refused. */
	@Column(name = "request_hash", length = 64, updatable = false)
	private String requestHash;

	@OneToMany(mappedBy = "invoice", cascade = CascadeType.PERSIST, fetch = FetchType.LAZY)
	@OrderBy("lineNo")
	private List<SalesInvoiceLine> lines = new ArrayList<>();

	@OneToMany(mappedBy = "invoice", cascade = CascadeType.PERSIST, fetch = FetchType.LAZY)
	@OrderBy("id")
	private List<SalesPayment> payments = new ArrayList<>();

	@OneToMany(mappedBy = "invoice", cascade = CascadeType.PERSIST, fetch = FetchType.LAZY)
	@OrderBy("lineNo")
	private List<SalesInvoiceCharge> charges = new ArrayList<>();

	public void addCharge(SalesInvoiceCharge charge) {
		charge.setInvoice(this);
		charge.setLineNo(charges.size() + 1);
		charges.add(charge);
	}

	public List<SalesInvoiceCharge> getCharges() { return charges; }

	public void addLine(SalesInvoiceLine line) {
		line.setInvoice(this);
		line.setLineNo(lines.size() + 1);
		lines.add(line);
	}

	public void addPayment(SalesPayment payment) {
		payment.setInvoice(this);
		payments.add(payment);
	}

	public boolean hasPrescription() {
		return prescriptionRef != null || prescriberName != null;
	}

	public String getNumber() { return number; }
	public void setNumber(String number) { this.number = number; }
	public String getChannel() { return channel; }
	public void setChannel(String channel) { this.channel = channel; }
	public Long getCustomerAccountId() { return customerAccountId; }
	public void setCustomerAccountId(Long customerAccountId) { this.customerAccountId = customerAccountId; }
	public Long getPosSessionId() { return posSessionId; }
	public void setPosSessionId(Long posSessionId) { this.posSessionId = posSessionId; }
	public Long getOrderId() { return orderId; }
	public void setOrderId(Long orderId) { this.orderId = orderId; }
	public LocalDate getInvoiceDate() { return invoiceDate; }
	public void setInvoiceDate(LocalDate invoiceDate) { this.invoiceDate = invoiceDate; }
	public String getPlaceOfSupply() { return placeOfSupply; }
	public void setPlaceOfSupply(String placeOfSupply) { this.placeOfSupply = placeOfSupply; }
	public String getDeliveryMethod() { return deliveryMethod; }
	public void setDeliveryMethod(String deliveryMethod) { this.deliveryMethod = deliveryMethod; }
	public BigDecimal getTaxableTotal() { return taxableTotal; }
	public void setTaxableTotal(BigDecimal taxableTotal) { this.taxableTotal = taxableTotal; }
	public BigDecimal getTaxTotal() { return taxTotal; }
	public void setTaxTotal(BigDecimal taxTotal) { this.taxTotal = taxTotal; }
	public BigDecimal getDiscountTotal() { return discountTotal; }
	public void setDiscountTotal(BigDecimal discountTotal) { this.discountTotal = discountTotal; }
	public BigDecimal getRoundOff() { return roundOff; }
	public void setRoundOff(BigDecimal roundOff) { this.roundOff = roundOff; }
	public BigDecimal getGrandTotal() { return grandTotal; }
	public void setGrandTotal(BigDecimal grandTotal) { this.grandTotal = grandTotal; }
	public BigDecimal getCreditAmount() { return creditAmount; }
	public void setCreditAmount(BigDecimal creditAmount) { this.creditAmount = creditAmount; }
	public LocalDate getDueDate() { return dueDate; }
	public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
	public String getPrescriberName() { return prescriberName; }
	public void setPrescriberName(String prescriberName) { this.prescriberName = prescriberName; }
	public String getPrescriberRegistration() { return prescriberRegistration; }
	public void setPrescriberRegistration(String prescriberRegistration) { this.prescriberRegistration = prescriberRegistration; }
	public String getPatientName() { return patientName; }
	public void setPatientName(String patientName) { this.patientName = patientName; }
	public String getPrescriptionRef() { return prescriptionRef; }
	public void setPrescriptionRef(String prescriptionRef) { this.prescriptionRef = prescriptionRef; }
	public Long getJournalEntryId() { return journalEntryId; }
	public void setJournalEntryId(Long journalEntryId) { this.journalEntryId = journalEntryId; }
	public Long getIssuedBy() { return issuedBy; }
	public void setIssuedBy(Long issuedBy) { this.issuedBy = issuedBy; }
	public String getIdempotencyKey() { return idempotencyKey; }
	public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
	public String getRequestHash() { return requestHash; }
	public void setRequestHash(String requestHash) { this.requestHash = requestHash; }
	public List<SalesInvoiceLine> getLines() { return lines; }
	public List<SalesPayment> getPayments() { return payments; }

	public Long getRegistrationId() { return registrationId; }
	public void setRegistrationId(Long registrationId) { this.registrationId = registrationId; }
	public String getOwnGstin() { return ownGstin; }
	public void setOwnGstin(String ownGstin) { this.ownGstin = ownGstin; }
}
