package com.lylac.erp.purchasing.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.accounting.application.PostingService;
import com.lylac.erp.accounting.application.PostingService.Leg;
import com.lylac.erp.accounting.application.PostingService.Posting;
import com.lylac.erp.accounting.domain.JournalEntry;
import com.lylac.erp.accounting.domain.PostingRoles;
import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.catalog.application.CatalogService;
import com.lylac.erp.catalog.application.PackAmounts;
import com.lylac.erp.catalog.application.ProductInfo;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.gst.application.GstCalculator;
import com.lylac.erp.gst.application.GstPostingLegs;
import com.lylac.erp.gst.application.GstService;
import com.lylac.erp.gst.domain.TaxSnapshot;
import com.lylac.erp.inventory.application.InventoryService;
import com.lylac.erp.inventory.domain.InventoryMovement;
import com.lylac.erp.inventory.domain.MovementType;
import com.lylac.erp.numbering.application.NumberingService;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.GstScheme;
import com.lylac.erp.purchasing.domain.GoodsReceipt;
import com.lylac.erp.purchasing.domain.PurchaseInvoice;
import com.lylac.erp.purchasing.domain.PurchaseInvoiceLine;
import com.lylac.erp.purchasing.domain.PurchaseReturn;
import com.lylac.erp.purchasing.domain.PurchaseReturnLine;
import com.lylac.erp.purchasing.domain.Supplier;
import com.lylac.erp.purchasing.infrastructure.GoodsReceiptRepository;
import com.lylac.erp.purchasing.infrastructure.PurchaseInvoiceRepository;
import com.lylac.erp.purchasing.infrastructure.PurchaseReturnRepository;

/**
 * Direct purchases (plan V5.2) and purchase returns (V5.4). A bill is entered as a draft; receiving
 * it makes a goods receipt, books every batch into stock at its cost and posts the bill to the books
 * in one transaction, so stock rises only when goods are accepted. Structured purchase orders with
 * partial deliveries (V5.3) are v2.x and not built (D3).
 */
@Service
public class PurchaseService {

	/** A bill line as entered; {@code unit} is a pack code (STRIP, BOX) or null for base units. */
	/** A bill line; {@code gstRate} is the GST % printed on the supplier's bill, null for the product's (B1). */
	public record LineInput(Long productId, String batchNo, LocalDate mfgDate, LocalDate expiryDate, BigDecimal mrp,
			BigDecimal sellingPrice, int quantity, int freeQuantity, String unit, BigDecimal rate,
			BigDecimal discountPercent, BigDecimal gstRate) {

		public LineInput(Long productId, String batchNo, LocalDate mfgDate, LocalDate expiryDate, BigDecimal mrp,
				BigDecimal sellingPrice, int quantity, int freeQuantity, String unit, BigDecimal rate,
				BigDecimal discountPercent) {
			this(productId, batchNo, mfgDate, expiryDate, mrp, sellingPrice, quantity, freeQuantity, unit, rate,
					discountPercent, null);
		}
	}

	/** A bill; {@code printedTotal} is the total printed on it (B3), checked against the lines before receiving. */
	public record InvoiceInput(Long supplierId, String supplierInvoiceNo, LocalDate invoiceDate, LocalDate dueDate,
			BigDecimal roundOff, String notes, List<LineInput> lines, BigDecimal printedTotal) {

		public InvoiceInput(Long supplierId, String supplierInvoiceNo, LocalDate invoiceDate, LocalDate dueDate,
				BigDecimal roundOff, String notes, List<LineInput> lines) {
			this(supplierId, supplierInvoiceNo, invoiceDate, dueDate, roundOff, notes, lines, null);
		}
	}

	public record ReturnLineInput(Long invoiceLineId, int quantity) {
	}

	public record ReturnInput(Long invoiceId, String reason, String supplierCreditNote, List<ReturnLineInput> lines) {
	}

	private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

	/** A received bill as the payments module sees it: its total and what returns took off. */
	public record OpenBill(Long id, String number, String supplierInvoiceNo, Integer branchId, Long supplierId,
			LocalDate invoiceDate, LocalDate dueDate, BigDecimal total, BigDecimal returned) {
	}

	private final PurchaseInvoiceRepository invoices;
	private final GoodsReceiptRepository receipts;
	private final PurchaseReturnRepository returns;
	private final SupplierService suppliers;
	private final CatalogService catalog;
	private final GstService gst;
	private final InventoryService inventory;
	private final PostingService posting;
	private final NumberingService numbering;
	private final OrganisationService organisation;
	private final AuditService audit;

	private final PurchaseDocuments documents;

	public PurchaseService(PurchaseInvoiceRepository invoices, GoodsReceiptRepository receipts,
			PurchaseReturnRepository returns, SupplierService suppliers, CatalogService catalog, GstService gst,
			InventoryService inventory, PostingService posting, NumberingService numbering,
			OrganisationService organisation, AuditService audit, PurchaseDocuments documents) {
		this.documents = documents;
		this.invoices = invoices;
		this.receipts = receipts;
		this.returns = returns;
		this.suppliers = suppliers;
		this.catalog = catalog;
		this.gst = gst;
		this.inventory = inventory;
		this.posting = posting;
		this.numbering = numbering;
		this.organisation = organisation;
		this.audit = audit;
	}

	/** Sort keys of the purchase bill list (ADR 0050); the default is the newest bill first. */
	public static final com.lylac.erp.common.web.ErpPaging.Sorts INVOICE_SORTS = com.lylac.erp.common.web.ErpPaging.Sorts.by("date", org.springframework.data.domain.Sort.Direction.DESC, "invoiceDate")
			.and("number", "number").and("due", "dueDate").and("total", "grandTotal");

	/** Sort keys of the returns list; the default is the newest return first. */
	public static final com.lylac.erp.common.web.ErpPaging.Sorts RETURN_SORTS = com.lylac.erp.common.web.ErpPaging.Sorts.by("date", org.springframework.data.domain.Sort.Direction.DESC, "returnDate")
			.and("number", "number").and("total", "total");

	/** One page of the branch's purchase bills (100 a page by default). */
	@Transactional(readOnly = true)
	public org.springframework.data.domain.Page<PurchaseInvoice> page(Long supplierId, String status, String q, java.time.LocalDate from,
			java.time.LocalDate to, com.lylac.erp.common.web.ErpPaging.Request request) {
		ErpContext c = ErpContextHolder.current();
		String like = q == null || q.isBlank() ? null : "%" + q.trim().toLowerCase(java.util.Locale.ROOT) + "%";
		return invoices.page(c.businessId(), c.branchId(), supplierId, status == null || status.isBlank() ? null : status.trim(),
				// PostgreSQL cannot type a date parameter tested only for null, so "no limit" is a far date
				like, from == null ? java.time.LocalDate.of(1900, 1, 1) : from,
				to == null ? java.time.LocalDate.of(9999, 12, 31) : to,
				com.lylac.erp.common.web.ErpPaging.pageable(request, 100, INVOICE_SORTS));
	}

	/** One page of the branch's returns to suppliers (100 a page by default). */
	@Transactional(readOnly = true)
	public org.springframework.data.domain.Page<PurchaseReturn> returnsPage(Long supplierId, com.lylac.erp.common.web.ErpPaging.Request request) {
		ErpContext c = ErpContextHolder.current();
		return returns.page(c.businessId(), c.branchId(), supplierId, com.lylac.erp.common.web.ErpPaging.pageable(request, 100, RETURN_SORTS));
	}

	@Transactional(readOnly = true)
	public List<PurchaseInvoice> list(Long supplierId, String status, int page) {
		ErpContext c = ErpContextHolder.current();
		return invoices.list(c.businessId(), c.branchId(), supplierId, status, PageRequest.of(Math.max(0, page), 100));
	}

	@Transactional(readOnly = true)
	public PurchaseInvoice get(Long id) {
		ErpContext c = ErpContextHolder.current();
		PurchaseInvoice i = invoices.findByBusinessIdAndId(c.businessId(), id)
				.filter(x -> x.getBranchId().equals(c.branchId())).orElseThrow(() -> ErpException.notFound("Purchase bill"));
		i.getLines().size();
		return i;
	}

	/** Saves a new draft bill with its tax worked out; nothing changes in stock or the books yet. */
	@Transactional
	public PurchaseInvoice createDraft(InvoiceInput in) {
		ErpContext c = ErpContextHolder.current();
		PurchaseInvoice i = new PurchaseInvoice();
		i.setBusinessId(c.businessId());
		i.setBranchId(c.branchId());
		fill(c, i, in);
		i = invoices.save(i);
		audit.record("PurchaseInvoice", i.getId(), "DRAFT", null, Map.of("supplierInvoiceNo", i.getSupplierInvoiceNo()));
		return i;
	}

	@Transactional
	public PurchaseInvoice updateDraft(Long id, InvoiceInput in) {
		ErpContext c = ErpContextHolder.current();
		PurchaseInvoice i = locked(c, id);
		if (!i.isDraft()) {
			throw ErpException.conflict("NOT_DRAFT", "Only a draft bill can be changed");
		}
		i.getLines().clear();
		invoices.flush();
		fill(c, i, in);
		return i;
	}

	/**
	 * Works a bill out without saving it (GST fix plan B1, B3): the tax of each line at its GST %, the totals and
	 * the difference from the printed total, for the screen to show while the bill is typed.
	 */
	@Transactional(readOnly = true)
	public PurchaseInvoice preview(InvoiceInput in) {
		ErpContext c = ErpContextHolder.current();
		PurchaseInvoice i = new PurchaseInvoice();
		i.setBusinessId(c.businessId());
		i.setBranchId(c.branchId());
		fill(c, i, in, true);
		return i;
	}

	/**
	 * Blocks a received bill's input tax credit with a reason (for example goods for personal use), or puts it back
	 * to pending (GST fix plan B4). Matching with the supplier's return sets the other states later. The books are
	 * not changed here; reversing blocked credit is its own step.
	 */
	@Transactional
	public PurchaseInvoice setItc(Long id, boolean blocked, String reason) {
		ErpContext c = ErpContextHolder.current();
		PurchaseInvoice i = locked(c, id);
		if (i.getItcStatus() == null) {
			throw ErpException.conflict("NO_ITC", "This bill claims no input tax credit");
		}
		String before = i.getItcStatus();
		if (blocked) {
			if (reason == null || reason.isBlank()) {
				throw ErpException.invalid("Say why the credit is blocked");
			}
			String why = reason.trim();
			if (why.length() > 200) {
				throw ErpException.invalid("The reason can have at most 200 characters");
			}
			i.setItcStatus(PurchaseInvoice.ITC_BLOCKED);
			i.setItcBlockReason(why);
		} else {
			if (!PurchaseInvoice.ITC_BLOCKED.equals(i.getItcStatus())) {
				throw ErpException.conflict("NOT_BLOCKED", "Only blocked credit can be put back to pending");
			}
			i.setItcStatus(PurchaseInvoice.ITC_PENDING);
			i.setItcBlockReason(null);
		}
		audit.record("PurchaseInvoice", i.getId(), "ITC_STATUS", Map.of("itcStatus", before),
				Map.of("itcStatus", i.getItcStatus()));
		return i;
	}

	@Transactional
	public PurchaseInvoice cancel(Long id) {
		ErpContext c = ErpContextHolder.current();
		PurchaseInvoice i = locked(c, id);
		if (!i.isDraft()) {
			throw ErpException.conflict("NOT_DRAFT", "A received bill cannot be cancelled; return the goods instead");
		}
		i.setStatus(PurchaseInvoice.CANCELLED);
		audit.record("PurchaseInvoice", i.getId(), "CANCEL", null, null);
		return i;
	}

	/**
	 * Accepts the goods: a goods receipt, a stock receipt per batch at the line's cost (free units
	 * included), and the bill posted to the books (stock, input GST, payable to the supplier).
	 */
	@Transactional
	public PurchaseInvoice receive(Long id) {
		ErpContext c = ErpContextHolder.current();
		PurchaseInvoice i = locked(c, id);
		if (!i.isDraft()) {
			throw ErpException.conflict("NOT_DRAFT", "This bill is " + i.getStatus().toLowerCase());
		}
		BigDecimal off = printedDifference(i);
		if (off.signum() != 0) {
			// GST fix plan B3: more than a rupee between the lines and the printed total stops receiving
			throw ErpException.conflict("TOTAL_MISMATCH", "The lines come to Rs. " + i.getGrandTotal()
					+ " but the bill says Rs. " + i.getPrintedTotal() + ", a difference of Rs. " + off.abs()
					+ ". Check the quantities, rates and GST % against the bill before receiving it.");
		}
		if (i.getLines().isEmpty()) {
			throw ErpException.invalid("A bill needs at least one line");
		}
		if (invoices.duplicate(c.businessId(), i.getSupplierId(), i.getSupplierInvoiceNo(), i.getId())) {
			throw ErpException.conflict("DUPLICATE_BILL", "Bill " + i.getSupplierInvoiceNo() + " of this supplier is already entered");
		}
		// a line typed in another base unit would be counted wrong: 2 STRIP typed, renamed to TABLET, come in as 2
		for (PurchaseInvoiceLine l : i.getLines()) {
			String today = catalog.product(c.businessId(), l.getProductId()).baseUnit();
			if (l.getBaseUnit() == null || !l.getBaseUnit().equals(today)) {
				throw ErpException.conflict("LINE_UNIT_CHANGED", "Line " + l.getLineNo() + " was typed when the product "
						+ (l.getBaseUnit() == null ? "had no recorded unit" : "was counted in " + l.getBaseUnit())
						+ "; it is counted in " + today + " now. Cancel this bill and type it again");
			}
		}
		Supplier supplier = suppliers.get(c.businessId(), i.getSupplierId());
		i.setNumber(numbering.next("PI", i.getInvoiceDate()));

		GoodsReceipt grn = new GoodsReceipt();
		grn.setBusinessId(c.businessId());
		grn.setBranchId(c.branchId());
		grn.setNumber(numbering.next("GRN", LocalDate.now()));
		grn.setInvoiceId(i.getId());
		grn.setSupplierId(i.getSupplierId());
		grn.setReceivedBy(c.userId());
		grn.setUnits(i.getLines().stream().mapToInt(PurchaseInvoiceLine::receivedUnits).sum());
		grn = receipts.save(grn);

		BigDecimal stockValue = BigDecimal.ZERO;
		for (PurchaseInvoiceLine l : i.getLines()) {
			InventoryMovement m = inventory.receive(new InventoryService.BatchSpec(l.getProductId(), l.getBatchNo(),
					l.getMfgDate(), l.getExpiryDate(), l.getUnitCost(), l.getSellingPrice(), l.getMrp()),
					l.receivedUnits(), MovementType.RECEIPT, "GOODS_RECEIPT", grn.getId(),
					"grn:" + grn.getId() + ":" + l.getId());
			l.setBatchId(m.getBatchId());
			// the stock account takes the exact change in the batch's carried value; paise lost spreading the
			// line's cost over its units fall into rounding below
			stockValue = stockValue.add(m.getValueChange());
		}

		boolean claimsInput = claimsInputTax(c.businessId());
		List<TaxSnapshot> taxes = i.getLines().stream().map(PurchaseInvoiceLine::getTax).toList();
		String text = "Purchase " + i.getSupplierInvoiceNo() + " from " + supplier.getName();
		List<Leg> legs = new ArrayList<>();
		legs.add(Leg.debit(PostingRoles.STOCK, stockValue, text));
		BigDecimal debits = stockValue;
		if (claimsInput) {
			for (Leg g : GstPostingLegs.input(taxes, text)) {
				legs.add(g);
				debits = debits.add(g.debit());
			}
		}
		BigDecimal payable = i.getGrandTotal();
		// what is left (round off on the bill and paise lost spreading cost over units) goes to rounding
		BigDecimal residual = payable.subtract(debits);
		if (residual.signum() > 0) {
			legs.add(Leg.debit(PostingRoles.ROUND_OFF, residual, "Rounding"));
		} else if (residual.signum() < 0) {
			legs.add(Leg.credit(PostingRoles.ROUND_OFF, residual.negate(), "Rounding"));
		}
		legs.add(new Leg(PostingRoles.PAYABLE, null, BigDecimal.ZERO, payable, SupplierService.PARTY, supplier.getId(), text));
		// the bill is taken in under the branch's registration (GST fix plan phase 3); input tax needs one
		boolean postsGst = claimsInput && taxes.stream().anyMatch(t -> t.tax().signum() > 0);
		var registration = (postsGst ? organisation.documentRegistration(c.businessId(), c.branchId(), i.getInvoiceDate())
				: organisation.branchRegistration(c.businessId(), c.branchId())).orElse(null);
		if (registration != null) {
			i.setRegistrationId(registration.getId());
			i.setOwnGstin(registration.getGstin());
		}
		JournalEntry e = posting.post(new Posting(c.branchId(), i.getInvoiceDate(), "PURCHASE_INVOICE", i.getId(),
				"purchase:" + i.getId(), text, legs));
		i.setJournalEntryId(e.getId());
		// GST fix plan B4: credit taken into the books waits for the supplier's return before it is claimed
		i.setItcStatus(claimsInput && supplier.chargesGst() && i.getTaxTotal().signum() > 0 ? PurchaseInvoice.ITC_PENDING
				: null);
		i.setStatus(PurchaseInvoice.RECEIVED);
		i.setReceivedBy(c.userId());
		i.setReceivedAt(Instant.now());
		documents.issue(i);
		audit.record("PurchaseInvoice", i.getId(), "RECEIVE", null, Map.of("number", i.getNumber(), "grn", grn.getNumber(),
				"total", payable));
		return i;
	}

	/**
	 * Sends goods of a received bill back to the supplier (V5.4): stock leaves the batches, and the
	 * supplier owes the cost and the input tax of those units back.
	 */
	@Transactional
	public PurchaseReturn returnGoods(ReturnInput in) {
		ErpContext c = ErpContextHolder.current();
		if (in.reason() == null || in.reason().isBlank()) {
			throw ErpException.invalid("Say why the goods go back");
		}
		PurchaseInvoice i = locked(c, in.invoiceId());
		if (!PurchaseInvoice.RECEIVED.equals(i.getStatus())) {
			throw ErpException.conflict("NOT_RECEIVED", "Only goods of a received bill can be returned");
		}
		if (in.lines() == null || in.lines().isEmpty()) {
			throw ErpException.invalid("Choose what goes back");
		}
		Supplier supplier = suppliers.get(c.businessId(), i.getSupplierId());
		boolean claimsInput = claimsInputTax(c.businessId());
		PurchaseReturn r = new PurchaseReturn();
		r.setBusinessId(c.businessId());
		r.setBranchId(c.branchId());
		r.setNumber(numbering.next("DN", LocalDate.now()));
		r.setInvoiceId(i.getId());
		// a debit note goes out under the bill's registration and GSTIN
		r.setRegistrationId(i.getRegistrationId());
		r.setOwnGstin(i.getOwnGstin());
		r.setSupplierId(i.getSupplierId());
		r.setReturnDate(LocalDate.now());
		r.setReason(in.reason().trim());
		r.setSupplierCreditNote(in.supplierCreditNote());
		BigDecimal cost = BigDecimal.ZERO;
		List<TaxSnapshot> taxes = new ArrayList<>();
		for (ReturnLineInput li : in.lines()) {
			PurchaseInvoiceLine line = i.getLines().stream().filter(x -> x.getId().equals(li.invoiceLineId())).findFirst()
					.orElseThrow(() -> ErpException.notFound("Bill line"));
			if (li.quantity() <= 0 || li.quantity() > line.receivedUnits() - line.getReturnedQuantity()) {
				throw ErpException.invalid("Line " + line.getLineNo() + ": at most "
						+ (line.receivedUnits() - line.getReturnedQuantity()) + " units can go back");
			}
			int units = line.receivedUnits();
			TaxSnapshot t = line.getTax();
			TaxSnapshot part = new TaxSnapshot(t.getHsnCode(), share(t.getTaxableValue(), li.quantity(), units), t.getRate(),
					share(t.getCgst(), li.quantity(), units), share(t.getSgst(), li.quantity(), units),
					share(t.getIgst(), li.quantity(), units), share(t.getCess(), li.quantity(), units), t.getCategory());
			BigDecimal value = money(line.getUnitCost().multiply(BigDecimal.valueOf(li.quantity())));
			PurchaseReturnLine rl = new PurchaseReturnLine();
			rl.setBusinessId(c.businessId());
			rl.setInvoiceLineId(line.getId());
			rl.setBatchId(line.getBatchId());
			rl.setProductId(line.getProductId());
			rl.setQuantity(li.quantity());
			rl.setCostValue(value);
			rl.setTax(part);
			r.addLine(rl);
			line.setReturnedQuantity(line.getReturnedQuantity() + li.quantity());
			cost = cost.add(value);
			taxes.add(part);
		}
		r = returns.save(r);
		BigDecimal carried = BigDecimal.ZERO;
		for (PurchaseReturnLine rl : r.getLines()) {
			InventoryMovement m = inventory.change(rl.getBatchId(), MovementType.PURCHASE_RETURN, -rl.getQuantity(), 0,
					"PURCHASE_RETURN", r.getId(), "purchase-return:" + r.getId() + ":" + rl.getInvoiceLineId(), r.getReason());
			carried = carried.add(m.getValueChange().negate());
		}
		String text = "Return " + r.getNumber() + " to " + supplier.getName();
		List<Leg> legs = new ArrayList<>();
		legs.add(Leg.credit(PostingRoles.STOCK, carried, text));
		// the supplier owes the line's cost; paise between that and the batch's carried value go to rounding
		BigDecimal paise = cost.subtract(carried);
		if (paise.signum() > 0) {
			legs.add(Leg.credit(PostingRoles.ROUND_OFF, paise, "Rounding"));
		} else if (paise.signum() < 0) {
			legs.add(Leg.debit(PostingRoles.ROUND_OFF, paise.negate(), "Rounding"));
		}
		BigDecimal claim = cost;
		if (claimsInput) {
			for (Leg g : GstPostingLegs.input(taxes, text)) {
				legs.add(Leg.credit(g.role(), g.debit(), g.description()));
				claim = claim.add(g.debit());
			}
		}
		legs.add(new Leg(PostingRoles.PAYABLE, null, claim, BigDecimal.ZERO, SupplierService.PARTY, supplier.getId(), text));
		JournalEntry e = posting.post(new Posting(c.branchId(), r.getReturnDate(), "PURCHASE_RETURN", r.getId(),
				"purchase-return:" + r.getId(), text, legs));
		r.setTotal(claim);
		r.setJournalEntryId(e.getId());
		audit.record("PurchaseReturn", r.getId(), "POST", null, Map.of("number", r.getNumber(), "total", claim));
		return r;
	}

	@Transactional(readOnly = true)
	public List<PurchaseReturn> returns(int page) {
		ErpContext c = ErpContextHolder.current();
		return returns.list(c.businessId(), c.branchId(), PageRequest.of(Math.max(0, page), 100));
	}

	@Transactional(readOnly = true)
	public List<GoodsReceipt> receiptsOf(Long invoiceId) {
		return receipts.findByBusinessIdAndInvoiceId(ErpContextHolder.current().businessId(), invoiceId);
	}

	// ---- helpers ----

	private PurchaseInvoice locked(ErpContext c, Long id) {
		PurchaseInvoice i = invoices.lock(c.businessId(), id).filter(x -> x.getBranchId().equals(c.branchId()))
				.orElseThrow(() -> ErpException.notFound("Purchase bill"));
		i.getLines().size();
		return i;
	}

	private void fill(ErpContext c, PurchaseInvoice i, InvoiceInput in) {
		fill(c, i, in, false);
	}

	private void fill(ErpContext c, PurchaseInvoice i, InvoiceInput in, boolean preview) {
		Supplier supplier = suppliers.get(c.businessId(), in.supplierId());
		if (!supplier.isActive()) {
			throw ErpException.invalid("Supplier " + supplier.getName() + " is switched off");
		}
		String billNo = in.supplierInvoiceNo() == null ? "" : in.supplierInvoiceNo().trim();
		if (billNo.isEmpty()) {
			throw ErpException.invalid("Enter the supplier's bill number");
		}
		if (!preview && invoices.duplicate(c.businessId(), supplier.getId(), billNo, i.getId())) {
			throw ErpException.conflict("DUPLICATE_BILL", "Bill " + billNo + " of this supplier is already entered");
		}
		LocalDate date = in.invoiceDate() == null ? LocalDate.now() : in.invoiceDate();
		if (date.isAfter(LocalDate.now())) {
			throw ErpException.invalid("A bill cannot be dated in the future");
		}
		BigDecimal roundOff = money(in.roundOff());
		if (roundOff.abs().compareTo(BigDecimal.ONE) > 0) {
			throw ErpException.invalid("Round off is at most one rupee either way");
		}
		if (in.lines() == null || in.lines().isEmpty()) {
			throw ErpException.invalid("A bill needs at least one line");
		}
		i.setSupplierId(supplier.getId());
		i.setSupplierInvoiceNo(billNo);
		i.setInvoiceDate(date);
		i.setDueDate(in.dueDate() != null ? in.dueDate() : date.plusDays(supplier.getPaymentTermsDays()));
		i.setNotes(in.notes());
		i.setRoundOff(roundOff);
		boolean claimsInput = claimsInputTax(c.businessId());
		BigDecimal taxable = BigDecimal.ZERO;
		BigDecimal tax = BigDecimal.ZERO;
		for (LineInput li : in.lines()) {
			PurchaseInvoiceLine l = line(c, li, supplier, date, claimsInput);
			i.addLine(l);
			taxable = taxable.add(l.getTax().getTaxableValue());
			tax = tax.add(l.getTax().tax());
		}
		i.setTaxableTotal(taxable);
		i.setTaxTotal(tax);
		// B3: the printed total decides the round off when the lines come within a rupee of it; a bigger
		// difference is kept and stops receiving until the lines or the GST % are put right
		BigDecimal printed = in.printedTotal() == null ? null : money(in.printedTotal());
		if (printed != null) {
			if (printed.signum() < 0) {
				throw ErpException.invalid("The printed total cannot be below zero");
			}
			BigDecimal diff = printed.subtract(taxable.add(tax));
			if (diff.abs().compareTo(BigDecimal.ONE) <= 0) {
				roundOff = diff;
				i.setRoundOff(roundOff);
			}
		}
		i.setPrintedTotal(printed);
		i.setGrandTotal(taxable.add(tax).add(roundOff));
	}

	/** How far the bill's lines are from its printed total; zero when no printed total was given. */
	public static BigDecimal printedDifference(PurchaseInvoice i) {
		return i.getPrintedTotal() == null ? BigDecimal.ZERO : i.getPrintedTotal().subtract(i.getGrandTotal());
	}

	private PurchaseInvoiceLine line(ErpContext c, LineInput li, Supplier supplier, LocalDate date, boolean claimsInput) {
		if (li.productId() == null) {
			throw ErpException.invalid("Each line needs a product");
		}
		ProductInfo product = catalog.product(c.businessId(), li.productId());
		if (li.batchNo() == null || li.batchNo().isBlank()) {
			throw ErpException.invalid("Each line needs a batch number");
		}
		if (li.expiryDate() == null || !li.expiryDate().isAfter(date)) {
			throw ErpException.invalid("Batch " + li.batchNo() + " needs an expiry date after the bill date");
		}
		if (li.quantity() <= 0 || li.freeQuantity() < 0) {
			throw ErpException.invalid("Batch " + li.batchNo() + ": quantity must be more than 0 and free units 0 or more");
		}
		BigDecimal rate = li.rate() == null ? BigDecimal.ZERO : li.rate();
		BigDecimal discount = li.discountPercent() == null ? BigDecimal.ZERO : li.discountPercent();
		if (rate.signum() <= 0 || discount.signum() < 0 || discount.compareTo(HUNDRED) >= 0) {
			throw ErpException.invalid("Batch " + li.batchNo() + ": give a rate above 0 and a discount under 100%");
		}
		BigDecimal mrp = li.mrp() == null ? BigDecimal.ZERO : li.mrp();
		BigDecimal selling = li.sellingPrice() == null || li.sellingPrice().signum() == 0 ? mrp : li.sellingPrice();
		if (mrp.signum() <= 0 || selling.compareTo(mrp) > 0) {
			throw ErpException.invalid("Batch " + li.batchNo() + ": give the MRP, and a selling price no higher than it");
		}
		// the quantity, rate, MRP and selling price are for one of the line's unit: all four convert together
		int factor = catalog.factor(c.businessId(), li.productId(), li.unit());
		PackAmounts typed = PackAmounts.of(factor, li.quantity(), rate, mrp, selling);
		int quantity = typed.quantity();
		int free = PackAmounts.baseQuantity(factor, li.freeQuantity());
		BigDecimal unitRate = typed.cost();
		BigDecimal unitMrp = typed.mrp();
		BigDecimal unitSelling = typed.sellingPrice();
		BigDecimal gross = rate.multiply(BigDecimal.valueOf(li.quantity()));
		BigDecimal net = money(gross.subtract(gross.multiply(discount).divide(HUNDRED, 10, RoundingMode.HALF_UP)));
		TaxSnapshot tax;
		BigDecimal productRate = null;
		if (!supplier.chargesGst()) {
			// an unregistered supplier charges no GST, and a composition supplier's bill of supply carries none, so
			// neither gives input tax credit: the whole amount is the cost (GST fix plan B2)
			boolean composition = Supplier.COMPOSITION.equals(supplier.getGstType());
			tax = GstCalculator.calculate(new GstCalculator.Input(null, net, BigDecimal.ZERO, BigDecimal.ZERO,
					composition ? "TAXABLE" : "NON_GST", null, null, composition, GstCalculator.Mode.EXCLUSIVE));
		} else {
			GstService.PurchaseTax t = gst.forPurchase(c.businessId(), c.branchId(), li.productId(), net,
					supplier.getStateCode(), date, li.gstRate());
			tax = t.tax();
			productRate = t.productRate();
		}
		BigDecimal costValue = claimsInput ? tax.getTaxableValue() : tax.total();
		PurchaseInvoiceLine l = new PurchaseInvoiceLine();
		l.setBusinessId(c.businessId());
		l.setProductId(li.productId());
		l.setBatchNo(li.batchNo().trim().toUpperCase());
		l.setMfgDate(li.mfgDate());
		l.setExpiryDate(li.expiryDate());
		l.setMrp(unitMrp);
		l.setSellingPrice(unitSelling);
		l.setQuantity(quantity);
		l.setFreeQuantity(free);
		l.setRate(unitRate);
		l.setDiscountPercent(discount);
		l.setTax(tax);
		// what was typed, so the opened bill reads as typed; stock and money stay in base units (units plan, phase 3)
		l.setBaseUnit(product.baseUnit());
		l.setBoughtUnit(li.unit() == null || li.unit().isBlank() ? product.baseUnit() : li.unit().trim().toUpperCase());
		l.setBoughtFactor(factor);
		l.setBoughtRate(rate);
		l.setBoughtMrp(mrp);
		l.setProductGstRate(productRate);
		// free units spread the cost: every unit received carries an equal share (D8)
		l.setUnitCost(costValue.divide(BigDecimal.valueOf(quantity + free), 4, RoundingMode.HALF_UP));
		return l;
	}

	/** A regular-scheme business takes credit for input GST; a composition or unregistered one carries it in cost. */
	private boolean claimsInputTax(Integer businessId) {
		return organisation.requireSettings(businessId).getGstScheme() == GstScheme.REGULAR;
	}

	private static BigDecimal share(BigDecimal value, int part, int whole) {
		return money(value.multiply(BigDecimal.valueOf(part)).divide(BigDecimal.valueOf(whole), 10, RoundingMode.HALF_UP));
	}

	private static BigDecimal money(BigDecimal v) {
		return (v == null ? BigDecimal.ZERO : v).setScale(2, RoundingMode.HALF_UP);
	}

	/** Locks a received bill for allocating a payment to it. */
	@Transactional
	public OpenBill lockForPayment(Integer businessId, Long billId) {
		PurchaseInvoice i = invoices.lock(businessId, billId).filter(b -> PurchaseInvoice.RECEIVED.equals(b.getStatus()))
				.orElseThrow(() -> ErpException.notFound("Bill"));
		BigDecimal returned = BigDecimal.ZERO;
		for (Object[] row : returns.returnedByInvoice(businessId)) {
			if (billId.equals(row[0])) {
				returned = (BigDecimal) row[1];
			}
		}
		return open(i, returned);
	}

	/** Received bills, oldest first, for one supplier or all. */
	@Transactional(readOnly = true)
	public List<OpenBill> receivedBills(Integer businessId, Long supplierId) {
		Map<Long, BigDecimal> returned = new java.util.HashMap<>();
		for (Object[] row : returns.returnedByInvoice(businessId)) {
			returned.put((Long) row[0], (BigDecimal) row[1]);
		}
		return invoices.received(businessId, supplierId).stream()
				.map(i -> open(i, returned.getOrDefault(i.getId(), BigDecimal.ZERO))).toList();
	}

	private static OpenBill open(PurchaseInvoice i, BigDecimal returned) {
		return new OpenBill(i.getId(), i.getNumber(), i.getSupplierInvoiceNo(), i.getBranchId(), i.getSupplierId(),
				i.getInvoiceDate(), i.getDueDate(), i.getGrandTotal(), returned);
	}
}
