package com.lylac.erp.sales.api;

import com.lylac.erp.common.web.ErpPaging;
import jakarta.servlet.http.HttpServletResponse;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.lylac.erp.access.domain.ErpPermissions;
import com.lylac.erp.accounting.application.LedgerService;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.security.RequiresErpPermission;
import com.lylac.erp.common.security.RequiresFeature;
import com.lylac.erp.common.web.ErpWebConfiguration;
import com.lylac.erp.entitlement.domain.ErpFeatures;
import com.lylac.erp.gst.domain.TaxSnapshot;
import com.lylac.erp.sales.application.CounterProducts;
import com.lylac.erp.sales.application.CustomerService;
import com.lylac.erp.sales.application.InvoicePdf;
import com.lylac.erp.sales.application.PosSessionService;
import com.lylac.erp.sales.application.SalesReturnService;
import com.lylac.erp.sales.application.SalesService;
import com.lylac.erp.sales.domain.CustomerAccount;
import com.lylac.erp.sales.domain.PosSession;
import com.lylac.erp.sales.domain.SalesInvoice;
import com.lylac.erp.sales.domain.SalesInvoiceLine;
import com.lylac.erp.sales.domain.SalesReturn;

/** Counter sales, invoices, customer accounts and returns (plan V6.1 to V6.6, V6.8). */
@RestController
@RequestMapping(ErpWebConfiguration.BASE + "/sales")
@RequiresFeature(ErpFeatures.SALES)
@RequiresErpPermission(ErpPermissions.SALES_VIEW)
public class SalesApi {

	private final SalesService sales;
	private final PosSessionService sessions;
	private final SalesReturnService returns;
	private final CustomerService customers;
	private final CounterProducts products;
	private final InvoicePdf pdf;

	public SalesApi(SalesService sales, PosSessionService sessions, SalesReturnService returns, CustomerService customers,
			CounterProducts products, InvoicePdf pdf) {
		this.sales = sales;
		this.sessions = sessions;
		this.returns = returns;
		this.customers = customers;
		this.products = products;
		this.pdf = pdf;
	}

	// ---------------------------------------------------------------- views

	public record SessionView(Long id, String number, String counterName, String cashierName, BigDecimal openingFloat,
			String status, Instant openedAt, Instant closedAt, BigDecimal expectedCash, BigDecimal countedCash,
			BigDecimal variance) {
	}

	public record TaxView(String hsnCode, String category, BigDecimal taxableValue, BigDecimal rate, BigDecimal cgst,
			BigDecimal sgst, BigDecimal igst, BigDecimal cess, BigDecimal total) {
		static TaxView of(TaxSnapshot t) {
			return t == null ? null : new TaxView(t.getHsnCode(), t.getCategory(), t.getTaxableValue(), t.getRate(),
					t.getCgst(), t.getSgst(), t.getIgst(), t.getCess(), t.total());
		}
	}

	/**
	 * A line of an invoice. {@code quantity}, {@code mrp} and {@code unitPrice} stay in base units; {@code soldUnit},
	 * {@code soldFactor}, {@code quantityText} ("2 STRIP"), {@code unitMrp} and {@code mrpUnit} are what the customer
	 * bought (units plan, phase 4). A line saved before units were recorded has no units.
	 */
	public record LineView(Long id, int lineNo, Long productId, String productName, Long batchId, String batchNo,
			LocalDate expiryDate, String drugSchedule, int quantity, BigDecimal mrp, BigDecimal unitPrice,
			BigDecimal discountPercent, BigDecimal discountAmount, TaxView tax, int returnedQuantity, String baseUnit,
			String soldUnit, Integer soldFactor, String quantityText, BigDecimal unitMrp, String mrpUnit) {
		static LineView of(SalesInvoiceLine l) {
			return new LineView(l.getId(), l.getLineNo(), l.getProductId(), l.getProductName(), l.getBatchId(),
					l.getBatchNo(), l.getExpiryDate(), l.getDrugSchedule(), l.getQuantity(), l.getMrp(), l.getUnitPrice(),
					l.getDiscountPercent(), l.getDiscountAmount(), TaxView.of(l.getTax()), l.getReturnedQuantity(),
					l.getBaseUnit(), l.getSoldUnit(), l.getSoldFactor(), l.quantityText(), l.unitMrp(), l.mrpUnit());
		}
	}

	public record PaymentView(String method, BigDecimal amount, String reference) {
	}

	public record InvoiceView(Long id, String number, String channel, Long customerId, String customerName, Long orderId,
			Long sessionId, LocalDate invoiceDate, String placeOfSupply, BigDecimal taxableTotal, BigDecimal taxTotal,
			BigDecimal discountTotal, BigDecimal roundOff, BigDecimal grandTotal, BigDecimal creditAmount,
			LocalDate dueDate, String prescriberName, String prescriberRegistration, String patientName,
			String prescriptionRef, Long journalEntryId, List<LineView> lines, List<PaymentView> payments,
			String ownGstin, List<ChargeView> charges) {
	}

	/** A delivery charge on an invoice with its own tax (GST fix plan S4). */
	public record ChargeView(Long id, String kind, String treatment, BigDecimal amount, TaxView tax, boolean refunded) {
		static ChargeView of(com.lylac.erp.sales.domain.SalesInvoiceCharge c) {
			return new ChargeView(c.getId(), c.getKind(), c.getTreatment(), c.getAmount(), TaxView.of(c.getTax()),
					c.isRefunded());
		}
	}

	public record CustomerView(Long id, String name, String phone, String email, String gstin, String stateCode,
			boolean walkIn, boolean online, boolean creditAllowed, BigDecimal creditLimit, int creditDays, boolean active,
			BigDecimal owed) {
		static CustomerView of(CustomerAccount a, BigDecimal owed) {
			return new CustomerView(a.getId(), a.getName(), a.getPhone(), a.getEmail(), a.getGstin(), a.getStateCode(),
					a.isWalkIn(), a.getPlatformCustomerId() != null, a.isCreditAllowed(), a.getCreditLimit(),
					a.getCreditDays(), a.isActive(), owed == null ? BigDecimal.ZERO : owed);
		}
	}

	public record CustomerInput(String name, String phone, String email, String gstin, String stateCode,
			Boolean creditAllowed, BigDecimal creditLimit, Integer creditDays, Boolean active) {
		CustomerAccount toAccount() {
			CustomerAccount a = new CustomerAccount();
			a.setName(name);
			a.setPhone(phone);
			a.setEmail(email);
			a.setGstin(gstin);
			a.setStateCode(stateCode);
			a.setCreditAllowed(Boolean.TRUE.equals(creditAllowed));
			a.setCreditLimit(creditLimit == null ? BigDecimal.ZERO : creditLimit);
			a.setCreditDays(creditDays == null ? 30 : creditDays);
			a.setActive(active == null || active);
			return a;
		}
	}

	/** {@code quantity} is in base units; {@code quantityText} names it in the unit of the invoice line (phase 4). */
	public record ReturnLineView(Long id, Long invoiceLineId, Long productId, Long batchId, int quantity, TaxView tax,
			String disposition, String productName, String batchNo, String baseUnit, String quantityText) {
	}

	public record ReturnView(Long id, String number, Long invoiceId, Long customerId, LocalDate returnDate, String reason,
			String refundMethod, boolean fromCancelledOrder, BigDecimal total, String status, Instant inspectedAt,
			Long journalEntryId, List<ReturnLineView> lines, String ownGstin, List<ReturnChargeView> charges) {
		static ReturnView of(SalesReturn r, Map<Long, SalesInvoiceLine> invoiceLines) {
			return new ReturnView(r.getId(), r.getNumber(), r.getInvoiceId(), r.getCustomerAccountId(), r.getReturnDate(),
					r.getReason(), r.getRefundMethod(), r.isStockQuarantinedByOrder(), r.getTotal(), r.getStatus(),
					r.getInspectedAt(), r.getJournalEntryId(),
					r.getLines().stream().map(l -> {
						SalesInvoiceLine il = invoiceLines.get(l.getInvoiceLineId());
						return new ReturnLineView(l.getId(), l.getInvoiceLineId(), l.getProductId(), l.getBatchId(),
								l.getQuantity(), TaxView.of(l.getTax()), l.getDisposition(),
								il == null ? null : il.getProductName(), il == null ? null : il.getBatchNo(),
								il == null ? null : il.getBaseUnit(),
								il == null ? String.valueOf(l.getQuantity()) : il.quantityText(l.getQuantity()));
					}).toList(),
					r.getOwnGstin(), r.getCharges().stream().map(ch -> new ReturnChargeView(ch.getInvoiceChargeId(),
							ch.getAmount(), TaxView.of(ch.getTax()))).toList());
		}
	}

	public record ReturnChargeView(Long invoiceChargeId, BigDecimal amount, TaxView tax) {
	}

	public record SessionInput(String counterName, BigDecimal openingFloat) {
	}

	public record CountInput(BigDecimal countedCash) {
	}

	public record QuoteInput(Long customerId, List<SalesService.LineInput> lines) {
	}

	public record RegisterRow(LocalDate invoiceDate, String invoiceNumber, String patientName, String prescriberName,
			String prescriberRegistration, String productName, String drugSchedule, String batchNo, int quantity,
			String baseUnit, String soldUnit, Integer soldFactor, String quantityText) {
	}

	// ---------------------------------------------------------------- counter

	@GetMapping("/pos/session")
	@RequiresErpPermission(ErpPermissions.POS_SELL)
	public Map<String, Object> currentSession() {
		PosSession s = sessions.current();
		return s == null ? Map.of("open", false) : Map.of("open", true, "session", view(s));
	}

	@GetMapping("/pos/sessions")
	public List<SessionView> sessionList(@RequestParam(required = false) Integer page,
			@RequestParam(required = false) Integer count, @RequestParam(required = false) Integer size,
			@RequestParam(required = false) String direction, HttpServletResponse response) {
		return ErpPaging.respond(sessions.page(ErpPaging.Request.of(page, count, size, null, direction)), response)
				.stream().map(this::view).toList();
	}

	@PostMapping("/pos/sessions")
	@RequiresErpPermission(ErpPermissions.POS_SELL)
	public SessionView open(@RequestBody SessionInput in) {
		return view(sessions.open(in.counterName(), in.openingFloat()));
	}

	@PostMapping("/pos/sessions/{id}/close")
	@RequiresErpPermission(ErpPermissions.POS_SELL)
	public SessionView close(@PathVariable Long id, @RequestBody(required = false) CountInput in) {
		return view(sessions.close(id, in == null ? null : in.countedCash()));
	}

	@PostMapping("/pos/sessions/{id}/count")
	@RequiresErpPermission(ErpPermissions.CASH_CLOSE)
	public SessionView count(@PathVariable Long id, @RequestBody CountInput in) {
		return view(sessions.count(id, in.countedCash()));
	}

	@GetMapping("/pos/products")
	@RequiresErpPermission(ErpPermissions.POS_SELL)
	public List<CounterProducts.CounterProduct> products(@RequestParam(required = false) String q) {
		return products.search(q);
	}

	@PostMapping("/pos/quote")
	@RequiresErpPermission(ErpPermissions.POS_SELL)
	public SalesService.Quote quote(@RequestBody QuoteInput in) {
		return sales.quote(in.customerId(), in.lines());
	}

	@PostMapping("/pos/sales")
	@RequiresErpPermission(ErpPermissions.POS_SELL)
	@Transactional
	public InvoiceView sell(@RequestBody SalesService.CounterSaleInput in) {
		SalesInvoice i = sales.sell(in);
		return view(i);
	}

	// ---------------------------------------------------------------- invoices

	@GetMapping("/invoices")
	@Transactional(readOnly = true)
	public List<InvoiceView> invoices(@RequestParam(required = false) String channel,
			@RequestParam(required = false) Long customerId, @RequestParam(required = false) LocalDate from,
			@RequestParam(required = false) LocalDate to, @RequestParam(required = false) String q,
			@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer count,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) String sort,
			@RequestParam(required = false) String direction, HttpServletResponse response) {
		return ErpPaging.respond(sales.page(channel, customerId, q, from, to,
				ErpPaging.Request.of(page, count, size, sort, direction)), response).stream().map(this::view).toList();
	}

	@GetMapping("/invoices/{id}")
	@Transactional(readOnly = true)
	public InvoiceView invoice(@PathVariable Long id) {
		return view(sales.get(id));
	}

	@GetMapping("/invoices/{id}/pdf")
	public ResponseEntity<byte[]> invoicePdf(@PathVariable Long id, @RequestParam(defaultValue = "a4") String format) {
		boolean thermal = "thermal".equalsIgnoreCase(format);
		byte[] body = pdf.render(id, thermal);
		return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
				.header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=invoice-" + id + (thermal ? "-80mm" : "") + ".pdf")
				.body(body);
	}

	@GetMapping("/schedule-register")
	@Transactional(readOnly = true)
	public List<RegisterRow> scheduleRegister(@RequestParam(required = false) LocalDate from,
			@RequestParam(required = false) LocalDate to) {
		return sales.scheduleRegister(from, to).stream().map(l -> new RegisterRow(l.getInvoice().getInvoiceDate(),
				l.getInvoice().getNumber(), l.getInvoice().getPatientName(), l.getInvoice().getPrescriberName(),
				l.getInvoice().getPrescriberRegistration(), l.getProductName(), l.getDrugSchedule(), l.getBatchNo(),
				l.getQuantity(), l.getBaseUnit(), l.getSoldUnit(), l.getSoldFactor(), l.quantityText())).toList();
	}

	// ---------------------------------------------------------------- customers

	@GetMapping("/customers")
	@Transactional
	public List<CustomerView> customers(@RequestParam(required = false) String q,
			@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer count,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) String sort,
			@RequestParam(required = false) String direction, HttpServletResponse response) {
		Integer business = ErpContextHolder.current().businessId();
		Map<Long, BigDecimal> owed = customers.balances(business);
		return ErpPaging.respond(customers.page(business, q, ErpPaging.Request.of(page, count, size, sort, direction)),
				response).stream().map(a -> CustomerView.of(a, owed.get(a.getId()))).toList();
	}

	@PostMapping("/customers")
	@RequiresErpPermission(ErpPermissions.CUSTOMERS_MANAGE)
	@Transactional
	public CustomerView addCustomer(@RequestBody CustomerInput in) {
		CustomerAccount a = customers.create(in.toAccount());
		return CustomerView.of(a, BigDecimal.ZERO);
	}

	@PutMapping("/customers/{id}")
	@RequiresErpPermission(ErpPermissions.CUSTOMERS_MANAGE)
	@Transactional
	public CustomerView updateCustomer(@PathVariable Long id, @RequestBody CustomerInput in) {
		CustomerAccount a = customers.update(id, in.toAccount());
		return CustomerView.of(a, customers.owed(a.getBusinessId(), a.getId()));
	}

	@GetMapping("/customers/{id}/statement")
	public LedgerService.Ledger statement(@PathVariable Long id) {
		return customers.statement(ErpContextHolder.current().businessId(), id);
	}

	// ---------------------------------------------------------------- returns

	@GetMapping("/returns")
	public List<ReturnView> returnList(@RequestParam(required = false) String status,
			@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer count,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) String sort,
			@RequestParam(required = false) String direction, HttpServletResponse response) {
		List<SalesReturn> found = ErpPaging.respond(returns.page(status,
				ErpPaging.Request.of(page, count, size, sort, direction)), response);
		Map<Long, SalesInvoiceLine> lines = returns.invoiceLinesOf(found);
		return found.stream().map(r -> ReturnView.of(r, lines)).toList();
	}

	@GetMapping("/returns/{id}")
	public ReturnView returnOne(@PathVariable Long id) {
		return returnView(returns.get(id));
	}

	@PostMapping("/returns")
	@RequiresErpPermission(ErpPermissions.SALES_RETURN)
	@Transactional
	public ReturnView createReturn(@RequestBody SalesReturnService.ReturnInput in) {
		return returnView(returns.create(in));
	}

	@PostMapping("/returns/{id}/inspect")
	@RequiresErpPermission(ErpPermissions.SALES_RETURN)
	@Transactional
	public ReturnView inspect(@PathVariable Long id, @RequestBody List<SalesReturnService.Inspection> decisions) {
		return returnView(returns.inspect(id, decisions));
	}

	// ---------------------------------------------------------------- mapping

	private ReturnView returnView(SalesReturn r) {
		return ReturnView.of(r, returns.invoiceLinesOf(List.of(r)));
	}

	private SessionView view(PosSession s) {
		BigDecimal expected = s.isOpen() ? sessions.expectedCash(s) : s.getExpectedCash();
		BigDecimal variance = s.getCountedCash() == null || expected == null ? null : s.getCountedCash().subtract(expected);
		return new SessionView(s.getId(), s.getNumber(), s.getCounterName(), s.getCashierName(), s.getOpeningFloat(),
				s.getStatus(), s.getCreatedAt(), s.getClosedAt(), expected, s.getCountedCash(), variance);
	}

	private InvoiceView view(SalesInvoice i) {
		String customer = customers.get(i.getBusinessId(), i.getCustomerAccountId()).getName();
		return new InvoiceView(i.getId(), i.getNumber(), i.getChannel(), i.getCustomerAccountId(), customer, i.getOrderId(),
				i.getPosSessionId(), i.getInvoiceDate(), i.getPlaceOfSupply(), i.getTaxableTotal(), i.getTaxTotal(),
				i.getDiscountTotal(), i.getRoundOff(), i.getGrandTotal(), i.getCreditAmount(), i.getDueDate(),
				i.getPrescriberName(), i.getPrescriberRegistration(), i.getPatientName(), i.getPrescriptionRef(),
				i.getJournalEntryId(), i.getLines().stream().map(LineView::of).toList(),
				i.getPayments().stream().map(p -> new PaymentView(p.getMethod(), p.getAmount(), p.getReference())).toList(),
				i.getOwnGstin(), i.getCharges().stream().map(ChargeView::of).toList());
	}
}
