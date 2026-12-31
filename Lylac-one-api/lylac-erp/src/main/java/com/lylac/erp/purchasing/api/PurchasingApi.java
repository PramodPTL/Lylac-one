package com.lylac.erp.purchasing.api;

import com.lylac.erp.common.web.ErpPaging;
import jakarta.servlet.http.HttpServletResponse;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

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
import com.lylac.erp.catalog.application.CatalogService;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.security.RequiresErpPermission;
import com.lylac.erp.common.security.RequiresFeature;
import com.lylac.erp.common.web.ErpWebConfiguration;
import com.lylac.erp.entitlement.domain.ErpFeatures;
import com.lylac.erp.gst.domain.TaxSnapshot;
import com.lylac.erp.purchasing.application.PurchaseService;
import com.lylac.erp.purchasing.application.SupplierService;
import com.lylac.erp.purchasing.domain.GoodsReceipt;
import com.lylac.erp.purchasing.domain.PurchaseInvoice;
import com.lylac.erp.purchasing.domain.PurchaseInvoiceLine;
import com.lylac.erp.catalog.application.ProductUnits;
import com.lylac.erp.purchasing.domain.PurchaseReturn;
import com.lylac.erp.purchasing.domain.Supplier;

/** Suppliers, purchase bills, goods receipts and purchase returns (plan V5.1, V5.2, V5.4, V5.5). */
@RestController
@RequestMapping(ErpWebConfiguration.BASE + "/purchasing")
@RequiresFeature(ErpFeatures.PURCHASING)
@RequiresErpPermission(ErpPermissions.PURCHASING_VIEW)
public class PurchasingApi {

	private final SupplierService suppliers;
	private final PurchaseService purchases;
	private final CatalogService catalog;

	private final com.lylac.erp.purchasing.application.ExpiryReturnService expiryReturns;
	private final com.lylac.erp.purchasing.application.ItcReversalService itc;
	private final com.lylac.erp.purchasing.application.Gstr2bService gstr2b;

	public PurchasingApi(SupplierService suppliers, PurchaseService purchases, CatalogService catalog,
			com.lylac.erp.purchasing.application.ExpiryReturnService expiryReturns,
			com.lylac.erp.purchasing.application.ItcReversalService itc,
			com.lylac.erp.purchasing.application.Gstr2bService gstr2b) {
		this.itc = itc;
		this.gstr2b = gstr2b;
		this.expiryReturns = expiryReturns;
		this.suppliers = suppliers;
		this.purchases = purchases;
		this.catalog = catalog;
	}

	public record SupplierView(Long id, String name, String gstin, String gstType, String stateCode, String phone,
			String email, String address, String drugLicence, int paymentTermsDays, BigDecimal openingBalance,
			boolean active, BigDecimal balance) {
		static SupplierView of(Supplier s, BigDecimal balance) {
			return new SupplierView(s.getId(), s.getName(), s.getGstin(), s.getGstType(), s.getStateCode(), s.getPhone(),
					s.getEmail(), s.getAddress(), s.getDrugLicence(), s.getPaymentTermsDays(), s.getOpeningBalance(),
					s.isActive(), balance == null ? BigDecimal.ZERO : balance);
		}
	}

	/** {@code gstType} is REGULAR, COMPOSITION or UNREGISTERED; left out, a GSTIN means regular and none unregistered. */
	public record SupplierInput(String name, String gstin, String gstType, String stateCode, String phone, String email,
			String address, String drugLicence, Integer paymentTermsDays, BigDecimal openingBalance, Boolean active) {
		Supplier toSupplier() {
			Supplier s = new Supplier();
			s.setName(name);
			s.setGstin(gstin);
			s.setGstType(gstType);
			s.setStateCode(stateCode);
			s.setPhone(phone);
			s.setEmail(email);
			s.setAddress(address);
			s.setDrugLicence(drugLicence);
			s.setPaymentTermsDays(paymentTermsDays == null ? 30 : paymentTermsDays);
			s.setOpeningBalance(openingBalance);
			s.setActive(active == null || active);
			return s;
		}
	}

	public record TaxView(String hsnCode, String category, BigDecimal taxableValue, BigDecimal rate, BigDecimal cgst,
			BigDecimal sgst, BigDecimal igst, BigDecimal cess, BigDecimal total) {
		static TaxView of(TaxSnapshot t) {
			return t == null ? null : new TaxView(t.getHsnCode(), t.getCategory(), t.getTaxableValue(), t.getRate(),
					t.getCgst(), t.getSgst(), t.getIgst(), t.getCess(), t.total());
		}
	}

	public record LineView(Long id, int lineNo, Long productId, String productName, String batchNo, LocalDate mfgDate,
			LocalDate expiryDate, BigDecimal mrp, BigDecimal sellingPrice, int quantity, int freeQuantity, BigDecimal rate,
			BigDecimal discountPercent, BigDecimal unitCost, TaxView tax, Long batchId, int returnedQuantity,
			BigDecimal productGstRate, boolean rateDiffers, String baseUnit, List<ProductUnits.Pack> packs,
			String boughtUnit, Integer boughtFactor, BigDecimal boughtRate, BigDecimal boughtMrp) {
	}

	public record InvoiceView(Long id, String number, Long supplierId, String supplierName, String supplierInvoiceNo,
			LocalDate invoiceDate, LocalDate dueDate, String status, BigDecimal taxableTotal, BigDecimal taxTotal,
			BigDecimal roundOff, BigDecimal grandTotal, String notes, Long journalEntryId, Instant receivedAt,
			List<String> goodsReceipts, List<LineView> lines, String ownGstin, BigDecimal printedTotal,
			BigDecimal printedDifference, String itcStatus, LocalDate itcMonth, String itcBlockReason) {
	}

	public record ReturnView(Long id, String number, Long invoiceId, Long supplierId, LocalDate returnDate, String reason,
			String supplierCreditNote, BigDecimal total, Long journalEntryId, String ownGstin) {
		static ReturnView of(PurchaseReturn r) {
			return new ReturnView(r.getId(), r.getNumber(), r.getInvoiceId(), r.getSupplierId(), r.getReturnDate(),
					r.getReason(), r.getSupplierCreditNote(), r.getTotal(), r.getJournalEntryId(), r.getOwnGstin());
		}
	}

	// suppliers

	@GetMapping("/suppliers")
	@Transactional
	public List<SupplierView> suppliers(@RequestParam(required = false) String q,
			@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer count,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) String sort,
			@RequestParam(required = false) String direction, HttpServletResponse response) {
		Integer business = ErpContextHolder.current().businessId();
		Map<Long, BigDecimal> balances = suppliers.balances(business);
		// Lylac-One (ADR 0050): every supplier was returned; a page of 200 by default now, with the total header
		return ErpPaging.respond(suppliers.page(business, q, ErpPaging.Request.of(page, count, size, sort, direction)),
				response).stream().map(s -> SupplierView.of(s, balances.get(s.getId()))).toList();
	}

	@PostMapping("/suppliers")
	@RequiresErpPermission(ErpPermissions.SUPPLIERS_MANAGE)
	@Transactional
	public SupplierView addSupplier(@RequestBody SupplierInput in) {
		Supplier s = suppliers.create(in.toSupplier());
		return SupplierView.of(s, suppliers.balances(s.getBusinessId()).get(s.getId()));
	}

	@PutMapping("/suppliers/{id}")
	@RequiresErpPermission(ErpPermissions.SUPPLIERS_MANAGE)
	@Transactional
	public SupplierView updateSupplier(@PathVariable Long id, @RequestBody SupplierInput in) {
		Supplier s = suppliers.update(id, in.toSupplier());
		return SupplierView.of(s, suppliers.balances(s.getBusinessId()).get(s.getId()));
	}

	@GetMapping("/suppliers/{id}/statement")
	public LedgerService.Ledger statement(@PathVariable Long id) {
		return suppliers.statement(ErpContextHolder.current().businessId(), id);
	}

	// bills

	@GetMapping("/invoices")
	@Transactional(readOnly = true)
	public List<InvoiceView> invoices(@RequestParam(required = false) Long supplierId,
			@RequestParam(required = false) String status, @RequestParam(required = false) String q,
			@RequestParam(required = false) java.time.LocalDate from, @RequestParam(required = false) java.time.LocalDate to,
			@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer count,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) String sort,
			@RequestParam(required = false) String direction, HttpServletResponse response) {
		return ErpPaging.respond(purchases.page(supplierId, status, q, from, to,
				ErpPaging.Request.of(page, count, size, sort, direction)), response).stream().map(i -> view(i, false)).toList();
	}

	@GetMapping("/invoices/{id}")
	@Transactional(readOnly = true)
	public InvoiceView invoice(@PathVariable Long id) {
		return view(purchases.get(id), true);
	}

	@PostMapping("/invoices")
	@RequiresErpPermission(ErpPermissions.PURCHASING_MANAGE)
	@Transactional
	public InvoiceView createDraft(@RequestBody PurchaseService.InvoiceInput in) {
		return view(purchases.createDraft(in), true);
	}

	@PutMapping("/invoices/{id}")
	@RequiresErpPermission(ErpPermissions.PURCHASING_MANAGE)
	@Transactional
	public InvoiceView updateDraft(@PathVariable Long id, @RequestBody PurchaseService.InvoiceInput in) {
		return view(purchases.updateDraft(id, in), true);
	}

	/** Works a bill out without saving it: tax per line, totals and the gap to the printed total (GST fix plan B1, B3). */
	@PostMapping("/invoices/preview")
	@RequiresErpPermission(ErpPermissions.PURCHASING_MANAGE)
	@Transactional(readOnly = true)
	public InvoiceView preview(@RequestBody PurchaseService.InvoiceInput in) {
		return view(purchases.preview(in), true);
	}

	public record ItcChange(boolean blocked, String reason) {
	}

	/** Blocks a bill's input tax credit with a reason, or puts it back to pending (GST fix plan B4). */
	@PostMapping("/invoices/{id}/itc")
	@RequiresErpPermission(ErpPermissions.PURCHASING_MANAGE)
	@Transactional
	public InvoiceView itc(@PathVariable Long id, @RequestBody ItcChange change) {
		return view(purchases.setItc(id, change.blocked(), change.reason()), true);
	}

	/** Accepts the goods: stock goes up and the bill is posted. */
	@PostMapping("/invoices/{id}/receive")
	@RequiresErpPermission(ErpPermissions.PURCHASING_MANAGE)
	@Transactional
	public InvoiceView receive(@PathVariable Long id) {
		return view(purchases.receive(id), true);
	}

	@PostMapping("/invoices/{id}/cancel")
	@RequiresErpPermission(ErpPermissions.PURCHASING_MANAGE)
	@Transactional
	public InvoiceView cancel(@PathVariable Long id) {
		return view(purchases.cancel(id), true);
	}

	// returns

	@GetMapping("/returns")
	public List<ReturnView> returns(@RequestParam(required = false) Long supplierId,
			@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer count,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) String sort,
			@RequestParam(required = false) String direction, HttpServletResponse response) {
		return ErpPaging.respond(purchases.returnsPage(supplierId, ErpPaging.Request.of(page, count, size, sort, direction)),
				response).stream().map(ReturnView::of).toList();
	}

	@PostMapping("/returns")
	@RequiresErpPermission(ErpPermissions.PURCHASING_MANAGE)
	@Transactional
	public ReturnView returnGoods(@RequestBody PurchaseService.ReturnInput in) {
		return ReturnView.of(purchases.returnGoods(in));
	}

	private InvoiceView view(PurchaseInvoice i, boolean withLines) {
		ErpContext c = ErpContextHolder.current();
		Supplier s = suppliers.get(c.businessId(), i.getSupplierId());
		Map<Long, ProductUnits> units = !withLines ? Map.of()
				: catalog.unitsOf(c.businessId(), i.getLines().stream().map(PurchaseInvoiceLine::getProductId).toList());
		List<LineView> lines = !withLines ? List.of() : i.getLines().stream().map((PurchaseInvoiceLine l) -> new LineView(
				l.getId(), l.getLineNo(), l.getProductId(), catalog.product(c.businessId(), l.getProductId()).name(),
				l.getBatchNo(), l.getMfgDate(), l.getExpiryDate(), l.getMrp(), l.getSellingPrice(), l.getQuantity(),
				l.getFreeQuantity(), l.getRate(), l.getDiscountPercent(), l.getUnitCost(), TaxView.of(l.getTax()),
				l.getBatchId(), l.getReturnedQuantity(), l.getProductGstRate(),
				l.getProductGstRate() != null && l.getTax().getRate() != null
						&& l.getProductGstRate().compareTo(l.getTax().getRate()) != 0, l.getBaseUnit(),
				units.getOrDefault(l.getProductId(), ProductUnits.NONE).packs(), l.getBoughtUnit(), l.getBoughtFactor(),
				l.getBoughtRate(), l.getBoughtMrp())).toList();
		List<String> grns = !withLines || i.getId() == null ? List.of()
				: purchases.receiptsOf(i.getId()).stream().map(GoodsReceipt::getNumber).toList();
		return new InvoiceView(i.getId(), i.getNumber(), s.getId(), s.getName(), i.getSupplierInvoiceNo(),
				i.getInvoiceDate(), i.getDueDate(), i.getStatus(), i.getTaxableTotal(), i.getTaxTotal(), i.getRoundOff(),
				i.getGrandTotal(), i.getNotes(), i.getJournalEntryId(), i.getReceivedAt(), grns, lines, i.getOwnGstin(),
				i.getPrintedTotal(), PurchaseService.printedDifference(i), i.getItcStatus(), i.getItcMonth(),
				i.getItcBlockReason());
	}

	public record ExpiryLineView(Long productId, Long batchId, String batchNo, int quantity, BigDecimal unitCost,
			BigDecimal costValue) {
	}

	public record ExpiryReturnView(Long id, String number, Long supplierId, LocalDate returnDate, String note, String status,
			BigDecimal costValue, String creditNoteNo, LocalDate creditDate, BigDecimal creditTaxable, BigDecimal creditTax,
			Long journalEntryId, Long creditEntryId, List<ExpiryLineView> lines) {
		static ExpiryReturnView of(com.lylac.erp.purchasing.domain.ExpiryReturn r) {
			return new ExpiryReturnView(r.getId(), r.getNumber(), r.getSupplierId(), r.getReturnDate(), r.getNote(),
					r.getStatus(), r.getCostValue(), r.getCreditNoteNo(), r.getCreditDate(), r.getCreditTaxable(),
					r.getCreditTax(), r.getJournalEntryId(), r.getCreditEntryId(),
					r.getLines().stream().map(l -> new ExpiryLineView(l.getProductId(), l.getBatchId(), l.getBatchNo(),
							l.getQuantity(), l.getUnitCost(), l.getCostValue())).toList());
		}
	}

	@GetMapping("/expiry-returns")
	@Transactional(readOnly = true)
	public List<ExpiryReturnView> expiryReturns(@RequestParam(required = false) Integer page,
			@RequestParam(required = false) Integer count, @RequestParam(required = false) Integer size,
			@RequestParam(required = false) String direction, HttpServletResponse response) {
		return ErpPaging.respond(expiryReturns.page(ErpPaging.Request.of(page, count, size, null, direction)), response)
				.stream().map(ExpiryReturnView::of).toList();
	}

	@PostMapping("/expiry-returns")
	@RequiresErpPermission(ErpPermissions.PURCHASING_MANAGE)
	@Transactional
	public ExpiryReturnView sendExpired(@RequestBody com.lylac.erp.purchasing.application.ExpiryReturnService.ReturnInput in) {
		return ExpiryReturnView.of(expiryReturns.send(in));
	}

	@PostMapping("/expiry-returns/{id}/credit")
	@RequiresErpPermission(ErpPermissions.PURCHASING_MANAGE)
	@Transactional
	public ExpiryReturnView creditExpired(@PathVariable Long id,
			@RequestBody com.lylac.erp.purchasing.application.ExpiryReturnService.CreditInput in) {
		return ExpiryReturnView.of(expiryReturns.credit(id, in));
	}

	@PostMapping("/expiry-returns/{id}/reject")
	@RequiresErpPermission(ErpPermissions.PURCHASING_MANAGE)
	@Transactional
	public ExpiryReturnView rejectExpired(@PathVariable Long id,
			@RequestBody(required = false) Map<Long, com.lylac.erp.purchasing.application.ItcReversalService.OpeningItc> openingItc) {
		return ExpiryReturnView.of(expiryReturns.reject(id, openingItc == null ? Map.of() : openingItc));
	}

	public record ItcReversalView(Long id, String reason, String sourceType, Long sourceId, Long batchId, int units,
			String basis, LocalDate date, BigDecimal cgst, BigDecimal sgst, BigDecimal igst, BigDecimal cess, BigDecimal total,
			Long journalEntryId) {
	}

	/** Input tax credit reversed in the branch, newest first (GST fix plan E1, E2). */
	@GetMapping("/itc-reversals")
	@Transactional(readOnly = true)
	public List<ItcReversalView> itcReversals() {
		ErpContext c = ErpContextHolder.current();
		return itc.list(c.businessId(), c.branchId()).stream().map(r -> new ItcReversalView(r.getId(), r.getReason(),
				r.getSourceType(), r.getSourceId(), r.getBatchId(), r.getUnits(), r.getBasis(), r.getReversalDate(), r.getCgst(),
				r.getSgst(), r.getIgst(), r.getCess(), r.total(), r.getJournalEntryId())).toList();
	}

	// ---- GSTR-2B matching (GST fix plan phase 8) ----

	public record Gstr2bBill(Long id, String number, String supplierInvoiceNo, LocalDate invoiceDate, BigDecimal taxable,
			BigDecimal tax, String itcStatus) {
		static Gstr2bBill of(PurchaseInvoice b) {
			return b == null ? null : new Gstr2bBill(b.getId(), b.getNumber(), b.getSupplierInvoiceNo(), b.getInvoiceDate(),
					b.getTaxableTotal(), b.getTaxTotal(), b.getItcStatus());
		}
	}

	public record Gstr2bLineView(Long id, String supplierGstin, String supplierName, String invoiceNo, LocalDate invoiceDate,
			BigDecimal taxable, BigDecimal cgst, BigDecimal sgst, BigDecimal igst, BigDecimal cess, BigDecimal tax,
			boolean itcAvailable, String matchStatus, String note, Gstr2bBill bill) {
	}

	public record Gstr2bView(Long id, Long registrationId, LocalDate period, String fileName, int lineCount,
			Instant uploadedAt, Map<String, Long> counts, List<Gstr2bLineView> lines, List<Gstr2bBill> missing) {
		static Gstr2bView of(com.lylac.erp.purchasing.application.Gstr2bService.Matching m) {
			if (m == null) {
				return null;
			}
			Map<String, Long> counts = new java.util.LinkedHashMap<>();
			for (String s : List.of("MATCHED", "NEAR", "CONFIRMED", "REJECTED", "NOT_IN_BOOKS")) {
				counts.put(s, m.lines().stream().filter(l -> s.equals(l.getMatchStatus())).count());
			}
			counts.put("MISSING", (long) m.missing().size());
			return new Gstr2bView(m.file().getId(), m.file().getRegistrationId(), m.file().getPeriod(), m.file().getFileName(),
					m.file().getLineCount(), m.file().getCreatedAt(), counts,
					m.lines().stream().map(l -> new Gstr2bLineView(l.getId(), l.getSupplierGstin(), l.getSupplierName(),
							l.getInvoiceNo(), l.getInvoiceDate(), l.getTaxable(), l.getCgst(), l.getSgst(), l.getIgst(), l.getCess(),
							l.tax(), l.isItcAvailable(), l.getMatchStatus(), l.getNote(),
							Gstr2bBill.of(l.getPurchaseInvoiceId() == null ? null : m.bills().get(l.getPurchaseInvoiceId()))))
							.toList(),
					m.missing().stream().map(Gstr2bBill::of).toList());
		}
	}

	/** Uploads one GSTIN's GSTR-2B for a month (the portal's JSON, or a CSV) and matches it to the bills. */
	@PostMapping("/gstr2b")
	@RequiresErpPermission(ErpPermissions.PURCHASING_MANAGE)
	@Transactional
	public Gstr2bView uploadGstr2b(@RequestBody com.lylac.erp.purchasing.application.Gstr2bService.Upload upload) {
		return Gstr2bView.of(gstr2b.upload(upload));
	}

	/** The month's file, its matches, and the bills of the month it does not list; empty when none was uploaded. */
	@GetMapping("/gstr2b")
	@Transactional(readOnly = true)
	public Gstr2bView gstr2b(@RequestParam Long registrationId, @RequestParam String period) {
		return Gstr2bView.of(gstr2b.view(registrationId, period));
	}

	/** A person confirms a near match: the bill's credit is matched. */
	@PostMapping("/gstr2b/lines/{id}/confirm")
	@RequiresErpPermission(ErpPermissions.PURCHASING_MANAGE)
	@Transactional
	public Map<String, Object> confirmGstr2b(@PathVariable Long id) {
		var l = gstr2b.confirm(id);
		return Map.of("id", l.getId(), "matchStatus", l.getMatchStatus());
	}

	/** A person says a near match is another bill: the invoice is left without a bill. */
	@PostMapping("/gstr2b/lines/{id}/reject")
	@RequiresErpPermission(ErpPermissions.PURCHASING_MANAGE)
	@Transactional
	public Map<String, Object> rejectGstr2b(@PathVariable Long id) {
		var l = gstr2b.reject(id);
		return Map.of("id", l.getId(), "matchStatus", l.getMatchStatus());
	}
}
