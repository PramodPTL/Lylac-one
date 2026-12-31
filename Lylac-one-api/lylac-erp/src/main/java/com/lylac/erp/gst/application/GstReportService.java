package com.lylac.erp.gst.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.accounting.application.LedgerService;
import com.lylac.erp.accounting.domain.PostingRoles;
import com.lylac.erp.catalog.domain.UnitCode;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.gst.infrastructure.GstReportQuery;
import com.lylac.erp.gst.infrastructure.GstReportQuery.TaxLine;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.BusinessSettings;
import com.lylac.erp.organisation.domain.GstScheme;

/**
 * GST reports for a period in the shape of the returns (plan V8.3, D17): outward supplies split as the
 * GSTR-1 tables do (B2B, large inter-state B2C, other B2C, credit notes, HSN summary, nil-rated and
 * exempt), inward supplies with the input tax they carry, a 3B-style summary, and a check against the
 * GST accounts in the books. The data can be exported as JSON or CSV; nothing is filed anywhere.
 */
@Service
public class GstReportService {

	/** An inter-state invoice to an unregistered buyer above this value goes in B2C (large). */
	public static final BigDecimal B2CL_LIMIT = new BigDecimal("100000");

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

	/** A document line grouped by rate, as the return tables list them. */
	public record DocumentRow(String number, LocalDate date, String partyName, String partyGstin, String placeOfSupply,
			BigDecimal rate, String reference, Amounts amounts) {
	}

	public record SummaryRow(String key, String placeOfSupply, BigDecimal rate, String supplyType, Amounts amounts) {
	}

	/**
	 * One row of the HSN summary: an HSN code, a rate and a unit (units plan, phase 6), so tablets and bottles under
	 * one HSN are not added together. {@code uqc} is the GST unit code of {@code unit}; the codes are to be confirmed by
	 * a CA ({@code uqcConfirmed} false). A row of lines with no recorded unit has {@code unit} and {@code uqc} null and
	 * {@code needsReview} true: check it before filing.
	 */
	public record HsnRow(String hsnCode, BigDecimal rate, String unit, String uqc, boolean uqcConfirmed,
			boolean needsReview, int quantity, Amounts amounts) {
	}

	public record Check(String head, BigDecimal report, BigDecimal books, boolean matches) {
	}

	public record GstReturnData(String gstin, String scheme, String stateCode, LocalDate from, LocalDate to, Integer branchId,
			List<DocumentRow> b2b, List<DocumentRow> b2cl, List<SummaryRow> b2cs, List<DocumentRow> creditNotesRegistered,
			List<DocumentRow> creditNotesUnregistered, List<HsnRow> hsn, Map<String, BigDecimal> nilExemptNonGst,
			List<DocumentRow> inward, List<DocumentRow> debitNotes, List<DocumentRow> expenses,
			List<DocumentRow> supplierCredits, Amounts outward, Amounts inputTax, Amounts netPayable,
			BigDecimal compositionTurnover, List<Check> booksCheck, boolean booksMatch) {
	}

	private final GstReportQuery query;
	private final OrganisationService organisation;
	private final LedgerService ledger;

	public GstReportService(GstReportQuery query, OrganisationService organisation, LedgerService ledger) {
		this.query = query;
		this.organisation = organisation;
		this.ledger = ledger;
	}

	@Transactional
	public GstReturnData report(Integer businessId, LocalDate from, LocalDate to, Integer branchId) {
		LocalDate t = to == null ? LocalDate.now() : to;
		LocalDate f = from == null ? t.withDayOfMonth(1) : from;
		if (f.isAfter(t) || f.plusYears(1).isBefore(t)) {
			throw ErpException.invalid("Choose a period of up to a year");
		}
		BusinessSettings s = organisation.requireSettings(businessId);
		boolean regular = s.getGstScheme() == GstScheme.REGULAR;
		String home = s.getStateCode();

		List<TaxLine> sales = query.sales(businessId, f, t, branchId);
		List<TaxLine> notes = query.salesReturns(businessId, f, t, branchId);

		Map<String, DocumentRow> b2b = new LinkedHashMap<>();
		Map<String, DocumentRow> b2cl = new LinkedHashMap<>();
		Map<String, SummaryRow> b2cs = new LinkedHashMap<>();
		Map<String, HsnRow> hsn = new LinkedHashMap<>();
		Map<String, BigDecimal> nil = new LinkedHashMap<>();
		nil.put("NIL", BigDecimal.ZERO);
		nil.put("EXEMPT", BigDecimal.ZERO);
		nil.put("NON_GST", BigDecimal.ZERO);
		Amounts outward = Amounts.zero();
		for (TaxLine l : sales) {
			if (isNil(l)) {
				nil.merge(l.category(), l.taxable(), BigDecimal::add);
				continue;
			}
			outward = outward.plus(l, 1);
			hsn(hsn, l, 1);
			boolean inter = l.igst().signum() != 0;
			if (l.partyGstin() != null) {
				doc(b2b, l, 1);
			} else if (inter && new BigDecimal(l.reference()).compareTo(B2CL_LIMIT) > 0) {
				doc(b2cl, l, 1);
			} else {
				String key = l.placeOfSupply() + "|" + l.rate() + "|" + (inter ? "INTER" : "INTRA");
				SummaryRow prev = b2cs.get(key);
				b2cs.put(key, new SummaryRow(key, l.placeOfSupply(), l.rate(), inter ? "INTER" : "INTRA",
						(prev == null ? Amounts.zero() : prev.amounts()).plus(l, 1)));
			}
		}
		Map<String, DocumentRow> cdnr = new LinkedHashMap<>();
		Map<String, DocumentRow> cdnur = new LinkedHashMap<>();
		for (TaxLine l : notes) {
			if (isNil(l)) {
				nil.merge(l.category(), l.taxable().negate(), BigDecimal::add);
				continue;
			}
			outward = outward.plus(l, -1);
			hsn(hsn, l, -1);
			doc(l.partyGstin() != null ? cdnr : cdnur, l, 1);
		}

		Amounts input = Amounts.zero();
		Map<String, DocumentRow> inward = new LinkedHashMap<>();
		for (TaxLine l : query.purchases(businessId, f, t, branchId)) {
			doc(inward, l, 1);
			if (regular) {
				input = input.plus(l, 1);
			}
		}
		Map<String, DocumentRow> debit = new LinkedHashMap<>();
		for (TaxLine l : query.purchaseReturns(businessId, f, t, branchId)) {
			doc(debit, l, 1);
			if (regular) {
				input = input.plus(l, -1);
			}
		}
		Map<String, DocumentRow> expenses = new LinkedHashMap<>();
		for (TaxLine l : query.expenses(businessId, f, t, branchId)) {
			doc(expenses, l, 1);
			input = input.plus(l, 1);
		}
		Map<String, DocumentRow> credits = new LinkedHashMap<>();
		for (TaxLine raw : query.expiryCredits(businessId, f, t, branchId)) {
			if (!regular || raw.partyGstin() == null) {
				continue;
			}
			TaxLine l = splitCredit(raw, home);
			doc(credits, l, 1);
			input = input.plus(l, -1);
		}

		Amounts payable = outward.minus(input);
		BigDecimal turnover = s.getGstScheme() == GstScheme.COMPOSITION
				? sales.stream().map(TaxLine::taxable).reduce(BigDecimal.ZERO, BigDecimal::add)
						.subtract(notes.stream().map(TaxLine::taxable).reduce(BigDecimal.ZERO, BigDecimal::add))
				: null;
		List<Check> checks = new ArrayList<>();
		checks.add(check("Output CGST", outward.cgst(), PostingRoles.OUTPUT_CGST, false, businessId, f, t, branchId));
		checks.add(check("Output SGST", outward.sgst(), PostingRoles.OUTPUT_SGST, false, businessId, f, t, branchId));
		checks.add(check("Output IGST and cess", outward.igst().add(outward.cess()), PostingRoles.OUTPUT_IGST, false, businessId,
				f, t, branchId));
		checks.add(check("Input CGST", input.cgst(), PostingRoles.INPUT_CGST, true, businessId, f, t, branchId));
		checks.add(check("Input SGST", input.sgst(), PostingRoles.INPUT_SGST, true, businessId, f, t, branchId));
		checks.add(check("Input IGST and cess", input.igst().add(input.cess()), PostingRoles.INPUT_IGST, true, businessId, f, t,
				branchId));
		return new GstReturnData(s.getGstin(), s.getGstScheme().name(), home, f, t, branchId, list(b2b), list(b2cl),
				new ArrayList<>(b2cs.values()), list(cdnr), list(cdnur), new ArrayList<>(hsn.values()), nil, list(inward),
				list(debit), list(expenses), list(credits), outward, input, payable, turnover, checks,
				checks.stream().allMatch(Check::matches));
	}

	/** One section as CSV rows, for a spreadsheet or the offline utility. */
	public String csv(GstReturnData d, String section) {
		StringBuilder out = new StringBuilder();
		switch (section == null ? "" : section.toLowerCase()) {
		case "b2b", "b2cl", "cdnr", "cdnur", "inward", "debit-notes", "expenses", "supplier-credits" -> {
			out.append("number,date,party,gstin,place_of_supply,rate,reference,taxable,cgst,sgst,igst,cess\n");
			List<DocumentRow> rows = switch (section.toLowerCase()) {
			case "b2b" -> d.b2b();
			case "b2cl" -> d.b2cl();
			case "cdnr" -> d.creditNotesRegistered();
			case "cdnur" -> d.creditNotesUnregistered();
			case "inward" -> d.inward();
			case "debit-notes" -> d.debitNotes();
			case "expenses" -> d.expenses();
			default -> d.supplierCredits();
			};
			for (DocumentRow r : rows) {
				out.append(cells(r.number(), r.date(), r.partyName(), r.partyGstin(), r.placeOfSupply(), r.rate(), r.reference(),
						r.amounts().taxable(), r.amounts().cgst(), r.amounts().sgst(), r.amounts().igst(), r.amounts().cess()));
			}
		}
		case "b2cs" -> {
			out.append("place_of_supply,rate,supply_type,taxable,cgst,sgst,igst,cess\n");
			for (SummaryRow r : d.b2cs()) {
				out.append(cells(r.placeOfSupply(), r.rate(), r.supplyType(), r.amounts().taxable(), r.amounts().cgst(),
						r.amounts().sgst(), r.amounts().igst(), r.amounts().cess()));
			}
		}
		case "hsn" -> {
			out.append("hsn,rate,uqc,unit,quantity,taxable,cgst,sgst,igst,cess,uqc_confirmed,needs_review\n");
			for (HsnRow r : d.hsn()) {
				out.append(cells(r.hsnCode(), r.rate(), r.uqc(), r.unit(), r.quantity(), r.amounts().taxable(),
						r.amounts().cgst(), r.amounts().sgst(), r.amounts().igst(), r.amounts().cess(),
						r.uqcConfirmed() ? "yes" : "no", r.needsReview() ? "yes" : "no"));
			}
		}
		default -> throw ErpException.invalid(
				"Section is one of b2b, b2cl, b2cs, cdnr, cdnur, hsn, inward, debit-notes, expenses, supplier-credits");
		}
		return out.toString();
	}

	private Check check(String head, BigDecimal report, String role, boolean debitSide, Integer businessId, LocalDate f,
			LocalDate t, Integer branchId) {
		BigDecimal[] m = ledger.roleMovement(businessId, role, f, t, branchId);
		BigDecimal books = debitSide ? m[0].subtract(m[1]) : m[1].subtract(m[0]);
		return new Check(head, report, books, report.compareTo(books) == 0);
	}

	private static boolean isNil(TaxLine l) {
		return "NIL".equals(l.category()) || "EXEMPT".equals(l.category()) || "NON_GST".equals(l.category());
	}

	private static void doc(Map<String, DocumentRow> into, TaxLine l, int sign) {
		String key = l.kind() + ":" + l.documentId() + ":" + l.rate();
		DocumentRow prev = into.get(key);
		into.put(key, new DocumentRow(l.number(), l.date(), l.partyName(), l.partyGstin(), l.placeOfSupply(), l.rate(),
				l.reference(), (prev == null ? Amounts.zero() : prev.amounts()).plus(l, sign)));
	}

	private static void hsn(Map<String, HsnRow> into, TaxLine l, int sign) {
		String unit = l.unit() == null || l.unit().isBlank() ? null : l.unit().trim().toUpperCase(java.util.Locale.ROOT);
		String key = (l.hsnCode() == null ? "-" : l.hsnCode()) + "|" + l.rate() + "|" + (unit == null ? "?" : unit);
		HsnRow prev = into.get(key);
		into.put(key, new HsnRow(l.hsnCode(), l.rate(), unit, unit == null ? null : UnitCode.gstCodeOf(unit),
				UnitCode.GST_CODES_CONFIRMED, unit == null, (prev == null ? 0 : prev.quantity()) + sign * l.quantity(),
				(prev == null ? Amounts.zero() : prev.amounts()).plus(l, sign)));
	}

	/** An expiry credit note's tax, split as it was posted: CGST and SGST within the state, IGST across states. */
	private static TaxLine splitCredit(TaxLine l, String home) {
		BigDecimal tax = l.cgst();
		boolean intra = l.placeOfSupply() == null || l.placeOfSupply().equals(home);
		BigDecimal half = tax.divide(BigDecimal.valueOf(2), 2, java.math.RoundingMode.HALF_UP);
		return new TaxLine(l.kind(), l.documentId(), l.number(), l.date(), l.partyName(), l.partyGstin(), l.placeOfSupply(),
				l.hsnCode(), l.rate(), l.category(), l.quantity(), l.taxable(), intra ? half : BigDecimal.ZERO,
				intra ? tax.subtract(half) : BigDecimal.ZERO, intra ? BigDecimal.ZERO : tax, BigDecimal.ZERO, l.reference(), l.unit());
	}

	private static List<DocumentRow> list(Map<String, DocumentRow> m) {
		return new ArrayList<>(m.values());
	}

	private static String cells(Object... values) {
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
