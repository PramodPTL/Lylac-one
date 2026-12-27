package com.lylac.erp.payments.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.accounting.application.PostingService;
import com.lylac.erp.accounting.application.PostingService.Leg;
import com.lylac.erp.accounting.application.PostingService.Posting;
import com.lylac.erp.accounting.domain.PostingRoles;
import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.numbering.application.NumberingService;
import com.lylac.erp.payments.domain.CashBankAccount;
import com.lylac.erp.payments.domain.Payment;
import com.lylac.erp.payments.domain.PaymentAllocation;
import com.lylac.erp.payments.infrastructure.PaymentAllocationRepository;
import com.lylac.erp.payments.infrastructure.PaymentRepository;
import com.lylac.erp.purchasing.application.PurchaseService;
import com.lylac.erp.purchasing.application.SupplierService;
import com.lylac.erp.sales.application.CustomerService;
import com.lylac.erp.sales.application.SalesService;
import com.lylac.erp.sales.domain.CustomerAccount;

/**
 * Payments in and out (plan V7.1, V7.2). A payment, its allocations to invoices and its journal entry
 * are separate linked rows. What is not allocated stays on the party's account as an advance.
 */
@Service
public class PaymentService {

	public static final String CUSTOMER = CustomerService.PARTY;
	public static final String SUPPLIER = SupplierService.PARTY;

	public record AllocationInput(Long documentId, BigDecimal amount) {
	}

	public record PaymentInput(String direction, String partyType, Long partyId, Long cashBankAccountId, String method,
			BigDecimal amount, LocalDate paymentDate, String reference, String notes, String idempotencyKey,
			List<AllocationInput> allocations) {
	}

	/** An invoice or bill with what is still owed on it. */
	public record OpenDocument(String documentType, Long documentId, String number, Long partyId, String partyName,
			LocalDate date, LocalDate dueDate, BigDecimal total, BigDecimal reduced, BigDecimal allocated, BigDecimal open,
			long daysOverdue) {
	}

	public record PartyAgeing(Long partyId, String partyName, BigDecimal notDue, BigDecimal days1to30,
			BigDecimal days31to60, BigDecimal days61to90, BigDecimal over90, BigDecimal total) {
	}

	private final PaymentRepository payments;
	private final PaymentAllocationRepository allocations;
	private final CashBankService cashBank;
	private final CustomerService customers;
	private final SupplierService suppliers;
	private final SalesService sales;
	private final PurchaseService purchases;
	private final PostingService posting;
	private final NumberingService numbering;
	private final AuditService audit;

	public PaymentService(PaymentRepository payments, PaymentAllocationRepository allocations, CashBankService cashBank,
			CustomerService customers, SupplierService suppliers, SalesService sales, PurchaseService purchases,
			PostingService posting, NumberingService numbering, AuditService audit) {
		this.payments = payments;
		this.allocations = allocations;
		this.cashBank = cashBank;
		this.customers = customers;
		this.suppliers = suppliers;
		this.sales = sales;
		this.purchases = purchases;
		this.posting = posting;
		this.numbering = numbering;
		this.audit = audit;
	}

	/**
	 * Records a payment and posts it: money in from a customer credits their receivable, money out to a
	 * supplier debits their payable (refunds go the other way). Replaying the same idempotency key returns
	 * the payment already made and creates nothing new.
	 */
	@Transactional
	public Payment record(PaymentInput in) {
		ErpContext c = ErpContextHolder.current();
		String key = in.idempotencyKey() == null || in.idempotencyKey().isBlank() ? null : in.idempotencyKey().trim();
		if (key != null) {
			Payment done = payments.findByBusinessIdAndIdempotencyKey(c.businessId(), key).orElse(null);
			if (done != null) {
				return done;
			}
		}
		String direction = upper(in.direction());
		String partyType = upper(in.partyType());
		String method = upper(in.method());
		if (!List.of(Payment.IN, Payment.OUT).contains(direction)) {
			throw ErpException.invalid("Direction must be IN or OUT");
		}
		if (!List.of("CASH", "UPI", "CARD", "BANK_TRANSFER", "CHEQUE").contains(method)) {
			throw ErpException.invalid("Method must be CASH, UPI, CARD, BANK_TRANSFER or CHEQUE");
		}
		BigDecimal amount = PostingService.money(in.amount() == null ? BigDecimal.ZERO : in.amount());
		if (amount.signum() <= 0) {
			throw ErpException.invalid("The amount must be more than 0");
		}
		String partyName = partyName(c.businessId(), partyType, in.partyId());
		CashBankAccount account = cashBank.require(c.businessId(), in.cashBankAccountId());
		LocalDate day = in.paymentDate() == null ? LocalDate.now() : in.paymentDate();

		Payment p = new Payment();
		p.setBusinessId(c.businessId());
		p.setBranchId(c.branchId());
		p.setNumber(numbering.next(Payment.IN.equals(direction) ? "RCT" : "PAY", day));
		p.setDirection(direction);
		p.setPartyType(partyType);
		p.setPartyId(in.partyId());
		p.setCashBankAccountId(account.getId());
		p.setMethod(method);
		p.setAmount(amount);
		p.setPaymentDate(day);
		p.setReference(trim(in.reference()));
		p.setNotes(trim(in.notes()));
		p.setIdempotencyKey(key);
		p.setRecordedBy(c.userId());
		p = payments.saveAndFlush(p);

		String control = CUSTOMER.equals(partyType) ? PostingRoles.RECEIVABLE : PostingRoles.PAYABLE;
		String text = (Payment.IN.equals(direction) ? "Received from " : "Paid to ") + partyName + " (" + p.getNumber() + ")";
		Leg money = new Leg(null, account.getAccountId(), Payment.IN.equals(direction) ? amount : BigDecimal.ZERO,
				Payment.IN.equals(direction) ? BigDecimal.ZERO : amount, null, null, text);
		Leg party = new Leg(control, null, Payment.IN.equals(direction) ? BigDecimal.ZERO : amount,
				Payment.IN.equals(direction) ? amount : BigDecimal.ZERO, partyType, in.partyId(), text);
		p.setJournalEntryId(posting.post(new Posting(null, day, "PAYMENT", p.getId(), "payment:" + p.getId(), text,
				List.of(money, party))).getId());
		audit.record("Payment", p.getId(), "RECORD", null,
				Map.of("number", p.getNumber(), "amount", amount, "party", partyType + ":" + in.partyId()));
		if (in.allocations() != null && !in.allocations().isEmpty()) {
			allocate(p.getId(), in.allocations());
		}
		return p;
	}

	/** Sets part of a payment against invoices or bills of the same party; never more than either has open. */
	@Transactional
	public Payment allocate(Long paymentId, List<AllocationInput> lines) {
		ErpContext c = ErpContextHolder.current();
		Payment p = payments.lock(c.businessId(), paymentId).orElseThrow(() -> ErpException.notFound("Payment"));
		if (!Payment.POSTED.equals(p.getStatus())) {
			throw ErpException.conflict("PAYMENT_REVERSED", "Payment " + p.getNumber() + " is reversed");
		}
		boolean customerReceipt = Payment.IN.equals(p.getDirection()) && CUSTOMER.equals(p.getPartyType());
		boolean supplierPayment = Payment.OUT.equals(p.getDirection()) && SUPPLIER.equals(p.getPartyType());
		if (!customerReceipt && !supplierPayment) {
			throw ErpException.invalid("A refund is not set against invoices");
		}
		for (AllocationInput a : lines == null ? List.<AllocationInput>of() : lines) {
			BigDecimal amount = PostingService.money(a.amount() == null ? BigDecimal.ZERO : a.amount());
			if (amount.signum() <= 0) {
				throw ErpException.invalid("Each allocation must be more than 0");
			}
			if (amount.compareTo(p.unallocated()) > 0) {
				throw ErpException.conflict("OVER_ALLOCATED", "Only " + p.unallocated() + " of payment " + p.getNumber()
						+ " is left to allocate");
			}
			String type = customerReceipt ? PaymentAllocation.SALES_INVOICE : PaymentAllocation.PURCHASE_INVOICE;
			OpenDocument doc = customerReceipt ? openInvoice(c.businessId(), a.documentId(), true)
					: openBill(c.businessId(), a.documentId(), true);
			if (!doc.partyId().equals(p.getPartyId())) {
				throw ErpException.invalid(doc.number() + " belongs to another " + (customerReceipt ? "customer" : "supplier"));
			}
			if (amount.compareTo(doc.open()) > 0) {
				throw ErpException.conflict("OVER_ALLOCATED", doc.number() + " has only " + doc.open() + " open");
			}
			PaymentAllocation row = new PaymentAllocation();
			row.setBusinessId(c.businessId());
			row.setPaymentId(p.getId());
			row.setDocumentType(type);
			row.setDocumentId(a.documentId());
			row.setAmount(amount);
			allocations.saveAndFlush(row);
			p.setAllocated(p.getAllocated().add(amount));
		}
		audit.record("Payment", p.getId(), "ALLOCATE", null, Map.of("allocated", p.getAllocated()));
		return p;
	}

	/** Undoes a payment with a reversing entry; its allocations stop counting. */
	@Transactional
	public Payment reverse(Long paymentId, String reason) {
		ErpContext c = ErpContextHolder.current();
		Payment p = payments.lock(c.businessId(), paymentId).orElseThrow(() -> ErpException.notFound("Payment"));
		if (!Payment.POSTED.equals(p.getStatus())) {
			throw ErpException.conflict("PAYMENT_REVERSED", "Payment " + p.getNumber() + " is already reversed");
		}
		if (reason == null || reason.isBlank()) {
			throw ErpException.invalid("Give a reason for the reversal");
		}
		p.setReversalEntryId(posting.reverse(p.getJournalEntryId(), LocalDate.now(), reason.trim()).getId());
		for (PaymentAllocation a : allocations.findByBusinessIdAndPaymentIdOrderByIdAsc(c.businessId(), p.getId())) {
			a.setReversed(true);
		}
		p.setStatus(Payment.REVERSED);
		p.setReversedAt(Instant.now());
		p.setReversalReason(reason.trim());
		audit.record("Payment", p.getId(), "REVERSE", null, Map.of("reason", reason.trim()));
		return p;
	}

	@Transactional(readOnly = true)
	public Payment get(Long id) {
		ErpContext c = ErpContextHolder.current();
		return payments.findByBusinessIdAndId(c.businessId(), id).filter(p -> c.canActIn(p.getBranchId()))
				.orElseThrow(() -> ErpException.notFound("Payment"));
	}

	@Transactional(readOnly = true)
	public List<PaymentAllocation> allocationsOf(Long paymentId) {
		return allocations.findByBusinessIdAndPaymentIdOrderByIdAsc(ErpContextHolder.current().businessId(), paymentId);
	}

	/** Sort keys of the payment list (ADR 0050); the default is the newest first. */
	public static final com.lylac.erp.common.web.ErpPaging.Sorts SORTS = com.lylac.erp.common.web.ErpPaging.Sorts.by("date", org.springframework.data.domain.Sort.Direction.DESC, "paymentDate")
			.and("number", "number").and("amount", "amount");

	/** One page of the branch's payments of the dates (default the last 30 days); 200 a page by default. */
	@Transactional(readOnly = true)
	public org.springframework.data.domain.Page<Payment> page(String partyType, Long partyId, String method, String q, LocalDate from, LocalDate to,
			com.lylac.erp.common.web.ErpPaging.Request request) {
		ErpContext c = ErpContextHolder.current();
		LocalDate t = to == null ? LocalDate.now() : to;
		LocalDate f = from == null ? t.minusDays(30) : from;
		String like = q == null || q.isBlank() ? null : "%" + q.trim().toLowerCase(java.util.Locale.ROOT) + "%";
		return payments.page(c.businessId(), c.branchId(), partyType == null || partyType.isBlank() ? null : upper(partyType),
				partyId, method == null || method.isBlank() ? null : upper(method), like, f, t, com.lylac.erp.common.web.ErpPaging.pageable(request, 200, SORTS));
	}

	@Transactional(readOnly = true)
	public List<Payment> list(String partyType, Long partyId, LocalDate from, LocalDate to) {
		ErpContext c = ErpContextHolder.current();
		LocalDate t = to == null ? LocalDate.now() : to;
		LocalDate f = from == null ? t.minusDays(30) : from;
		return payments.list(c.businessId(), c.branchId(), partyType == null ? null : upper(partyType), partyId, f, t,
				PageRequest.of(0, 200));
	}

	// ---------------------------------------------------------------- outstanding and ageing (V7.2)

	/** Invoices (customers) or bills (suppliers) with money still owed, oldest first. */
	@Transactional
	public List<OpenDocument> open(String partyType, Long partyId, LocalDate asOf) {
		ErpContext c = ErpContextHolder.current();
		LocalDate day = asOf == null ? LocalDate.now() : asOf;
		String type = upper(partyType);
		List<OpenDocument> out = new ArrayList<>();
		Map<Long, String> names = new HashMap<>();
		if (CUSTOMER.equals(type)) {
			Map<Long, BigDecimal> allocated = allocatedBy(c.businessId(), PaymentAllocation.SALES_INVOICE);
			for (SalesService.CreditInvoice i : sales.creditInvoices(c.businessId(), partyId)) {
				OpenDocument d = document(PaymentAllocation.SALES_INVOICE, i.id(), i.number(), i.customerId(),
						names.computeIfAbsent(i.customerId(), id -> customers.get(c.businessId(), id).getName()),
						i.invoiceDate(), i.dueDate(), i.creditAmount(), i.credited(), allocated.get(i.id()), day);
				if (d.open().signum() > 0) {
					out.add(d);
				}
			}
		} else if (SUPPLIER.equals(type)) {
			Map<Long, BigDecimal> allocated = allocatedBy(c.businessId(), PaymentAllocation.PURCHASE_INVOICE);
			for (PurchaseService.OpenBill b : purchases.receivedBills(c.businessId(), partyId)) {
				OpenDocument d = document(PaymentAllocation.PURCHASE_INVOICE, b.id(), b.supplierInvoiceNo(), b.supplierId(),
						names.computeIfAbsent(b.supplierId(), id -> suppliers.get(c.businessId(), id).getName()),
						b.invoiceDate(), b.dueDate(), b.total(), b.returned(), allocated.get(b.id()), day);
				if (d.open().signum() > 0) {
					out.add(d);
				}
			}
		} else {
			throw ErpException.invalid("Party type must be CUSTOMER or SUPPLIER");
		}
		return out;
	}

	/** What each customer or supplier owes or is owed, by how long past the due date. */
	@Transactional
	public List<PartyAgeing> ageing(String partyType, LocalDate asOf) {
		Map<Long, BigDecimal[]> byParty = new LinkedHashMap<>();
		Map<Long, String> names = new HashMap<>();
		for (OpenDocument d : open(partyType, null, asOf)) {
			BigDecimal[] b = byParty.computeIfAbsent(d.partyId(), k -> new BigDecimal[] { BigDecimal.ZERO, BigDecimal.ZERO,
					BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO });
			names.put(d.partyId(), d.partyName());
			int bucket = d.daysOverdue() <= 0 ? 0 : d.daysOverdue() <= 30 ? 1 : d.daysOverdue() <= 60 ? 2 : d.daysOverdue() <= 90 ? 3 : 4;
			b[bucket] = b[bucket].add(d.open());
		}
		List<PartyAgeing> out = new ArrayList<>();
		byParty.forEach((id, b) -> out.add(new PartyAgeing(id, names.get(id), b[0], b[1], b[2], b[3], b[4],
				b[0].add(b[1]).add(b[2]).add(b[3]).add(b[4]))));
		return out;
	}

	// ---------------------------------------------------------------- helpers

	private OpenDocument openInvoice(Integer businessId, Long id, boolean lock) {
		SalesService.CreditInvoice i = sales.lockForPayment(businessId, id);
		return document(PaymentAllocation.SALES_INVOICE, i.id(), i.number(), i.customerId(), null, i.invoiceDate(),
				i.dueDate(), i.creditAmount(), i.credited(),
				allocations.allocatedTo(businessId, PaymentAllocation.SALES_INVOICE, id), LocalDate.now());
	}

	private OpenDocument openBill(Integer businessId, Long id, boolean lock) {
		PurchaseService.OpenBill b = purchases.lockForPayment(businessId, id);
		return document(PaymentAllocation.PURCHASE_INVOICE, b.id(), b.supplierInvoiceNo(), b.supplierId(), null,
				b.invoiceDate(), b.dueDate(), b.total(), b.returned(),
				allocations.allocatedTo(businessId, PaymentAllocation.PURCHASE_INVOICE, id), LocalDate.now());
	}

	private static OpenDocument document(String type, Long id, String number, Long partyId, String partyName,
			LocalDate date, LocalDate due, BigDecimal total, BigDecimal reduced, BigDecimal allocated, LocalDate asOf) {
		BigDecimal r = reduced == null ? BigDecimal.ZERO : reduced;
		BigDecimal a = allocated == null ? BigDecimal.ZERO : allocated;
		BigDecimal open = total.subtract(r).subtract(a).max(BigDecimal.ZERO);
		LocalDate dueDate = due == null ? date : due;
		return new OpenDocument(type, id, number, partyId, partyName, date, dueDate, total, r, a, open,
				ChronoUnit.DAYS.between(dueDate, asOf));
	}

	private Map<Long, BigDecimal> allocatedBy(Integer businessId, String type) {
		Map<Long, BigDecimal> out = new HashMap<>();
		for (Object[] row : allocations.allocatedByDocument(businessId, type)) {
			out.put((Long) row[0], (BigDecimal) row[1]);
		}
		return out;
	}

	private String partyName(Integer businessId, String partyType, Long partyId) {
		if (partyId == null) {
			throw ErpException.invalid("Choose the customer or supplier");
		}
		if (CUSTOMER.equals(partyType)) {
			CustomerAccount a = customers.get(businessId, partyId);
			if (a.isWalkIn()) {
				throw ErpException.invalid("The walk-in customer has no account to pay into");
			}
			return a.getName();
		}
		if (SUPPLIER.equals(partyType)) {
			return suppliers.get(businessId, partyId).getName();
		}
		throw ErpException.invalid("Party type must be CUSTOMER or SUPPLIER");
	}

	private static String upper(String s) {
		return s == null ? "" : s.trim().toUpperCase();
	}

	private static String trim(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}
}
