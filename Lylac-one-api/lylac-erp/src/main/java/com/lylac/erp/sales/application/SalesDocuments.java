package com.lylac.erp.sales.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.catalog.application.CatalogService;
import com.lylac.erp.documents.application.DocumentContent;
import com.lylac.erp.documents.application.DocumentContent.Field;
import com.lylac.erp.documents.application.DocumentService;
import com.lylac.erp.documents.domain.ErpDocument;
import com.lylac.erp.gst.domain.TaxSnapshot;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.Branch;
import com.lylac.erp.organisation.domain.BusinessSettings;
import com.lylac.erp.organisation.domain.GstScheme;
import com.lylac.erp.gst.domain.GstStates;
import com.lylac.erp.sales.domain.CustomerAccount;
import com.lylac.erp.sales.domain.SalesInvoice;
import com.lylac.erp.sales.domain.SalesInvoiceCharge;
import com.lylac.erp.sales.domain.SalesInvoiceLine;
import com.lylac.erp.sales.domain.SalesReturnCharge;
import com.lylac.erp.sales.domain.SalesPayment;
import com.lylac.erp.sales.domain.SalesReturn;
import com.lylac.erp.sales.domain.SalesReturnLine;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.user.UserService;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.user.User;

/**
 * What a sales invoice and a credit note print (V6.2, V9.4). The same content is printed live and
 * frozen as a document when the invoice or credit note is issued.
 */
@Component
public class SalesDocuments {

	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd MMM yyyy");
	static final String INVOICE_SOURCE = "SALES_INVOICE";
	static final String RETURN_SOURCE = "SALES_RETURN";

	private final CustomerService customers;
	private final OrganisationService organisation;
	private final DocumentService documents;
	private final CatalogService catalog;
	private final MerchantStoreService stores;
	private final UserService users;
	private final Environment environment;

	public SalesDocuments(CustomerService customers, OrganisationService organisation, DocumentService documents,
			CatalogService catalog, MerchantStoreService stores, UserService users, Environment environment) {
		this.environment = environment;
		this.catalog = catalog;
		this.stores = stores;
		this.users = users;
		this.customers = customers;
		this.organisation = organisation;
		this.documents = documents;
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public ErpDocument issueInvoice(SalesInvoice inv) {
		CustomerAccount customer = customers.get(inv.getBusinessId(), inv.getCustomerAccountId());
		return documents.issue(new DocumentService.Issue(ErpDocument.SALES_INVOICE, INVOICE_SOURCE, inv.getId(),
				inv.getBranchId(), inv.getNumber(), inv.getInvoiceDate(), customer.getName(), inv.getGrandTotal(),
				invoice(inv)));
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public ErpDocument issueCreditNote(SalesReturn r, SalesInvoice inv) {
		CustomerAccount customer = customers.get(r.getBusinessId(), r.getCustomerAccountId());
		return documents.issue(new DocumentService.Issue(ErpDocument.CREDIT_NOTE, RETURN_SOURCE, r.getId(),
				r.getBranchId(), r.getNumber(), r.getReturnDate(), customer.getName(), r.getTotal(), creditNote(r, inv)));
	}

	public DocumentContent invoice(SalesInvoice inv) {
		BusinessSettings s = organisation.requireSettings(inv.getBusinessId());
		Branch branch = organisation.branch(inv.getBusinessId(), inv.getBranchId());
		CustomerAccount customer = customers.get(inv.getBusinessId(), inv.getCustomerAccountId());
		String gstin = printedGstin(inv.getOwnGstin(), s);
		List<Field> header = new ArrayList<>();
		header.add(Field.of("Invoice", inv.getNumber()));
		header.add(Field.of("Date", inv.getInvoiceDate().format(DAY)));
		if (inv.getOrderId() != null) {
			header.add(Field.of("Online order", String.valueOf(inv.getOrderId())));
		}
		header.add(Field.of("Customer", customer.getName()
				+ (customer.getGstin() != null ? "  GSTIN " + customer.getGstin() : "")));
		header.add(Field.of("Place of supply", inv.getPlaceOfSupply() == null ? "-"
				: inv.getPlaceOfSupply() + " " + GstStates.nameOf(inv.getPlaceOfSupply())));
		if (inv.getPrescriberName() != null) {
			header.add(Field.of("Prescribed by", inv.getPrescriberName()
					+ (inv.getPrescriberRegistration() == null ? "" : " (Reg. " + inv.getPrescriberRegistration() + ")")
					+ " for " + (inv.getPatientName() == null ? "-" : inv.getPatientName())));
		}
		List<List<String>> rows = new ArrayList<>();
		List<TaxSnapshot> taxes = new ArrayList<>();
		for (SalesInvoiceLine l : inv.getLines()) {
			taxes.add(l.getTax());
			rows.add(List.of(String.valueOf(l.getLineNo()),
					l.getProductName() + (l.getDrugSchedule() == null ? "" : " (Sch. " + l.getDrugSchedule() + ")"),
					l.getTax().getHsnCode() == null ? "-" : l.getTax().getHsnCode(), l.getBatchNo(),
					l.getExpiryDate() == null ? "-" : l.getExpiryDate().format(DateTimeFormatter.ofPattern("MM/yy")),
					l.quantityText(), money(l.unitMrp()),
					l.getDiscountAmount() != null && l.getDiscountAmount().signum() > 0 ? money(l.getDiscountAmount())
							: pct(l.getDiscountPercent()),
					money(l.getTax().getTaxableValue()), money(l.getTax().tax()) + " @" + pct(l.getTax().getRate()),
					money(l.getTax().total())));
		}
		for (SalesInvoiceCharge ch : inv.getCharges()) {
			taxes.add(ch.getTax());
			rows.add(List.of(String.valueOf(inv.getLines().size() + ch.getLineNo()), "Delivery charge",
					ch.getTax().getHsnCode() == null ? "-" : ch.getTax().getHsnCode(), "-", "-", "1", money(ch.getAmount()), "-",
					money(ch.getTax().getTaxableValue()), money(ch.getTax().tax()) + " @" + pct(ch.getTax().getRate()),
					money(ch.getTax().total())));
		}
		List<Field> totals = new ArrayList<>();
		totals.add(Field.of("Taxable value", money(inv.getTaxableTotal())));
		taxLines(totals, taxes);
		if (inv.getDiscountTotal().signum() != 0) {
			totals.add(Field.of("Discount given (included above)", money(inv.getDiscountTotal())));
		}
		totals.add(Field.of("Round off", money(inv.getRoundOff())));
		totals.add(new Field("Total (Rs.)", money(inv.getGrandTotal()), true));
		StringBuilder paid = new StringBuilder();
		for (SalesPayment p : inv.getPayments()) {
			paid.append(paid.length() == 0 ? "Paid: " : ", ").append(p.getMethod()).append(' ').append(money(p.getAmount()));
		}
		if (inv.getCreditAmount().signum() > 0) {
			paid.append(paid.length() == 0 ? "" : ". ").append("Amount due: ").append(money(inv.getCreditAmount()));
		}
		List<String> notes = new ArrayList<>();
		notes.add(paid.toString());
		if (s.getGstScheme() == GstScheme.COMPOSITION) {
			notes.add(COMPOSITION_WORDING);
		}
		notes.add("Computer-generated invoice. Medicines once sold are returned only as the pharmacy's policy allows.");
		String title = title(s, gstin, onlyNilOrExempt(inv));
		return new DocumentContent(seller(s, branch), sellerLines(branch, gstin), title, header,
				List.of("#", "Item", "HSN", "Batch", "Expiry", "Qty", "MRP", "Disc %", "Taxable", "GST", "Amount"),
				List.of(0.6f, 3.6f, 1.4f, 1.5f, 1.1f, 1.3f, 1.2f, 1.1f, 1.4f, 1.5f, 1.6f), 5, List.of(1, 5, 10), rows, totals,
				notes, bill(inv, s, branch, customer, gstin, "TAX INVOICE".equals(title)));
	}

	/** What the customer's bill says, on A4 and on the 80 mm roll; the fields above are what the other documents have. */
	private DocumentContent.Bill bill(SalesInvoice inv, BusinessSettings s, Branch branch, CustomerAccount customer,
			String gstin, boolean taxed) {
		MerchantStore store = stores.getById(branch.getStoreId());
		String town = join(" - ", store.getStorecity(), store.getStorepostalcode());
		String logo = store.getStoreLogo() == null || store.getStoreLogo().isBlank() ? null
				: store.getCode() + "/" + store.getStoreLogo();
		List<String> terms = new ArrayList<>();
		if (taxed) {
			terms.add("We are registered under GST and liable to pay tax.");
		}
		if (s.getGstScheme() == GstScheme.COMPOSITION) {
			terms.add(COMPOSITION_WORDING);
		}
		terms.add("Medicines once sold are returned only as the pharmacy's policy allows.");
		return SalesBill.of(inv,
				new SalesBill.Store(branch.getName(), s.getLegalName(), join(", ", store.getStoreaddress(), town),
						store.getStorephone(), logo, store.getDrugLicenseNumber(), store.getFssaiNumber(),
						SalesBill.reorderUrl(environment.getProperty("lylac.storefront.url"), store.getStoreSlug())),
				gstin, taxed,
				new SalesBill.People(customer.getName(), customer.getGstin(), inv.getPlaceOfSupply() == null ? null
						: inv.getPlaceOfSupply() + " " + GstStates.nameOf(inv.getPlaceOfSupply()), billedBy(inv)),
				catalog.billLabels(inv.getBusinessId(), inv.getBranchId(),
						inv.getLines().stream().map(SalesInvoiceLine::getProductId).distinct().toList()),
				terms);
	}

	/** The name of who made the bill; null for an online order, and for an account without a name. */
	private String billedBy(SalesInvoice inv) {
		User u = inv.getIssuedBy() == null ? null : users.getById(inv.getIssuedBy());
		String name = u == null ? "" : join(" ", u.getFirstName(), u.getLastName());
		return name.isEmpty() ? null : name;
	}

	private static String join(String by, String... parts) {
		return java.util.Arrays.stream(parts).filter(p -> p != null && !p.isBlank()).map(String::trim)
				.collect(java.util.stream.Collectors.joining(by));
	}

	public DocumentContent creditNote(SalesReturn r, SalesInvoice inv) {
		BusinessSettings s = organisation.requireSettings(r.getBusinessId());
		Branch branch = organisation.branch(r.getBusinessId(), r.getBranchId());
		CustomerAccount customer = customers.get(r.getBusinessId(), r.getCustomerAccountId());
		String gstin = printedGstin(r.getOwnGstin() != null ? r.getOwnGstin() : inv.getOwnGstin(), s);
		Map<Long, SalesInvoiceLine> byId = new HashMap<>();
		inv.getLines().forEach(l -> byId.put(l.getId(), l));
		List<List<String>> rows = new ArrayList<>();
		List<TaxSnapshot> taxes = new ArrayList<>();
		BigDecimal taxable = BigDecimal.ZERO;
		int n = 0;
		for (SalesReturnLine l : r.getLines()) {
			SalesInvoiceLine il = byId.get(l.getInvoiceLineId());
			taxes.add(l.getTax());
			taxable = taxable.add(l.getTax().getTaxableValue());
			rows.add(List.of(String.valueOf(++n), il == null ? "-" : il.getProductName(),
					l.getTax().getHsnCode() == null ? "-" : l.getTax().getHsnCode(), il == null ? "-" : il.getBatchNo(),
					il == null ? String.valueOf(l.getQuantity()) : il.quantityText(l.getQuantity()),
					money(l.getTax().getTaxableValue()),
					money(l.getTax().tax()) + " @" + pct(l.getTax().getRate()), money(l.getTax().total())));
		}
		for (SalesReturnCharge ch : r.getCharges()) {
			taxes.add(ch.getTax());
			taxable = taxable.add(ch.getTax().getTaxableValue());
			rows.add(List.of(String.valueOf(++n), "Delivery charge", ch.getTax().getHsnCode() == null ? "-"
					: ch.getTax().getHsnCode(), "-", "1", money(ch.getTax().getTaxableValue()),
					money(ch.getTax().tax()) + " @" + pct(ch.getTax().getRate()), money(ch.getTax().total())));
		}
		List<Field> totals = new ArrayList<>();
		totals.add(Field.of("Taxable value", money(taxable)));
		taxLines(totals, taxes);
		totals.add(new Field("Credit (Rs.)", money(r.getTotal()), true));
		return new DocumentContent(seller(s, branch), sellerLines(branch, gstin), "CREDIT NOTE",
				List.of(Field.of("Credit note", r.getNumber()), Field.of("Date", r.getReturnDate().format(DAY)),
						Field.of("Against invoice", inv.getNumber() + " of " + inv.getInvoiceDate().format(DAY)),
						Field.of("Customer", customer.getName()
								+ (customer.getGstin() != null ? "  GSTIN " + customer.getGstin() : "")),
						Field.of("Reason", r.getReason() == null ? "-" : r.getReason()),
						Field.of("Refund", r.getRefundMethod())),
				List.of("#", "Item", "HSN", "Batch", "Qty", "Taxable", "GST", "Amount"),
				List.of(0.6f, 3.6f, 1.4f, 1.5f, 1.2f, 1.4f, 1.5f, 1.6f), 4, List.of(1, 4, 7), rows, totals,
				List.of("Computer-generated credit note."));
	}

	/**
	 * What a composition dealer's bill of supply must say (GST fix plan S2). The wording is the one the
	 * composition rules give; the plan lists it for the chartered accountant to confirm.
	 */
	static final String COMPOSITION_WORDING = "Composition taxable person, not eligible to collect tax on supplies.";

	/**
	 * The document's title from the GST scheme (GST fix plan S2): a regular dealer with a GSTIN issues a tax
	 * invoice; a composition dealer issues a bill of supply; a business with no GSTIN, as before, a bill of supply.
	 */
	static String title(BusinessSettings s) {
		return title(s, s.getGstin());
	}

	/** The title for a document printed with this GSTIN (the one it was issued under, phase 3). */
	static String title(BusinessSettings s, String gstin) {
		return title(s, gstin, false);
	}

	/** A sale of only nil-rated or exempt goods is a bill of supply, not a tax invoice (GST fix plan, phase 5). */
	static String title(BusinessSettings s, String gstin, boolean onlyNilOrExempt) {
		boolean registered = gstin != null && !gstin.isBlank();
		return registered && s.getGstScheme() == GstScheme.REGULAR && !onlyNilOrExempt ? "TAX INVOICE" : "BILL OF SUPPLY";
	}

	/** True when every line and charge of the invoice is nil-rated or exempt. */
	static boolean onlyNilOrExempt(SalesInvoice inv) {
		java.util.function.Predicate<TaxSnapshot> free = t -> "NIL".equals(t.getCategory())
				|| "EXEMPT".equals(t.getCategory());
		return !inv.getLines().isEmpty() && inv.getLines().stream().map(SalesInvoiceLine::getTax).allMatch(free)
				&& inv.getCharges().stream().map(SalesInvoiceCharge::getTax).allMatch(free);
	}

	/**
	 * The GSTIN printed on a document: the one it was issued under (GST fix plan phase 3, R2). A document issued
	 * before registrations existed has none stored and keeps printing the business's GSTIN, as it did.
	 */
	static String printedGstin(String issuedUnder, BusinessSettings s) {
		return issuedUnder != null ? issuedUnder : s.getGstin();
	}

	private static String seller(BusinessSettings s, Branch branch) {
		return s.getLegalName() == null ? branch.getName() : s.getLegalName();
	}

	private static List<String> sellerLines(Branch branch, String gstin) {
		return List.of(branch.getName() + (gstin != null && !gstin.isBlank() ? "  |  GSTIN " + gstin : ""));
	}

	private static void taxLines(List<Field> totals, List<TaxSnapshot> taxes) {
		BigDecimal cgst = BigDecimal.ZERO, sgst = BigDecimal.ZERO, igst = BigDecimal.ZERO, cess = BigDecimal.ZERO;
		for (TaxSnapshot t : taxes) {
			cgst = cgst.add(t.getCgst());
			sgst = sgst.add(t.getSgst());
			igst = igst.add(t.getIgst());
			cess = cess.add(t.getCess());
		}
		if (igst.signum() != 0) {
			totals.add(Field.of("IGST", money(igst)));
		} else {
			totals.add(Field.of("CGST", money(cgst)));
			totals.add(Field.of("SGST", money(sgst)));
		}
		if (cess.signum() != 0) {
			totals.add(Field.of("Cess", money(cess)));
		}
	}

	static String money(BigDecimal v) {
		return v == null ? "0.00" : v.setScale(2, RoundingMode.HALF_UP).toPlainString();
	}

	private static String pct(BigDecimal v) {
		return v == null ? "0%" : v.stripTrailingZeros().toPlainString() + "%";
	}
}
