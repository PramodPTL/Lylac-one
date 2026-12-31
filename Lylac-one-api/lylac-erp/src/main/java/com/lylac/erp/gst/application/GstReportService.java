package com.lylac.erp.gst.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.accounting.application.LedgerService;
import com.lylac.erp.accounting.domain.PostingRoles;
import com.lylac.erp.catalog.domain.UnitCode;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.gst.infrastructure.GstReportQuery;
import com.lylac.erp.gst.infrastructure.GstReportQuery.Scope;
import com.lylac.erp.gst.infrastructure.GstReportQuery.TaxLine;
import com.lylac.erp.organisation.application.GstRegistrationService;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.BusinessSettings;
import com.lylac.erp.organisation.domain.GstRegistration;
import com.lylac.erp.organisation.domain.GstScheme;

/**
 * GST reports for a period in the shape of the returns (plan V8.3, D17; GST fix plan phase 7): outward supplies split
 * as the GSTR-1 tables do (B2B, large inter-state B2C, other B2C net of their credit notes, credit notes, the HSN
 * summary split into B2B and B2C with unit codes, nil-rated, exempt and non-GST supplies, documents issued), inward
 * supplies with the input tax they carry and its status, input tax credit reversed, the tax payable after using credit
 * in the order the law sets, and a check against the GST accounts in the books.
 *
 * <p>A business with GST registrations reports one registration (GSTIN) at a time, and its figures are checked only
 * against the journal entries posted under that registration. The data can be exported as JSON, CSV or one Excel
 * workbook; nothing is filed anywhere.
 */
@Service
public class GstReportService {

	/** An inter-state invoice to an unregistered buyer above this value goes in B2C (large). */
	public static final BigDecimal B2CL_LIMIT = new BigDecimal("100000");

	/** Composition rate for a trader, on the turnover of taxable goods: half CGST, half SGST. */
	public static final BigDecimal COMPOSITION_RATE = new BigDecimal("1.00");

	public static final String B2B = "B2B";
	public static final String B2C = "B2C";

	public record Amounts(BigDecimal taxable, BigDecimal cgst, BigDecimal sgst, BigDecimal igst, BigDecimal cess) {
		static Amounts zero() {
			return new Amounts(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
		}

		Amounts plus(TaxLine l, int sign) {
			BigDecimal s = BigDecimal.valueOf(sign);
			return new Amounts(taxable.add(l.taxable().multiply(s)), cgst.add(l.cgst().multiply(s)),
					sgst.add(l.sgst().multiply(s)), igst.add(l.igst().multiply(s)), cess.add(l.cess().multiply(s)));
		}

		Amounts plus(Amounts o) {
			return new Amounts(taxable.add(o.taxable), cgst.add(o.cgst), sgst.add(o.sgst), igst.add(o.igst), cess.add(o.cess));
		}

		Amounts minus(Amounts o) {
			return new Amounts(taxable.subtract(o.taxable), cgst.subtract(o.cgst), sgst.subtract(o.sgst),
					igst.subtract(o.igst), cess.subtract(o.cess));
		}

		public BigDecimal tax() {
			return cgst.add(sgst).add(igst).add(cess);
		}
	}

	/**
	 * A document line grouped by rate, as the return tables list them. {@code kind} and {@code documentId} name the
	 * document behind the row (GST fix plan phase 8: every figure opens its bills); {@code status} is a purchase bill's
	 * input tax credit status.
	 */
	public record DocumentRow(String kind, Long documentId, String number, LocalDate date, String partyName,
			String partyGstin, String placeOfSupply, BigDecimal rate, String reference, String status, Amounts amounts) {
	}

	public record SummaryRow(String key, String placeOfSupply, BigDecimal rate, String supplyType, Amounts amounts) {
	}

	/**
	 * One HSN summary row: {@code supplyType} is B2B or B2C. Rows are kept apart by HSN, rate and unit (units plan,
	 * phase 6), so tablets and bottles under one HSN are not added together. {@code unit} is the base unit the line was
	 * sold in, {@code uqc} its GST unit code from {@code UnitCode}, to be confirmed by a CA ({@code uqcConfirmed} false).
	 * Lines with no recorded unit make their own row, with {@code unit} and {@code uqc} null and {@code needsReview}
	 * true: check it before filing.
	 */
	public record HsnRow(String supplyType, String hsnCode, String uqc, BigDecimal rate, int quantity, Amounts amounts,
			String unit, boolean uqcConfirmed, boolean needsReview) {
	}

	/** Nil-rated, exempt and non-GST supplies for one kind of supply, as the return's table 8 lists them. */
	public record NilRow(String supplyType, BigDecimal nil, BigDecimal exempt, BigDecimal nonGst) {
	}

	/** Documents issued in one number series (the return's table 13). Cancelled: numbers in the range not issued. */
	public record DocumentsIssued(String nature, String series, String fromNumber, String toNumber, long total,
			long cancelled, long issued) {
	}

	/** How one tax head's liability is paid: from each credit, in the legal order, and the rest in cash. */
	public record Utilisation(String head, BigDecimal liability, BigDecimal fromIgst, BigDecimal fromCgst,
			BigDecimal fromSgst, BigDecimal fromCess, BigDecimal cash) {
	}

	public record Check(String head, BigDecimal report, BigDecimal books, boolean matches) {
	}

	/**
	 * The return data. {@code inputTax} is the input tax in the books (all credit taken less debit notes, supplier
	 * credits and reversals); {@code itcUsable} what can be used now: {@code inputTax} less credit still pending the
	 * supplier's return ({@code itcPending}) and blocked credit ({@code itcBlocked}). {@code netPayable}: tax to pay in
	 * cash per head after using {@code itcUsable} as {@code utilisation} shows; {@code creditCarriedForward}: unused.
	 */
	public record GstReturnData(Long registrationId, String gstin, String scheme, String stateCode, LocalDate from,
			LocalDate to, String periodKind, Integer branchId, List<DocumentRow> b2b, List<DocumentRow> b2cl,
			List<SummaryRow> b2cs, List<DocumentRow> creditNotesRegistered, List<DocumentRow> creditNotesUnregistered,
			List<HsnRow> hsn, Map<String, BigDecimal> nilExemptNonGst, List<NilRow> nilTable,
			List<DocumentsIssued> documentsIssued, List<DocumentRow> inward, List<DocumentRow> debitNotes,
			List<DocumentRow> expenses, List<DocumentRow> supplierCredits, List<DocumentRow> itcReversals, Amounts outward,
			Amounts inputTax, Amounts itcReversed, Amounts itcPending, Amounts itcBlocked, Amounts itcUsable,
			List<Utilisation> utilisation, Amounts netPayable, Amounts creditCarriedForward, BigDecimal compositionTurnover,
			BigDecimal compositionTaxableTurnover, Amounts compositionTax, long unassignedDocuments, List<Check> booksCheck,
			boolean booksMatch) {
	}

	private final GstReportQuery query;
	private final OrganisationService organisation;
	private final GstRegistrationService registrations;
	private final LedgerService ledger;

	public GstReportService(GstReportQuery query, OrganisationService organisation, GstRegistrationService registrations,
			LedgerService ledger) {
		this.query = query;
		this.organisation = organisation;
		this.registrations = registrations;
		this.ledger = ledger;
	}

	/** The report of the whole business, or one branch: kept for a business with no GST registration. */
	@Transactional
	public GstReturnData report(Integer businessId, LocalDate from, LocalDate to, Integer branchId) {
		return report(businessId, from, to, branchId, null);
	}

	/**
	 * The report of one registration ({@code registrationId}; null: the business's home registration, or its only one)
	 * for a month or a quarter. A business with no registration, or a branch view ({@code branchId}), reports by
	 * business or branch as before.
	 */
	@Transactional
	public GstReturnData report(Integer businessId, LocalDate from, LocalDate to, Integer branchId, Long registrationId) {
		LocalDate t = to == null ? LocalDate.now() : to;
		LocalDate f = from == null ? t.withDayOfMonth(1) : from;
		if (f.isAfter(t) || f.plusYears(1).isBefore(t)) {
			throw ErpException.invalid("Choose a period of up to a year");
		}
		BusinessSettings s = organisation.requireSettings(businessId);
		boolean regular = s.getGstScheme() == GstScheme.REGULAR;
		GstRegistration reg = branchId != null ? null : chosen(businessId, s, registrationId).orElse(null);
		String periodKind = reg == null ? "RANGE" : periodKind(f, t);
		String home = reg == null ? s.getStateCode() : reg.getStateCode();
		Scope scope = new Scope(businessId, f, t, branchId, reg == null ? null : reg.getId());

		List<TaxLine> sales = new ArrayList<>(query.sales(scope));
		// R4: stock invoiced to another GSTIN of the business is an outward supply of this one
		sales.addAll(query.transfersOut(scope));
		List<TaxLine> notes = query.salesReturns(scope);

		Map<String, DocumentRow> b2b = new LinkedHashMap<>();
		Map<String, DocumentRow> b2cl = new LinkedHashMap<>();
		Map<String, SummaryRow> b2cs = new LinkedHashMap<>();
		Map<String, HsnRow> hsn = new LinkedHashMap<>();
		Map<String, BigDecimal> nil = new LinkedHashMap<>();
		nil.put("NIL", BigDecimal.ZERO);
		nil.put("EXEMPT", BigDecimal.ZERO);
		nil.put("NON_GST", BigDecimal.ZERO);
		Map<String, BigDecimal[]> nilTable = new LinkedHashMap<>();
		for (String k : List.of("INTER_REGISTERED", "INTRA_REGISTERED", "INTER_UNREGISTERED", "INTRA_UNREGISTERED")) {
			nilTable.put(k, new BigDecimal[] { BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO });
		}
		Amounts outward = Amounts.zero();
		for (TaxLine l : sales) {
			if (isNil(l)) {
				nil.merge(l.category(), l.taxable(), BigDecimal::add);
				nilRow(nilTable, l, home, 1);
				if (!"NON_GST".equals(l.category())) {
					hsn(hsn, l, 1);
				}
				continue;
			}
			outward = outward.plus(l, 1);
			hsn(hsn, l, 1);
			boolean inter = l.igst().signum() != 0;
			if (l.partyGstin() != null) {
				doc(b2b, l, 1);
			} else if (inter && isLarge(l)) {
				doc(b2cl, l, 1);
			} else {
				b2cs(b2cs, l, 1);
			}
		}
		Map<String, DocumentRow> cdnr = new LinkedHashMap<>();
		Map<String, DocumentRow> cdnur = new LinkedHashMap<>();
		for (TaxLine l : notes) {
			if (isNil(l)) {
				nil.merge(l.category(), l.taxable().negate(), BigDecimal::add);
				nilRow(nilTable, l, home, -1);
				if (!"NON_GST".equals(l.category())) {
					hsn(hsn, l, -1);
				}
				continue;
			}
			outward = outward.plus(l, -1);
			hsn(hsn, l, -1);
			if (l.partyGstin() != null) {
				doc(cdnr, l, 1);
			} else if (l.igst().signum() != 0 && isLarge(l)) {
				// G2: only a note against a large inter-state invoice is listed on its own
				doc(cdnur, l, 1);
			} else {
				// G2: a note against a small B2C sale reduces the B2C total
				b2cs(b2cs, l, -1);
			}
		}

		Amounts booked = Amounts.zero();
		Amounts pending = Amounts.zero();
		Amounts blocked = Amounts.zero();
		Map<String, DocumentRow> inward = new LinkedHashMap<>();
		List<TaxLine> purchases = new ArrayList<>(query.purchases(scope));
		// R4: stock received from another GSTIN of the business carries input tax credit, as a supplier's bill does
		purchases.addAll(query.transfersIn(scope));
		for (TaxLine l : purchases) {
			doc(inward, l, 1);
			if (regular) {
				booked = booked.plus(l, 1);
				if ("PENDING".equals(l.itcStatus()) || "MISMATCHED".equals(l.itcStatus())) {
					pending = pending.plus(l, 1);
				} else if ("BLOCKED".equals(l.itcStatus())) {
					blocked = blocked.plus(l, 1);
				}
			}
		}
		Map<String, DocumentRow> debit = new LinkedHashMap<>();
		for (TaxLine l : query.purchaseReturns(scope)) {
			doc(debit, l, 1);
			if (regular) {
				booked = booked.plus(l, -1);
			}
		}
		Map<String, DocumentRow> expenses = new LinkedHashMap<>();
		for (TaxLine l : query.expenses(scope)) {
			doc(expenses, l, 1);
			booked = booked.plus(l, 1);
		}
		Map<String, DocumentRow> credits = new LinkedHashMap<>();
		for (TaxLine raw : query.expiryCredits(scope)) {
			if (!regular || raw.partyGstin() == null) {
				continue;
			}
			TaxLine l = splitCredit(raw, home);
			doc(credits, l, 1);
			booked = booked.plus(l, -1);
		}
		Amounts reversed = Amounts.zero();
		Map<String, DocumentRow> reversals = new LinkedHashMap<>();
		for (TaxLine l : query.itcReversals(scope)) {
			doc(reversals, l, 1);
			// cess goes back with IGST, as it was posted
			reversed = reversed.plus(new Amounts(BigDecimal.ZERO, l.cgst(), l.sgst(), l.igst(), l.cess()));
		}
		booked = booked.minus(reversed);
		Amounts usable = booked.minus(pending).minus(blocked);

		Payment pay = pay(regular ? outward : Amounts.zero(), regular ? usable : Amounts.zero());

		BigDecimal turnover = null;
		BigDecimal taxableTurnover = null;
		Amounts compositionTax = null;
		if (s.getGstScheme() == GstScheme.COMPOSITION) {
			turnover = sum(sales).subtract(sum(notes));
			taxableTurnover = sales.stream().filter(l -> !isNil(l)).map(TaxLine::taxable).reduce(BigDecimal.ZERO, BigDecimal::add)
					.subtract(notes.stream().filter(l -> !isNil(l)).map(TaxLine::taxable).reduce(BigDecimal.ZERO, BigDecimal::add));
			BigDecimal tax = taxableTurnover.max(BigDecimal.ZERO).multiply(COMPOSITION_RATE)
					.divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
			BigDecimal half = tax.divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
			compositionTax = new Amounts(taxableTurnover, half, tax.subtract(half), BigDecimal.ZERO, BigDecimal.ZERO);
		}
		List<Check> checks = new ArrayList<>();
		Long r = scope.registrationId();
		checks.add(check("Output CGST", outward.cgst(), PostingRoles.OUTPUT_CGST, false, scope));
		checks.add(check("Output SGST", outward.sgst(), PostingRoles.OUTPUT_SGST, false, scope));
		checks.add(check("Output IGST and cess", outward.igst().add(outward.cess()), PostingRoles.OUTPUT_IGST, false, scope));
		checks.add(check("Input CGST", booked.cgst(), PostingRoles.INPUT_CGST, true, scope));
		checks.add(check("Input SGST", booked.sgst(), PostingRoles.INPUT_SGST, true, scope));
		checks.add(check("Input IGST and cess", booked.igst().add(booked.cess()), PostingRoles.INPUT_IGST, true, scope));
		long unassigned = r == null || registrations.list(businessId).isEmpty() ? 0 : query.unassigned(businessId, f, t);
		return new GstReturnData(r, reg == null ? s.getGstin() : reg.getGstin(), s.getGstScheme().name(), home, f, t,
				periodKind, branchId, list(b2b), list(b2cl), new ArrayList<>(b2cs.values()), list(cdnr), list(cdnur),
				new ArrayList<>(hsn.values()), nil, nilRows(nilTable), issued(query.issuedNumbers(scope)), list(inward),
				list(debit), list(expenses), list(credits), list(reversals), outward, booked, reversed, pending, blocked, usable,
				pay.rows(), pay.cash(), pay.left(), turnover, taxableTurnover, compositionTax, unassigned, checks,
				checks.stream().allMatch(Check::matches));
	}

	/** One section as CSV rows, for a spreadsheet or the offline utility. */
	public String csv(GstReturnData d, String section) {
		StringBuilder out = new StringBuilder();
		String name = section == null ? "" : section.toLowerCase(Locale.ROOT);
		switch (name) {
		case "b2b", "b2cl", "cdnr", "cdnur", "inward", "debit-notes", "expenses", "supplier-credits", "itc-reversals" -> {
			out.append(cells((Object[]) DOCUMENT_HEADERS));
			for (DocumentRow r : documents(d, name)) {
				out.append(cells(documentCells(r)));
			}
		}
		case "b2cs" -> {
			out.append(cells((Object[]) B2CS_HEADERS));
			for (SummaryRow r : d.b2cs()) {
				out.append(cells(b2csCells(r)));
			}
		}
		case "hsn", "hsn-b2b", "hsn-b2c" -> {
			out.append(cells((Object[]) HSN_HEADERS));
			for (HsnRow r : d.hsn()) {
				if (name.equals("hsn") || name.equals("hsn-" + r.supplyType().toLowerCase(Locale.ROOT))) {
					out.append(cells(hsnCells(r)));
				}
			}
		}
		case "nil" -> {
			out.append(cells((Object[]) NIL_HEADERS));
			for (NilRow r : d.nilTable()) {
				out.append(cells(r.supplyType(), r.nil(), r.exempt(), r.nonGst()));
			}
		}
		case "docs" -> {
			out.append(cells((Object[]) DOCS_HEADERS));
			for (DocumentsIssued r : d.documentsIssued()) {
				out.append(cells(docsCells(r)));
			}
		}
		default -> throw ErpException.invalid("Section is one of " + String.join(", ", SECTIONS));
		}
		return out.toString();
	}

	/** The CSV sections, in the order the workbook has them. */
	public static final List<String> SECTIONS = List.of("b2b", "b2cl", "b2cs", "cdnr", "cdnur", "hsn", "hsn-b2b", "hsn-b2c",
			"nil", "docs", "inward", "debit-notes", "expenses", "supplier-credits", "itc-reversals");

	static final String[] DOCUMENT_HEADERS = { "number", "date", "party", "gstin", "place_of_supply", "rate", "reference",
			"taxable", "cgst", "sgst", "igst", "cess" };
	static final String[] B2CS_HEADERS = { "place_of_supply", "rate", "supply_type", "taxable", "cgst", "sgst", "igst",
			"cess" };
	static final String[] HSN_HEADERS = { "supply_type", "hsn", "uqc", "rate", "quantity", "taxable", "cgst", "sgst",
			"igst", "cess", "unit", "uqc_confirmed", "needs_review" };
	static final String[] NIL_HEADERS = { "supply_type", "nil_rated", "exempt", "non_gst" };
	static final String[] DOCS_HEADERS = { "nature", "series", "from", "to", "total", "cancelled", "issued" };

	static List<DocumentRow> documents(GstReturnData d, String section) {
		return switch (section) {
		case "b2b" -> d.b2b();
		case "b2cl" -> d.b2cl();
		case "cdnr" -> d.creditNotesRegistered();
		case "cdnur" -> d.creditNotesUnregistered();
		case "inward" -> d.inward();
		case "debit-notes" -> d.debitNotes();
		case "expenses" -> d.expenses();
		case "itc-reversals" -> d.itcReversals();
		default -> d.supplierCredits();
		};
	}

	static Object[] documentCells(DocumentRow r) {
		return new Object[] { r.number(), r.date(), r.partyName(), r.partyGstin(), r.placeOfSupply(), r.rate(),
				r.reference(), r.amounts().taxable(), r.amounts().cgst(), r.amounts().sgst(), r.amounts().igst(),
				r.amounts().cess() };
	}

	static Object[] b2csCells(SummaryRow r) {
		return new Object[] { r.placeOfSupply(), r.rate(), r.supplyType(), r.amounts().taxable(), r.amounts().cgst(),
				r.amounts().sgst(), r.amounts().igst(), r.amounts().cess() };
	}

	static Object[] hsnCells(HsnRow r) {
		return new Object[] { r.supplyType(), r.hsnCode(), r.uqc(), r.rate(), r.quantity(), r.amounts().taxable(),
				r.amounts().cgst(), r.amounts().sgst(), r.amounts().igst(), r.amounts().cess(), r.unit(),
				r.uqcConfirmed() ? "yes" : "no", r.needsReview() ? "yes" : "no" };
	}

	static Object[] docsCells(DocumentsIssued r) {
		return new Object[] { r.nature(), r.series(), r.fromNumber(), r.toNumber(), r.total(), r.cancelled(), r.issued() };
	}

	/**
	 * The registration a report is for: the one asked for, else the home registration (the business's own state), else
	 * the only one. Empty when the business has none.
	 */
	private Optional<GstRegistration> chosen(Integer businessId, BusinessSettings s, Long registrationId) {
		if (registrationId != null) {
			return Optional.of(registrations.require(businessId, registrationId));
		}
		List<GstRegistration> all = registrations.list(businessId);
		return all.stream().filter(g -> g.getStateCode().equals(s.getStateCode())).findFirst()
				.or(() -> all.size() == 1 ? Optional.of(all.get(0)) : Optional.empty())
				.or(() -> all.isEmpty() ? Optional.empty() : Optional.of(all.get(0)));
	}

	/** A return covers a month or a quarter (April to June and so on); the current one may end today. */
	private static String periodKind(LocalDate f, LocalDate t) {
		if (f.getDayOfMonth() != 1) {
			throw ErpException.invalid("A return starts on the first day of a month");
		}
		LocalDate monthEnd = f.with(TemporalAdjusters.lastDayOfMonth());
		if (!t.isAfter(monthEnd)) {
			return "MONTH";
		}
		boolean quarterStart = (f.getMonthValue() - 1) % 3 == 0;
		LocalDate quarterEnd = f.plusMonths(2).with(TemporalAdjusters.lastDayOfMonth());
		if (quarterStart && !t.isAfter(quarterEnd)) {
			return "QUARTER";
		}
		throw ErpException.invalid("A return covers one month, or one quarter starting in January, April, July or October");
	}

	record Payment(List<Utilisation> rows, Amounts cash, Amounts left) {
	}

	/**
	 * G4: the tax payable after using input tax credit in the order the law sets (CGST Act section 49(5), rule 88A).
	 * IGST credit is used first, against IGST, then against CGST and SGST (where their own credit falls short first);
	 * only then CGST credit, against CGST and then IGST, and SGST credit, against SGST and then IGST. CGST credit is
	 * never used for SGST, nor SGST credit for CGST. Cess credit pays cess only. A head whose credit is below zero (more
	 * reversed than taken) adds to that head's tax.
	 */
	static Payment pay(Amounts outward, Amounts credit) {
		BigDecimal[] liab = { pos(outward.igst()), pos(outward.cgst()), pos(outward.sgst()), pos(outward.cess()) };
		BigDecimal[] cr = { credit.igst(), credit.cgst(), credit.sgst(), credit.cess() };
		for (int h = 0; h < 4; h++) {
			if (cr[h].signum() < 0) {
				liab[h] = liab[h].add(cr[h].negate());
				cr[h] = BigDecimal.ZERO;
			}
		}
		BigDecimal[] start = liab.clone();
		// used[head of liability][head of credit]
		BigDecimal[][] used = new BigDecimal[4][4];
		for (BigDecimal[] row : used) {
			java.util.Arrays.fill(row, BigDecimal.ZERO);
		}
		final int I = 0, C = 1, S = 2, X = 3;
		use(liab, cr, used, I, I);
		// IGST credit to the head whose own credit cannot cover it, then to what is left
		BigDecimal shortC = pos(liab[C].subtract(cr[C]));
		BigDecimal shortS = pos(liab[S].subtract(cr[S]));
		useUpTo(liab, cr, used, C, I, shortC);
		useUpTo(liab, cr, used, S, I, shortS);
		use(liab, cr, used, C, I);
		use(liab, cr, used, S, I);
		use(liab, cr, used, C, C);
		use(liab, cr, used, I, C);
		use(liab, cr, used, S, S);
		use(liab, cr, used, I, S);
		use(liab, cr, used, X, X);
		String[] heads = { "IGST", "CGST", "SGST", "CESS" };
		List<Utilisation> rows = new ArrayList<>();
		for (int h = 0; h < 4; h++) {
			rows.add(new Utilisation(heads[h], start[h], used[h][I], used[h][C], used[h][S], used[h][X], liab[h]));
		}
		return new Payment(rows, new Amounts(BigDecimal.ZERO, liab[C], liab[S], liab[I], liab[X]),
				new Amounts(BigDecimal.ZERO, cr[C], cr[S], cr[I], cr[X]));
	}

	private static void use(BigDecimal[] liab, BigDecimal[] cr, BigDecimal[][] used, int head, int from) {
		useUpTo(liab, cr, used, head, from, liab[head]);
	}

	private static void useUpTo(BigDecimal[] liab, BigDecimal[] cr, BigDecimal[][] used, int head, int from,
			BigDecimal most) {
		BigDecimal take = cr[from].min(liab[head]).min(most);
		if (take.signum() <= 0) {
			return;
		}
		liab[head] = liab[head].subtract(take);
		cr[from] = cr[from].subtract(take);
		used[head][from] = used[head][from].add(take);
	}

	private static BigDecimal pos(BigDecimal v) {
		return v.max(BigDecimal.ZERO);
	}

	private Check check(String head, BigDecimal report, String role, boolean debitSide, Scope s) {
		BigDecimal[] m = s.registrationId() != null
				? ledger.roleMovementOfRegistration(s.businessId(), role, s.from(), s.to(), s.registrationId())
				: ledger.roleMovement(s.businessId(), role, s.from(), s.to(), s.branchId());
		BigDecimal books = debitSide ? m[0].subtract(m[1]) : m[1].subtract(m[0]);
		return new Check(head, report, books, report.compareTo(books) == 0);
	}

	private static boolean isNil(TaxLine l) {
		return "NIL".equals(l.category()) || "EXEMPT".equals(l.category()) || "NON_GST".equals(l.category());
	}

	/** The invoice (or, for a credit note, the invoice it is against) is above the B2C (large) limit. */
	private static boolean isLarge(TaxLine l) {
		return l.originalTotal() != null && l.originalTotal().compareTo(B2CL_LIMIT) > 0;
	}

	private static BigDecimal sum(List<TaxLine> lines) {
		return lines.stream().map(TaxLine::taxable).reduce(BigDecimal.ZERO, BigDecimal::add);
	}

	private static void doc(Map<String, DocumentRow> into, TaxLine l, int sign) {
		String key = l.kind() + ":" + l.documentId() + ":" + l.rate();
		DocumentRow prev = into.get(key);
		into.put(key, new DocumentRow(l.kind(), l.documentId(), l.number(), l.date(), l.partyName(), l.partyGstin(),
				l.placeOfSupply(), l.rate(), l.reference(), l.itcStatus(), (prev == null ? Amounts.zero() : prev.amounts()).plus(l, sign)));
	}

	private static void b2cs(Map<String, SummaryRow> into, TaxLine l, int sign) {
		boolean inter = l.igst().signum() != 0;
		String key = l.placeOfSupply() + "|" + l.rate().stripTrailingZeros().toPlainString() + "|" + (inter ? "INTER" : "INTRA");
		SummaryRow prev = into.get(key);
		into.put(key, new SummaryRow(key, l.placeOfSupply(), l.rate(), inter ? "INTER" : "INTRA",
				(prev == null ? Amounts.zero() : prev.amounts()).plus(l, sign)));
	}

	private static void hsn(Map<String, HsnRow> into, TaxLine l, int sign) {
		String type = l.partyGstin() != null ? B2B : B2C;
		String unit = l.unit() == null || l.unit().isBlank() ? null : l.unit().trim().toUpperCase(Locale.ROOT);
		String uqc = uqc(unit, l.quantity());
		boolean review = unit == null && l.quantity() != 0;
		String key = type + "|" + (l.hsnCode() == null ? "-" : l.hsnCode()) + "|" + (unit == null ? uqc : unit) + "|"
				+ l.rate().stripTrailingZeros().toPlainString();
		HsnRow prev = into.get(key);
		into.put(key, new HsnRow(type, l.hsnCode(), uqc, l.rate(), (prev == null ? 0 : prev.quantity()) + sign * l.quantity(),
				(prev == null ? Amounts.zero() : prev.amounts()).plus(l, sign), unit, UnitCode.GST_CODES_CONFIRMED, review));
	}

	/**
	 * The GST unit quantity code of a base unit, from the one list in {@code UnitCode} (units plan, phase 6; ADR 0055),
	 * to be confirmed by a CA. A charge (no quantity) is NA; a line with no recorded unit has none and is marked for
	 * review.
	 */
	static String uqc(String unit, int quantity) {
		if (unit == null || unit.isBlank()) {
			return quantity == 0 ? "NA" : null;
		}
		return UnitCode.gstCodeOf(unit.trim().toUpperCase(Locale.ROOT));
	}


	private static void nilRow(Map<String, BigDecimal[]> into, TaxLine l, String home, int sign) {
		boolean inter = l.placeOfSupply() != null && home != null && !l.placeOfSupply().equals(home);
		String key = (inter ? "INTER" : "INTRA") + (l.partyGstin() != null ? "_REGISTERED" : "_UNREGISTERED");
		int col = switch (l.category()) {
		case "NIL" -> 0;
		case "EXEMPT" -> 1;
		default -> 2;
		};
		BigDecimal[] row = into.get(key);
		row[col] = row[col].add(l.taxable().multiply(BigDecimal.valueOf(sign)));
	}

	private static List<NilRow> nilRows(Map<String, BigDecimal[]> m) {
		return m.entrySet().stream().map(e -> new NilRow(e.getKey(), e.getValue()[0], e.getValue()[1], e.getValue()[2]))
				.toList();
	}

	/** G3: per number series, the first and last number, how many in that range, and how many were never issued. */
	static List<DocumentsIssued> issued(List<String[]> numbers) {
		Map<String, long[]> ranges = new TreeMap<>();
		Map<String, String[]> ends = new LinkedHashMap<>();
		for (String[] n : numbers) {
			String number = n[1];
			int split = number.length();
			while (split > 0 && Character.isDigit(number.charAt(split - 1))) {
				split--;
			}
			String series = number.substring(0, split);
			long seq = split == number.length() ? 0 : Long.parseLong(number.substring(split));
			String key = n[0] + "\u0000" + series;
			long[] r = ranges.computeIfAbsent(key, k -> new long[] { Long.MAX_VALUE, Long.MIN_VALUE, 0 });
			String[] e = ends.computeIfAbsent(key, k -> new String[2]);
			if (seq < r[0]) {
				r[0] = seq;
				e[0] = number;
			}
			if (seq > r[1]) {
				r[1] = seq;
				e[1] = number;
			}
			r[2]++;
		}
		List<DocumentsIssued> out = new ArrayList<>();
		for (Map.Entry<String, long[]> en : ranges.entrySet()) {
			String[] parts = en.getKey().split("\u0000", 2);
			long[] r = en.getValue();
			long total = Math.max(r[2], r[1] - r[0] + 1);
			String nature = switch (parts[0]) {
			case "INVOICE" -> "Invoices for outward supply";
			case "CHALLAN" -> "Delivery challans";
			default -> "Credit notes";
			};
			out.add(new DocumentsIssued(nature, parts[1], ends.get(en.getKey())[0], ends.get(en.getKey())[1], total,
					total - r[2], r[2]));
		}
		return out;
	}

	/** An expiry credit note's tax, split as it was posted: CGST and SGST within the state, IGST across states. */
	private static TaxLine splitCredit(TaxLine l, String home) {
		BigDecimal tax = l.cgst();
		boolean intra = l.placeOfSupply() == null || l.placeOfSupply().equals(home);
		BigDecimal half = tax.divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
		return new TaxLine(l.kind(), l.documentId(), l.number(), l.date(), l.partyName(), l.partyGstin(), l.placeOfSupply(),
				l.hsnCode(), l.rate(), l.category(), l.quantity(), l.taxable(), intra ? half : BigDecimal.ZERO,
				intra ? tax.subtract(half) : BigDecimal.ZERO, intra ? BigDecimal.ZERO : tax, BigDecimal.ZERO, l.reference(),
				null, null, null);
	}

	private static List<DocumentRow> list(Map<String, DocumentRow> m) {
		return new ArrayList<>(m.values());
	}

	static String cells(Object... values) {
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < values.length; i++) {
			if (i > 0) {
				b.append(',');
			}
			String v = values[i] == null ? "" : String.valueOf(values[i]);
			// a cell starting with = + - @ could run as a formula in a spreadsheet
			if (!v.isEmpty() && "=+-@".indexOf(v.charAt(0)) >= 0 && !v.matches("-?[0-9.]+")) {
				v = "'" + v;
			}
			if (v.contains(",") || v.contains("\"") || v.contains("\n")) {
				v = "\"" + v.replace("\"", "\"\"") + "\"";
			}
			b.append(v);
		}
		return b.append('\n').toString();
	}
}
