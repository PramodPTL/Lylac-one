package com.lylac.erp.sales.application;

import com.lylac.erp.common.web.ErpPaging;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.access.domain.ErpPermissions;
import com.lylac.erp.accounting.application.PostingService;
import com.lylac.erp.accounting.application.PostingService.Leg;
import com.lylac.erp.accounting.application.PostingService.Posting;
import com.lylac.erp.accounting.domain.JournalEntry;
import com.lylac.erp.accounting.domain.PostingRoles;
import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.catalog.application.CatalogService;
import com.lylac.erp.catalog.application.ProductInfo;
import com.lylac.erp.catalog.application.SaleQuantity;
import com.lylac.erp.catalog.domain.ProductUnit;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.gst.application.GstCalculator;
import com.lylac.erp.gst.application.GstPostingLegs;
import com.lylac.erp.gst.application.GstService;
import com.lylac.erp.gst.domain.TaxSnapshot;
import com.lylac.erp.inventory.application.FefoAllocator;
import com.lylac.erp.inventory.application.InventoryService;
import com.lylac.erp.inventory.application.OrderFulfilmentListener;
import com.lylac.erp.inventory.domain.InventoryBatch;
import com.lylac.erp.inventory.domain.MovementType;
import com.lylac.erp.numbering.application.NumberingService;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.BusinessSettings;
import com.lylac.erp.organisation.domain.GstScheme;
import com.lylac.erp.gst.domain.GstStates;
import com.lylac.erp.sales.domain.CustomerAccount;
import com.lylac.erp.sales.domain.PosSession;
import com.lylac.erp.sales.domain.SalesInvoice;
import com.lylac.erp.sales.domain.SalesInvoiceCharge;
import com.lylac.erp.sales.domain.SalesInvoiceLine;
import com.lylac.erp.sales.domain.SalesPayment;
import com.lylac.erp.sales.infrastructure.SalesInvoiceRepository;

/**
 * Sales invoices (plan V6.2, V6.3, V6.4): counter sales from FEFO batches with payments taken at the
 * counter, and the GST invoice of an online order raised when its stock leaves the shelf (D23). The
 * invoice posts revenue, output GST, round-off and what was paid; the cost of goods sold is posted by
 * the stock ledger from the sale movements themselves (D25).
 */
@Service
public class SalesService {

	public static final String SOURCE = "SALES_INVOICE";

	/** {@code quantity} counts {@code unit}, a pack of the product; with no unit, its smallest unit (ADR 0049). */
	public record LineInput(Long productId, int quantity, Long batchId, BigDecimal discountPercent, String unit) {
	}

	public record PaymentInput(String method, BigDecimal amount, String reference) {
	}

	public record PrescriptionInput(String prescriberName, String prescriberRegistration, String patientName,
			String prescriptionRef) {
	}

	/**
	 * {@code idempotencyKey} is required and one per bill: a repeated request with the same key makes no second sale.
	 */
	public record CounterSaleInput(Long sessionId, Long customerId, List<LineInput> lines, List<PaymentInput> payments,
			PrescriptionInput prescription, String idempotencyKey) {
	}

	/**
	 * What a counter sale would come to, before it is made: the cashier tells the customer this total.
	 * {@code customerName} is null for a walk-in.
	 */
	public record Quote(List<QuoteLine> lines, BigDecimal taxableTotal, BigDecimal taxTotal, BigDecimal discountTotal,
			BigDecimal roundOff, BigDecimal grandTotal, boolean prescriptionNeeded, String customerName) {
	}

	/**
	 * One line of the preview. {@code quantity} and {@code unitPrice} are in the unit asked for; {@code baseQuantity},
	 * {@code available} and the batches are in the smallest unit. A line with an {@code issue} cannot be sold as it
	 * is: it has no price and is not in the totals.
	 */
	public record QuoteLine(Long productId, String productName, int quantity, BigDecimal unitPrice,
			BigDecimal discountPercent, BigDecimal amount, BigDecimal tax, String drugSchedule, boolean prescriptionRequired,
			String unit, int baseQuantity, long available, List<QuoteBatch> batches, String issue) {
	}

	/** A batch the line would be sold from. */
	public record QuoteBatch(Long batchId, String batchNo, LocalDate expiryDate, int quantity, BigDecimal mrp) {
	}

	/** A sales invoice as the payments module sees it: what was sold on credit and what credit notes took off. */
	public record CreditInvoice(Long id, String number, Integer branchId, Long customerId, LocalDate invoiceDate,
			LocalDate dueDate, BigDecimal creditAmount, BigDecimal credited) {
	}

	private final SalesInvoiceRepository invoices;
	private final com.lylac.erp.sales.infrastructure.SalesReturnRepository returnsRepo;
	private final PosSessionService sessions;
	private final CustomerService customers;
	private final InventoryService inventory;
	private final CatalogService catalog;
	private final GstService gst;
	private final PostingService posting;
	private final NumberingService numbering;
	private final OrganisationService organisation;
	private final AuditService audit;
	private final SalesDocuments documents;

	public SalesService(SalesInvoiceRepository invoices, PosSessionService sessions, CustomerService customers,
			InventoryService inventory, CatalogService catalog, GstService gst, PostingService posting,
			NumberingService numbering, OrganisationService organisation, AuditService audit,
			com.lylac.erp.sales.infrastructure.SalesReturnRepository returnsRepo, SalesDocuments documents) {
		this.returnsRepo = returnsRepo;
		this.documents = documents;
		this.invoices = invoices;
		this.sessions = sessions;
		this.customers = customers;
		this.inventory = inventory;
		this.catalog = catalog;
		this.gst = gst;
		this.posting = posting;
		this.numbering = numbering;
		this.organisation = organisation;
		this.audit = audit;
	}

	// ---------------------------------------------------------------- counter sales

	/**
	 * Makes a counter sale: stock leaves FEFO batches, the invoice is numbered and posted, all in one transaction.
	 * Replaying the same idempotency key returns the invoice already made and moves nothing.
	 */
	@Transactional
	public SalesInvoice sell(CounterSaleInput in) {
		ErpContext c = ErpContextHolder.current();
		if (in == null || in.lines() == null || in.lines().isEmpty()) {
			throw ErpException.invalid("A sale needs at least one line");
		}
		String key = trim(in.idempotencyKey());
		if (key == null) {
			throw ErpException.invalid("A sale needs its bill key (idempotencyKey), so a repeated request cannot bill twice");
		}
		if (key.length() > 80) {
			throw ErpException.invalid("The idempotency key is at most 80 characters");
		}
		String hash = requestHash(in);
		// before the session check: a retry is answered even when the counter has closed since
		SalesInvoice done = alreadySold(c, key, hash);
		if (done != null) {
			return done;
		}
		PosSession session = sessions.requireOwnOpen(in.sessionId());
		// again under the session's row lock: a twin request may have finished while this one waited
		done = alreadySold(c, key, hash);
		if (done != null) {
			return done;
		}
		BusinessSettings s = organisation.requireSettings(c.businessId());
		CustomerAccount customer = in.customerId() == null ? customers.walkIn(c.businessId())
				: customers.get(c.businessId(), in.customerId());
		if (!customer.isActive()) {
			throw ErpException.invalid("Customer " + customer.getName() + " is inactive");
		}
		checkCompositionState(s, c.businessId(), c.branchId(), customer.getStateCode());
		LocalDate today = LocalDate.now();
		PrescriptionInput rx = in.prescription();
		boolean needsRx = false;
		Map<Long, List<ProductUnit>> packs = packsOf(c.businessId(), in.lines());
		List<ProductInfo> sold = new ArrayList<>();
		List<Integer> quantities = new ArrayList<>();
		List<SaleQuantity> askedIn = new ArrayList<>();
		for (LineInput l : in.lines()) {
			checkDiscount(c, s, l.discountPercent());
			ProductInfo p = catalog.product(c.businessId(), l.productId());
			SaleQuantity q = SaleQuantity.of(p, packs.getOrDefault(p.productId(), List.of()), l.unit(), l.quantity());
			if (q.issue() != null) {
				throw q.refusal();
			}
			sold.add(p);
			quantities.add(q.baseQuantity());
			askedIn.add(q);
			needsRx |= p.prescriptionRequired() || p.scheduledDrug();
		}
		if (needsRx && s.isPrescriptionEnforced() && !prescriptionGiven(rx)) {
			throw ErpException.conflict("PRESCRIPTION_REQUIRED",
					"This sale has prescription or scheduled medicines: enter the prescriber and the patient");
		}

		SalesInvoice inv = new SalesInvoice();
		inv.setBusinessId(c.businessId());
		inv.setBranchId(c.branchId());
		inv.setChannel(SalesInvoice.POS);
		inv.setNumber(numbering.next("SI", today));
		inv.setInvoiceDate(today);
		issueUnderRegistration(inv);
		inv.setCustomerAccountId(customer.getId());
		inv.setPosSessionId(session.getId());
		inv.setPlaceOfSupply(customer.getStateCode() != null ? customer.getStateCode()
				: gst.branchState(c.businessId(), c.branchId(), s));
		inv.setIssuedBy(c.userId());
		inv.setIdempotencyKey(key);
		inv.setRequestHash(hash);
		if (rx != null) {
			inv.setPrescriberName(trim(rx.prescriberName()));
			inv.setPrescriberRegistration(trim(rx.prescriberRegistration()));
			inv.setPatientName(trim(rx.patientName()));
			inv.setPrescriptionRef(trim(rx.prescriptionRef()));
		}
		inv = invoices.saveAndFlush(inv);

		int lineNo = 0;
		for (int n = 0; n < sold.size(); n++) {
			LineInput l = in.lines().get(n);
			ProductInfo p = sold.get(n);
			List<FefoAllocator.Pick> picks = inventory.issueFefo(l.productId(), quantities.get(n), l.batchId(),
					MovementType.SALE, SOURCE, inv.getId(), "sale:" + inv.getId() + ":" + lineNo);
			for (FefoAllocator.Pick pick : picks) {
				SalesInvoiceLine line = line(c.businessId(), c.branchId(), ++lineNo, p, pick.batch(), pick.quantity(),
						unitPrice(pick.batch(), p), l.discountPercent(), customer.getStateCode(), today);
				soldAs(line, p, askedIn.get(n).unit(), askedIn.get(n).factor());
				inv.addLine(line);
			}
		}
		totals(inv);

		BigDecimal paid = BigDecimal.ZERO;
		BigDecimal credit = BigDecimal.ZERO;
		if (in.payments() == null || in.payments().isEmpty()) {
			throw ErpException.invalid("Take payment for " + inv.getGrandTotal());
		}
		for (PaymentInput pi : in.payments()) {
			String method = pi.method() == null ? "" : pi.method().trim().toUpperCase();
			if (!List.of(SalesPayment.CASH, SalesPayment.UPI, SalesPayment.CARD, SalesPayment.CREDIT).contains(method)) {
				throw ErpException.invalid("Payment method must be CASH, UPI, CARD or CREDIT");
			}
			BigDecimal amount = PostingService.money(pi.amount() == null ? BigDecimal.ZERO : pi.amount());
			if (amount.signum() <= 0) {
				throw ErpException.invalid("Each payment must be more than 0");
			}
			SalesPayment pay = new SalesPayment();
			pay.setBusinessId(c.businessId());
			pay.setMethod(method);
			pay.setAmount(amount);
			pay.setReference(trim(pi.reference()));
			inv.addPayment(pay);
			paid = paid.add(amount);
			if (SalesPayment.CREDIT.equals(method)) {
				credit = credit.add(amount);
			}
		}
		if (paid.compareTo(inv.getGrandTotal()) != 0) {
			throw ErpException.conflict("PAYMENT_MISMATCH",
					"Payments come to " + paid + " but the bill is " + inv.getGrandTotal());
		}
		if (credit.signum() > 0) {
			checkCredit(c.businessId(), s, customer, credit);
			inv.setCreditAmount(credit);
			inv.setDueDate(today.plusDays(customer.getCreditDays()));
		}

		inv.setJournalEntryId(post(inv, customer).getId());
		documents.issueInvoice(inv);
		audit.record("SalesInvoice", inv.getId(), "SELL", null,
				Map.of("number", inv.getNumber(), "total", inv.getGrandTotal(), "session", session.getNumber()));
		return inv;
	}

	/** The invoice this key already made, or null; a key used by someone else or for another bill is refused. */
	private SalesInvoice alreadySold(ErpContext c, String key, String hash) {
		SalesInvoice done = key == null ? null
				: invoices.findByBusinessIdAndIdempotencyKey(c.businessId(), key).orElse(null);
		if (done == null) {
			return null;
		}
		if (!done.getBranchId().equals(c.branchId()) || !Objects.equals(done.getIssuedBy(), c.userId())) {
			throw ErpException.conflict("SALE_KEY_REUSED", "This sale key is already used");
		}
		if (!hash.equals(done.getRequestHash())) {
			throw ErpException.conflict("SALE_KEY_REUSED", "This bill was already saved as invoice " + done.getNumber()
					+ " for " + done.getGrandTotal() + ". Check that invoice before you sell again");
		}
		return done;
	}

	private static String requestHash(CounterSaleInput in) {
		String sale = new CounterSaleInput(in.sessionId(), in.customerId(), in.lines(), in.payments(), in.prescription(),
				null).toString();
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(sale.getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	/**
	 * Prices a basket without selling it (no stock moves): what the counter screen shows before payment. The lines
	 * and totals are made as the sale makes them. A line that cannot be sold says why, and the others keep their prices.
	 */
	@Transactional(readOnly = true)
	public Quote quote(Long customerId, List<LineInput> lines) {
		ErpContext c = ErpContextHolder.current();
		BusinessSettings s = organisation.requireSettings(c.businessId());
		CustomerAccount customer = customerId == null ? null : customers.get(c.businessId(), customerId);
		String state = customer == null ? null : customer.getStateCode();
		LocalDate today = LocalDate.now();
		List<LineInput> asked = lines == null ? List.of() : lines;
		Map<Long, List<ProductUnit>> packs = packsOf(c.businessId(), asked);
		// never saved: it only adds up as the invoice will
		SalesInvoice bill = new SalesInvoice();
		List<QuoteLine> out = new ArrayList<>();
		boolean rx = false;
		for (LineInput l : asked) {
			checkDiscount(c, s, l.discountPercent());
			ProductInfo p = catalog.product(c.businessId(), l.productId());
			rx |= p.prescriptionRequired() || p.scheduledDrug();
			SaleQuantity q = SaleQuantity.of(p, packs.getOrDefault(p.productId(), List.of()), l.unit(), l.quantity());
			InventoryService.SalePreview stock = inventory.previewFefo(l.productId(), q.baseQuantity(), l.batchId());
			String issue = q.issue() != null ? q.issue() : stock.picks().isEmpty() ? "INSUFFICIENT_STOCK"
					: stock.picks().stream().anyMatch(k -> priceOf(k.batch(), p) == null) ? "NO_PRICE" : null;
			BigDecimal amount = null, tax = null, unitPrice = null;
			List<QuoteBatch> batches = List.of();
			if (issue == null) {
				BigDecimal gross = BigDecimal.ZERO;
				amount = BigDecimal.ZERO;
				tax = BigDecimal.ZERO;
				for (FefoAllocator.Pick pick : stock.picks()) {
					SalesInvoiceLine line = line(c.businessId(), c.branchId(), out.size() + 1, p, pick.batch(), pick.quantity(),
							unitPrice(pick.batch(), p), l.discountPercent(), state, today);
					bill.addLine(line);
					gross = gross.add(line.getUnitPrice().multiply(BigDecimal.valueOf(pick.quantity())));
					amount = amount.add(line.getTax().total());
					tax = tax.add(line.getTax().tax());
				}
				unitPrice = gross.divide(BigDecimal.valueOf(l.quantity()), 2, RoundingMode.HALF_UP);
				batches = stock.picks().stream().map(k -> new QuoteBatch(k.batch().getId(), k.batch().getBatchNo(),
						k.batch().getExpiryDate(), k.quantity(), k.batch().getMrp())).toList();
			}
			out.add(new QuoteLine(p.productId(), p.name(), l.quantity(), unitPrice, nz(l.discountPercent()), amount, tax,
					p.drugSchedule(), p.prescriptionRequired(), trim(l.unit()) == null ? p.baseUnit() : trim(l.unit()),
					q.baseQuantity(), stock.available(), batches, issue));
		}
		totals(bill);
		return new Quote(out, bill.getTaxableTotal(), bill.getTaxTotal(), bill.getDiscountTotal(), bill.getRoundOff(),
				bill.getGrandTotal(), rx && s.isPrescriptionEnforced(), customer == null ? null : customer.getName());
	}

	// ---------------------------------------------------------------- online orders

	/** The online order left the shelf: raise its GST invoice once (D23), owed by the customer until paid. */
	@Transactional
	public void invoiceOrder(OrderFulfilmentListener.Fulfilment f) {
		ErpContextHolder.callAs(ErpContext.system(f.businessId(), f.branchId()), () -> {
			if (invoices.findByBusinessIdAndOrderId(f.businessId(), f.orderId()).isPresent()) {
				return null;
			}
			BusinessSettings s = organisation.requireSettings(f.businessId());
			CustomerAccount customer = customers.forOnlineOrder(f.businessId(), f.platformCustomerId(), f.customerName(),
					f.customerEmail(), f.customerPhone());
			LocalDate today = LocalDate.now();
			SalesInvoice inv = new SalesInvoice();
			inv.setBusinessId(f.businessId());
			inv.setBranchId(f.branchId());
			inv.setChannel(SalesInvoice.ONLINE);
			inv.setOrderId(f.orderId());
			inv.setNumber(numbering.next(f.businessId(), f.branchId(), "SI", today));
			inv.setInvoiceDate(today);
			issueUnderRegistration(inv);
			inv.setCustomerAccountId(customer.getId());
			inv.setDeliveryMethod(f.deliveryMethod());
			String place = placeOfSupply(f, customer, gst.branchState(f.businessId(), f.branchId(), s));
			inv.setPlaceOfSupply(place);
			int lineNo = 0;
			Map<Long, List<ProductUnit>> packs = catalog.packs(f.businessId(),
					f.lines().stream().map(OrderFulfilmentListener.Line::productId).distinct().toList());
			for (OrderFulfilmentListener.Line l : f.lines()) {
				ProductInfo p = catalog.product(f.businessId(), l.productId());
				InventoryBatch batch = inventory.requireBatch(f.businessId(), l.batchId());
				// the offer's discount, in rupees, as the order recorded it (storefront plan §9.2, P7)
				SalesInvoiceLine line = line(f.businessId(), f.branchId(), ++lineNo, p, batch, l.quantity(),
						l.unitPrice() == null || l.unitPrice().signum() == 0 ? unitPrice(batch, p) : l.unitPrice(),
						BigDecimal.ZERO, l.discount(), place, today);
				// the base units reserved for one unit ordered name the pack; a size no pack has now is billed loose
				int factor = l.unitsPerItem();
				String unit = factor <= 1 ? p.baseUnit()
						: packs.getOrDefault(p.productId(), List.of()).stream().filter(u -> u.getFactor() == factor)
								.map(ProductUnit::getUnitCode).findFirst().orElse(null);
				soldAs(line, p, unit == null ? p.baseUnit() : unit, unit == null ? 1 : factor);
				inv.addLine(line);
			}
			addDeliveryCharge(inv, f, s, place, gst.branchState(f.businessId(), f.branchId(), s));
			// not rounded to the rupee: the invoice is what the customer paid, to the paisa (GST fix plan S5)
			totals(inv, false);
			checkOrderTotal(inv, f, s);
			inv.setCreditAmount(inv.getGrandTotal());
			inv.setDueDate(today);
			inv = invoices.saveAndFlush(inv);
			inv.setJournalEntryId(post(inv, customer).getId());
			documents.issueInvoice(inv);
			audit.record("SalesInvoice", inv.getId(), "ONLINE_INVOICE", null,
					Map.of("number", inv.getNumber(), "order", f.orderId(), "total", inv.getGrandTotal()));
			return null;
		});
	}

	/** The GST rate of a delivery billed as a separate service (GST fix plan, delivery charge). */
	static final BigDecimal SEPARATE_SERVICE_RATE = BigDecimal.valueOf(18);

	/**
	 * Puts the order's delivery charge on its invoice with its own tax (GST fix plan S4), as the business's setting
	 * says: at the rate of the goods, shared across the cart's rates by value, or as a separate service at 18%. The
	 * charge includes GST, so the customer's price does not change. While the setting is unset the charge stays off
	 * the invoice, as before.
	 */
	static void addDeliveryCharge(SalesInvoice inv, OrderFulfilmentListener.Fulfilment f, BusinessSettings s,
			String place, String branchState) {
		BigDecimal charge = f.deliveryCharge();
		String treatment = s.getDeliveryGstTreatment();
		if (charge == null || charge.signum() <= 0 || treatment == null) {
			return;
		}
		boolean composition = s.getGstScheme() == GstScheme.COMPOSITION;
		boolean unregistered = s.getGstScheme() == GstScheme.UNREGISTERED;
		if (unregistered || composition) {
			// no GST is charged on it, as on the goods
			inv.addCharge(charge(inv, treatment, charge, GstCalculator.calculate(new GstCalculator.Input(null, charge,
					BigDecimal.ZERO, BigDecimal.ZERO, unregistered ? "NON_GST" : "TAXABLE", branchState, place,
					composition, GstCalculator.Mode.INCLUSIVE))));
			return;
		}
		if (BusinessSettings.DELIVERY_SEPARATE_SERVICE.equals(treatment)) {
			inv.addCharge(charge(inv, treatment, charge, GstCalculator.calculate(new GstCalculator.Input(null, charge,
					SEPARATE_SERVICE_RATE, BigDecimal.ZERO, "TAXABLE", branchState, place, false,
					GstCalculator.Mode.INCLUSIVE))));
			return;
		}
		// same rate as the goods: one share per rate (and category), by the value of the goods at that rate
		Map<String, BigDecimal> byRate = new java.util.LinkedHashMap<>();
		Map<String, TaxSnapshot> sample = new java.util.LinkedHashMap<>();
		for (SalesInvoiceLine l : inv.getLines()) {
			String key = l.getTax().getCategory() + "|" + l.getTax().getRate().stripTrailingZeros().toPlainString();
			byRate.merge(key, l.getTax().total(), BigDecimal::add);
			sample.putIfAbsent(key, l.getTax());
		}
		List<String> keys = new ArrayList<>(byRate.keySet());
		List<BigDecimal> values = keys.stream().map(byRate::get).toList();
		List<BigDecimal> shares = values.stream().allMatch(v -> v.signum() == 0)
				? keys.stream().map(k -> k.equals(keys.get(0)) ? charge : BigDecimal.ZERO).toList()
				: com.salesmanager.core.business.services.storefront.offer.OfferMath.share(values, charge);
		for (int i = 0; i < keys.size(); i++) {
			if (shares.get(i).signum() == 0) {
				continue;
			}
			TaxSnapshot like = sample.get(keys.get(i));
			inv.addCharge(charge(inv, treatment, shares.get(i), GstCalculator.calculate(new GstCalculator.Input(null,
					shares.get(i), like.getRate(), BigDecimal.ZERO, like.getCategory(), branchState, place, false,
					GstCalculator.Mode.INCLUSIVE))));
		}
	}

	private static SalesInvoiceCharge charge(SalesInvoice inv, String treatment, BigDecimal amount, TaxSnapshot tax) {
		SalesInvoiceCharge c = new SalesInvoiceCharge();
		c.setBusinessId(inv.getBusinessId());
		c.setKind(SalesInvoiceCharge.DELIVERY);
		c.setTreatment(treatment);
		c.setAmount(amount.setScale(2, RoundingMode.HALF_UP));
		c.setTax(tax);
		return c;
	}

	/**
	 * Once the delivery setting is chosen, the online invoice must come to exactly what the order asked the customer
	 * to pay (GST fix plan S4). A difference stops the invoice, so the books never disagree with the order.
	 */
	static void checkOrderTotal(SalesInvoice inv, OrderFulfilmentListener.Fulfilment f, BusinessSettings s) {
		if (s.getDeliveryGstTreatment() == null || f.orderTotal() == null) {
			return;
		}
		BigDecimal ordered = f.orderTotal().setScale(2, RoundingMode.HALF_UP);
		if (inv.getGrandTotal().compareTo(ordered) != 0) {
			throw ErpException.conflict("INVOICE_TOTAL_MISMATCH", "The invoice for order " + f.orderId() + " comes to Rs. "
					+ inv.getGrandTotal() + " but the order asked for Rs. " + ordered
					+ ". Nothing was invoiced; check the order's prices, offer and delivery charge.");
		}
	}

	/** Stores the registration and GSTIN the invoice is issued under (GST fix plan phase 3, R2). */
	private void issueUnderRegistration(SalesInvoice inv) {
		organisation.documentRegistration(inv.getBusinessId(), inv.getBranchId(), inv.getInvoiceDate()).ifPresent(r -> {
			inv.setRegistrationId(r.getId());
			inv.setOwnGstin(r.getGstin());
		});
	}

	/**
	 * Where an online order is supplied (GST fix plan S1): the delivery address's state for a delivery and
	 * the branch's state for a pickup, never the state saved on the customer's account. An order fulfilled
	 * before the delivery details were passed falls back to the account's state, then the branch's, as before.
	 */
	static String placeOfSupply(OrderFulfilmentListener.Fulfilment f, CustomerAccount customer, String branchState) {
		if ("PICKUP".equals(f.deliveryMethod())) {
			return branchState;
		}
		if (f.deliveryState() != null) {
			return f.deliveryState();
		}
		if (f.deliveryMethod() == null && customer.getStateCode() != null) {
			return customer.getStateCode();
		}
		return branchState;
	}

	// ---------------------------------------------------------------- reading

	@Transactional(readOnly = true)
	public SalesInvoice get(Long id) {
		ErpContext c = ErpContextHolder.current();
		SalesInvoice i = invoices.findByBusinessIdAndId(c.businessId(), id)
				.orElseThrow(() -> ErpException.notFound("Invoice"));
		if (!c.canActIn(i.getBranchId())) {
			throw ErpException.notFound("Invoice");
		}
		i.getLines().size();
		i.getPayments().size();
		return i;
	}

	/** Sort keys of the invoice list (ADR 0050); the default is the newest first. */
	public static final ErpPaging.Sorts INVOICE_SORTS = ErpPaging.Sorts.by("date", Sort.Direction.DESC, "invoiceDate")
			.and("number", "number").and("total", "grandTotal").and("due", "dueDate");

	@Transactional(readOnly = true)
	public List<SalesInvoice> list(String channel, Long customerId, LocalDate from, LocalDate to, int page) {
		return page(channel, customerId, null, from, to, ErpPaging.Request.of(page, null, null, null, null)).getContent();
	}

	/** The branch's invoices of the dates (default the last 30 days), filtered, sorted and paged (100 a page by default). */
	@Transactional(readOnly = true)
	public Page<SalesInvoice> page(String channel, Long customerId, String number, LocalDate from, LocalDate to,
			ErpPaging.Request request) {
		ErpContext c = ErpContextHolder.current();
		LocalDate f = from == null ? LocalDate.now().minusDays(30) : from;
		LocalDate t = to == null ? LocalDate.now() : to;
		return invoices.list(c.businessId(), c.branchId(), blankToNull(channel), customerId, like(number), f, t,
				ErpPaging.pageable(request, 100, INVOICE_SORTS));
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

	private static String like(String value) {
		return value == null || value.isBlank() ? null : "%" + value.trim().toLowerCase(java.util.Locale.ROOT) + "%";
	}

	/** The register of Schedule H1 and X sales the Drugs and Cosmetics Rules ask a pharmacy to keep (V6.4). */
	@Transactional(readOnly = true)
	public List<SalesInvoiceLine> scheduleRegister(LocalDate from, LocalDate to) {
		ErpContext c = ErpContextHolder.current();
		return invoices.scheduledLines(c.businessId(), c.branchId(), from == null ? LocalDate.now().minusDays(30) : from,
				to == null ? LocalDate.now() : to);
	}

	// ---------------------------------------------------------------- for payments

	/** Locks an invoice for allocating a payment to it, so two payments cannot take the same open amount. */
	@Transactional
	public CreditInvoice lockForPayment(Integer businessId, Long invoiceId) {
		SalesInvoice i = invoices.lock(businessId, invoiceId).orElseThrow(() -> ErpException.notFound("Invoice"));
		BigDecimal credited = BigDecimal.ZERO;
		for (Object[] row : returnsRepo.creditedByInvoice(businessId)) {
			if (invoiceId.equals(row[0])) {
				credited = (BigDecimal) row[1];
			}
		}
		return credit(i, credited);
	}

	/** Invoices sold on credit, oldest first, for one customer or all. */
	@Transactional(readOnly = true)
	public List<CreditInvoice> creditInvoices(Integer businessId, Long customerId) {
		Map<Long, BigDecimal> credited = new java.util.HashMap<>();
		for (Object[] row : returnsRepo.creditedByInvoice(businessId)) {
			credited.put((Long) row[0], (BigDecimal) row[1]);
		}
		return invoices.onCredit(businessId, customerId).stream()
				.map(i -> credit(i, credited.getOrDefault(i.getId(), BigDecimal.ZERO))).toList();
	}

	private static CreditInvoice credit(SalesInvoice i, BigDecimal credited) {
		return new CreditInvoice(i.getId(), i.getNumber(), i.getBranchId(), i.getCustomerAccountId(), i.getInvoiceDate(),
				i.getDueDate(), i.getCreditAmount(), credited);
	}

	// ---------------------------------------------------------------- helpers

	private SalesInvoiceLine line(Integer businessId, Integer branchId, int lineNo, ProductInfo p, InventoryBatch batch,
			int quantity, BigDecimal unitPrice, BigDecimal discountPercent, String buyerState, LocalDate day) {
		return line(businessId, branchId, lineNo, p, batch, quantity, unitPrice, discountPercent, BigDecimal.ZERO,
				buyerState, day);
	}

	/** A line with a percent discount (counter) or an amount in rupees (an online order's offer); GST on the value after it. */
	private SalesInvoiceLine line(Integer businessId, Integer branchId, int lineNo, ProductInfo p, InventoryBatch batch,
			int quantity, BigDecimal unitPrice, BigDecimal discountPercent, BigDecimal discountAmount, String buyerState,
			LocalDate day) {
		BigDecimal gross = unitPrice.multiply(BigDecimal.valueOf(quantity));
		BigDecimal amount = nz(discountAmount).min(gross).setScale(2, RoundingMode.HALF_UP);
		BigDecimal disc = discountOf(gross, discountPercent).add(amount);
		TaxSnapshot t = gst.forProduct(businessId, branchId, p.productId(), gross.subtract(disc),
				GstCalculator.Mode.INCLUSIVE, buyerState, true, day);
		SalesInvoiceLine l = new SalesInvoiceLine();
		l.setBusinessId(businessId);
		l.setProductId(p.productId());
		l.setProductName(p.name());
		l.setBatchId(batch.getId());
		l.setBatchNo(batch.getBatchNo());
		l.setExpiryDate(batch.getExpiryDate());
		l.setDrugSchedule(p.drugSchedule());
		l.setQuantity(quantity);
		l.setMrp(batch.getMrp());
		l.setUnitPrice(unitPrice);
		l.setDiscountPercent(nz(discountPercent));
		l.setDiscountAmount(amount);
		l.setTax(t);
		l.setCostValue(PostingService.money(nz(batch.getPurchaseCost()).multiply(BigDecimal.valueOf(quantity))));
		return l;
	}

	/**
	 * Records the unit a line was sold in (units plan, phase 4): its quantity stays in base units. A part of a pack
	 * taken from one of two batches (5 of a strip's 12) shows in base units, so each line reads as its own part.
	 */
	static void soldAs(SalesInvoiceLine line, ProductInfo p, String unit, int factor) {
		line.setBaseUnit(p.baseUnit());
		boolean whole = unit != null && factor > 1 && line.getQuantity() % factor == 0;
		line.setSoldUnit(whole ? unit : p.baseUnit());
		line.setSoldFactor(whole ? factor : 1);
	}

	/** Sums the lines and rounds the bill to the rupee, as Indian counters do; the difference is round-off. */
	private static void totals(SalesInvoice inv) {
		totals(inv, true);
	}

	/** Sums the lines; a counter bill is rounded to the rupee, an online invoice is not (GST fix plan S5). */
	private static void totals(SalesInvoice inv, boolean toRupee) {
		BigDecimal taxable = BigDecimal.ZERO, tax = BigDecimal.ZERO, discount = BigDecimal.ZERO, total = BigDecimal.ZERO;
		for (SalesInvoiceLine l : inv.getLines()) {
			taxable = taxable.add(l.getTax().getTaxableValue());
			tax = tax.add(l.getTax().tax());
			total = total.add(l.getTax().total());
			discount = discount.add(discountOf(l.getUnitPrice().multiply(BigDecimal.valueOf(l.getQuantity())),
					l.getDiscountPercent())).add(nz(l.getDiscountAmount()));
		}
		for (SalesInvoiceCharge ch : inv.getCharges()) {
			taxable = taxable.add(ch.getTax().getTaxableValue());
			tax = tax.add(ch.getTax().tax());
			total = total.add(ch.getTax().total());
		}
		BigDecimal grand = toRupee ? total.setScale(0, RoundingMode.HALF_UP).setScale(2) : total.setScale(2, RoundingMode.HALF_UP);
		inv.setTaxableTotal(taxable);
		inv.setTaxTotal(tax);
		inv.setDiscountTotal(discount);
		inv.setRoundOff(grand.subtract(total));
		inv.setGrandTotal(grand);
	}

	/** Revenue and output GST on the credit side; what was paid, by method, on the debit side. */
	private JournalEntry post(SalesInvoice inv, CustomerAccount customer) {
		String text = "Sale " + inv.getNumber() + " to " + customer.getName();
		List<Leg> legs = new ArrayList<>();
		if (SalesInvoice.ONLINE.equals(inv.getChannel())) {
			legs.add(new Leg(PostingRoles.RECEIVABLE, null, inv.getGrandTotal(), BigDecimal.ZERO, CustomerService.PARTY,
					customer.getId(), text));
		} else {
			for (SalesPayment p : inv.getPayments()) {
				legs.add(switch (p.getMethod()) {
				case SalesPayment.CASH -> Leg.debit(PostingRoles.CASH, p.getAmount(), text + " (cash)");
				case SalesPayment.UPI, SalesPayment.CARD -> Leg.debit(PostingRoles.CARD_UPI_CLEARING, p.getAmount(),
						text + " (" + p.getMethod().toLowerCase() + ")");
				default -> new Leg(PostingRoles.RECEIVABLE, null, p.getAmount(), BigDecimal.ZERO, CustomerService.PARTY,
						customer.getId(), text + " (credit)");
				});
			}
		}
		legs.add(Leg.credit(PostingRoles.SALES, inv.getTaxableTotal(), text));
		List<TaxSnapshot> taxes = new ArrayList<>(inv.getLines().stream().map(SalesInvoiceLine::getTax).toList());
		inv.getCharges().forEach(ch -> taxes.add(ch.getTax()));
		legs.addAll(GstPostingLegs.output(taxes, text));
		if (inv.getRoundOff().signum() > 0) {
			legs.add(Leg.credit(PostingRoles.ROUND_OFF, inv.getRoundOff(), text));
		} else if (inv.getRoundOff().signum() < 0) {
			legs.add(Leg.debit(PostingRoles.ROUND_OFF, inv.getRoundOff().negate(), text));
		}
		return posting.post(new Posting(inv.getBranchId(), inv.getInvoiceDate(), SOURCE, inv.getId(),
				"sales-invoice:" + inv.getId(), text, legs));
	}

	/** A composition pharmacy sells only within its own state (GST fix plan S6). */
	private void checkCompositionState(BusinessSettings s, Integer businessId, Integer branchId, String buyerState) {
		if (s.getGstScheme() != GstScheme.COMPOSITION || buyerState == null) {
			return;
		}
		String own = gst.branchState(businessId, branchId, s);
		if (own != null && !own.equals(buyerState)) {
			throw ErpException.conflict("COMPOSITION_INTERSTATE", "A composition pharmacy cannot sell to a buyer in "
					+ GstStates.nameOf(buyerState) + ": the scheme allows sales within " + GstStates.nameOf(own) + " only");
		}
	}

	private void checkDiscount(ErpContext c, BusinessSettings s, BigDecimal pct) {
		BigDecimal d = nz(pct);
		if (d.signum() < 0 || d.compareTo(BigDecimal.valueOf(100)) > 0) {
			throw ErpException.invalid("Discount must be between 0 and 100 percent");
		}
		if (d.compareTo(BigDecimal.valueOf(s.getMaxDiscountPercent())) > 0 && !c.has(ErpPermissions.SALES_DISCOUNT_OVERRIDE)) {
			throw ErpException.forbidden("Discounts above " + s.getMaxDiscountPercent() + "% need a manager");
		}
	}

	private void checkCredit(Integer businessId, BusinessSettings s, CustomerAccount customer, BigDecimal credit) {
		if (!s.isCreditSalesEnabled()) {
			throw ErpException.conflict("CREDIT_OFF", "Credit sales are turned off for this business");
		}
		if (customer.isWalkIn() || !customer.isCreditAllowed()) {
			throw ErpException.conflict("CREDIT_NOT_ALLOWED", customer.getName() + " cannot buy on credit");
		}
		BigDecimal owed = customers.owed(businessId, customer.getId());
		if (owed.add(credit).compareTo(nz(customer.getCreditLimit())) > 0) {
			throw ErpException.conflict("CREDIT_LIMIT", customer.getName() + " owes " + owed + "; the credit limit is "
					+ customer.getCreditLimit());
		}
	}

	/** The batch's selling price (GST included), else the product's shop price, else null. */
	static BigDecimal priceOf(InventoryBatch batch, ProductInfo p) {
		if (batch.getSellingPrice() != null && batch.getSellingPrice().signum() > 0) {
			return batch.getSellingPrice();
		}
		return p.price() != null && p.price().signum() > 0 ? p.basePrice() : null;
	}

	private static BigDecimal unitPrice(InventoryBatch batch, ProductInfo p) {
		BigDecimal price = priceOf(batch, p);
		if (price == null) {
			throw ErpException.conflict("NO_PRICE", p.name() + " has no selling price");
		}
		return price;
	}

	private Map<Long, List<ProductUnit>> packsOf(Integer businessId, List<LineInput> lines) {
		return catalog.packs(businessId, lines.stream().map(LineInput::productId).filter(Objects::nonNull).distinct().toList());
	}

	static BigDecimal discountOf(BigDecimal gross, BigDecimal pct) {
		return nz(pct).signum() == 0 ? BigDecimal.ZERO.setScale(2)
				: gross.multiply(pct).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
	}

	private static boolean prescriptionGiven(PrescriptionInput rx) {
		return rx != null && trim(rx.prescriberName()) != null && trim(rx.patientName()) != null;
	}

	private static String trim(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}

	private static BigDecimal nz(BigDecimal v) {
		return v == null ? BigDecimal.ZERO : v;
	}
}
