package com.lylac.erp.purchasing.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.organisation.application.GstRegistrationService;
import com.lylac.erp.purchasing.domain.Gstr2bImport;
import com.lylac.erp.purchasing.domain.Gstr2bLine;
import com.lylac.erp.purchasing.domain.PurchaseInvoice;
import com.lylac.erp.purchasing.domain.Supplier;
import com.lylac.erp.purchasing.infrastructure.Gstr2bLineRepository;
import com.lylac.erp.purchasing.infrastructure.Gstr2bRepository;
import com.lylac.erp.purchasing.infrastructure.PurchaseInvoiceRepository;
import com.lylac.erp.purchasing.infrastructure.SupplierRepository;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * GST fix plan phase 8 (B4 matching): a GSTR-2B file for one GSTIN and month is read (the portal's JSON, or a CSV of
 * the same invoices) and each invoice in it is matched to a received purchase bill of that GSTIN. An exact match on
 * supplier GSTIN, bill number, date and tax (within a rupee) marks the bill's input tax credit MATCHED for that month;
 * a near match waits for a person to confirm or reject it; an invoice with no bill is NOT_IN_BOOKS. Bills of the month
 * the file does not list are shown as missing. Uploading the month again replaces the earlier file and its matches.
 * No posted journal entry changes.
 */
@Service
public class Gstr2bService {

	/** Bill and file may differ by up to this much in taxable value and in tax and still match. */
	public static final BigDecimal TOLERANCE = BigDecimal.ONE;

	private static final int MAX_CHARS = 5_000_000;
	private static final int MAX_LINES = 20_000;

	public record Upload(Long registrationId, String period, String fileName, String content) {
	}

	/** A file with its lines and the bills of the month it does not list. */
	public record Matching(Gstr2bImport file, List<Gstr2bLine> lines, List<PurchaseInvoice> missing,
			Map<Long, PurchaseInvoice> bills) {
	}

	private final Gstr2bRepository imports;
	private final Gstr2bLineRepository lines;
	private final PurchaseInvoiceRepository invoices;
	private final SupplierRepository suppliers;
	private final GstRegistrationService registrations;
	private final AuditService audit;
	private final com.lylac.erp.inventory.application.StockTransferService transfers;
	private final ObjectMapper json = new ObjectMapper();

	public Gstr2bService(Gstr2bRepository imports, Gstr2bLineRepository lines, PurchaseInvoiceRepository invoices,
			SupplierRepository suppliers, GstRegistrationService registrations, AuditService audit,
			com.lylac.erp.inventory.application.StockTransferService transfers) {
		this.transfers = transfers;
		this.imports = imports;
		this.lines = lines;
		this.invoices = invoices;
		this.suppliers = suppliers;
		this.registrations = registrations;
		this.audit = audit;
	}

	@Transactional
	public Matching upload(Upload in) {
		ErpContext c = ErpContextHolder.current();
		if (in.registrationId() == null) {
			throw ErpException.invalid("Choose the GSTIN the file is for");
		}
		registrations.require(c.businessId(), in.registrationId());
		LocalDate period = month(in.period());
		if (in.content() == null || in.content().isBlank()) {
			throw ErpException.invalid("The file is empty");
		}
		if (in.content().length() > MAX_CHARS) {
			throw ErpException.invalid("The file is too large");
		}
		List<Gstr2bLine> read = read(in.content().strip());
		if (read.size() > MAX_LINES) {
			throw ErpException.invalid("The file has more than " + MAX_LINES + " invoices");
		}

		// the same month again replaces the earlier file and undoes its matches
		imports.findByBusinessIdAndRegistrationIdAndPeriod(c.businessId(), in.registrationId(), period)
				.ifPresent(old -> remove(c.businessId(), old));

		Gstr2bImport file = new Gstr2bImport();
		file.setBusinessId(c.businessId());
		file.setRegistrationId(in.registrationId());
		file.setPeriod(period);
		file.setFileName(in.fileName() == null ? null : trim(in.fileName(), 200));
		file.setUploadedBy(c.userId());
		file.setLineCount(read.size());
		file = imports.saveAndFlush(file);

		Map<Long, String> gstinOf = new HashMap<>();
		for (Supplier s : suppliers.findByBusinessIdOrderByNameAsc(c.businessId())) {
			if (s.getGstin() != null) {
				gstinOf.put(s.getId(), s.getGstin().toUpperCase(Locale.ROOT));
			}
		}
		List<PurchaseInvoice> bills = invoices.creditBills(c.businessId(), in.registrationId(),
				period.withDayOfMonth(period.lengthOfMonth()));
		// a bill already matched by another month's file is not matched again
		Set<Long> taken = new HashSet<>();
		if (!bills.isEmpty()) {
			for (Gstr2bLine l : lines.findByBusinessIdAndPurchaseInvoiceIdIn(c.businessId(),
					bills.stream().map(PurchaseInvoice::getId).toList())) {
				if (!Gstr2bLine.REJECTED.equals(l.getMatchStatus())) {
					taken.add(l.getPurchaseInvoiceId());
				}
			}
		}
		List<com.lylac.erp.inventory.domain.StockTransfer> received = transfers.creditTransfers(c.businessId(),
				in.registrationId(), period.withDayOfMonth(period.lengthOfMonth()));
		Set<Long> takenTransfers = new HashSet<>();
		for (Gstr2bLine l : read) {
			l.setBusinessId(c.businessId());
			l.setImportId(file.getId());
			match(l, bills, gstinOf, taken, period);
			if (Gstr2bLine.NOT_IN_BOOKS.equals(l.getMatchStatus())) {
				matchTransfer(c.businessId(), l, received, takenTransfers, period);
			}
		}
		lines.saveAll(read);
		audit.record("Gstr2bImport", file.getId(), "UPLOAD", null, Map.of("period", period.toString(), "invoices",
				read.size(), "matched", read.stream().filter(l -> Gstr2bLine.MATCHED.equals(l.getMatchStatus())).count()));
		return matching(c.businessId(), file);
	}

	@Transactional(readOnly = true)
	public Matching view(Long registrationId, String period) {
		ErpContext c = ErpContextHolder.current();
		registrations.require(c.businessId(), registrationId);
		return imports.findByBusinessIdAndRegistrationIdAndPeriod(c.businessId(), registrationId, month(period))
				.map(f -> matching(c.businessId(), f)).orElse(null);
	}

	/** A person accepts a near match: the bill's credit is matched for the file's month. */
	@Transactional
	public Gstr2bLine confirm(Long lineId) {
		ErpContext c = ErpContextHolder.current();
		Gstr2bLine l = requireLine(c, lineId);
		if (!Gstr2bLine.NEAR.equals(l.getMatchStatus())) {
			throw ErpException.conflict("NOT_NEAR", "Only a near match can be confirmed");
		}
		Gstr2bImport file = imports.findByBusinessIdAndId(c.businessId(), l.getImportId()).orElseThrow();
		PurchaseInvoice bill = invoices.lock(c.businessId(), l.getPurchaseInvoiceId())
				.orElseThrow(() -> ErpException.notFound("Purchase bill"));
		l.setMatchStatus(Gstr2bLine.CONFIRMED);
		markMatched(bill, l, file.getPeriod());
		audit.record("Gstr2bLine", l.getId(), "CONFIRM", null, Map.of("bill", bill.getId()));
		return l;
	}

	/** A person says a near match is not that bill: the bill stays pending and the invoice is left without a bill. */
	@Transactional
	public Gstr2bLine reject(Long lineId) {
		ErpContext c = ErpContextHolder.current();
		Gstr2bLine l = requireLine(c, lineId);
		if (!Gstr2bLine.NEAR.equals(l.getMatchStatus())) {
			throw ErpException.conflict("NOT_NEAR", "Only a near match can be rejected");
		}
		Long bill = l.getPurchaseInvoiceId();
		l.setMatchStatus(Gstr2bLine.REJECTED);
		l.setNote(trim("Not bill " + bill + (l.getNote() == null ? "" : "; " + l.getNote()), 300));
		l.setPurchaseInvoiceId(null);
		audit.record("Gstr2bLine", l.getId(), "REJECT", null, Map.of("bill", bill));
		return l;
	}

	private Gstr2bLine requireLine(ErpContext c, Long lineId) {
		Gstr2bLine l = lines.findByBusinessIdAndId(c.businessId(), lineId).orElseThrow(() -> ErpException.notFound("Line"));
		// the file's GSTIN must belong to this business, which require checks
		Gstr2bImport file = imports.findByBusinessIdAndId(c.businessId(), l.getImportId())
				.orElseThrow(() -> ErpException.notFound("Line"));
		registrations.require(c.businessId(), file.getRegistrationId());
		return l;
	}

	private void match(Gstr2bLine l, List<PurchaseInvoice> bills, Map<Long, String> gstinOf, Set<Long> taken,
			LocalDate period) {
		String number = number(l.getInvoiceNo());
		String loose = loose(l.getInvoiceNo());
		PurchaseInvoice exact = null;
		PurchaseInvoice near = null;
		String why = null;
		for (PurchaseInvoice b : bills) {
			if (taken.contains(b.getId()) || !l.getSupplierGstin().equals(gstinOf.get(b.getSupplierId()))) {
				continue;
			}
			boolean sameNumber = number.equals(number(b.getSupplierInvoiceNo()));
			boolean sameDate = l.getInvoiceDate().equals(b.getInvoiceDate());
			boolean sameTax = close(l.tax(), b.getTaxTotal());
			boolean sameTaxable = close(l.getTaxable(), b.getTaxableTotal());
			if (sameNumber && sameDate && sameTax && sameTaxable) {
				exact = b;
				break;
			}
			// near: the number written another way, or the same date and tax under a number with the same digits
			boolean sameDigits = !digits(l.getInvoiceNo()).isEmpty()
					&& digits(l.getInvoiceNo()).equals(digits(b.getSupplierInvoiceNo()));
			if (near == null && (sameNumber || loose.equals(loose(b.getSupplierInvoiceNo()))
					|| (sameDate && sameTax && sameDigits))) {
				near = b;
				List<String> differs = new ArrayList<>();
				if (!sameNumber) {
					differs.add("bill number " + b.getSupplierInvoiceNo());
				}
				if (!sameDate) {
					differs.add("date " + b.getInvoiceDate());
				}
				if (!sameTax) {
					differs.add("tax " + b.getTaxTotal());
				}
				if (!sameTaxable) {
					differs.add("taxable value " + b.getTaxableTotal());
				}
				why = "The bill differs: " + String.join(", ", differs);
			}
		}
		if (exact != null) {
			taken.add(exact.getId());
			l.setMatchStatus(Gstr2bLine.MATCHED);
			markMatched(invoices.lock(exact.getBusinessId(), exact.getId()).orElseThrow(), l, period);
		} else if (near != null) {
			taken.add(near.getId());
			l.setMatchStatus(Gstr2bLine.NEAR);
			l.setPurchaseInvoiceId(near.getId());
			l.setNote(trim(why, 300));
		} else {
			l.setMatchStatus(Gstr2bLine.NOT_IN_BOOKS);
		}
	}

	/**
	 * GST fix plan R4: an invoice that another GSTIN of the business issued for stock it sent here matches the transfer
	 * exactly (same GSTIN, number, date and tax), as it would a bill.
	 */
	private void matchTransfer(Integer businessId, Gstr2bLine l, List<com.lylac.erp.inventory.domain.StockTransfer> received,
			Set<Long> taken, LocalDate period) {
		for (com.lylac.erp.inventory.domain.StockTransfer t : received) {
			if (taken.contains(t.getId()) || !l.getSupplierGstin().equals(t.getFromGstin())) {
				continue;
			}
			if (number(l.getInvoiceNo()).equals(number(t.getNumber())) && l.getInvoiceDate().equals(t.getTransferDate())
					&& close(l.tax(), t.tax()) && close(l.getTaxable(), t.getTaxableTotal())) {
				taken.add(t.getId());
				l.setMatchStatus(Gstr2bLine.MATCHED);
				l.setStockTransferId(t.getId());
				l.setNote("Stock transfer from your other GSTIN");
				transfers.setItc(businessId, t.getId(), l.isItcAvailable() ? PurchaseInvoice.ITC_MATCHED
						: PurchaseInvoice.ITC_MISMATCHED, period);
				return;
			}
		}
	}

	private void markMatched(PurchaseInvoice bill, Gstr2bLine l, LocalDate period) {
		l.setPurchaseInvoiceId(bill.getId());
		if (PurchaseInvoice.ITC_BLOCKED.equals(bill.getItcStatus())) {
			// blocked by a person; the file does not unblock it
			return;
		}
		if (!l.isItcAvailable()) {
			bill.setItcStatus(PurchaseInvoice.ITC_MISMATCHED);
			l.setNote("The file says this credit is not available");
		} else {
			bill.setItcStatus(PurchaseInvoice.ITC_MATCHED);
		}
		bill.setItcMonth(period);
	}

	/** Removes a file and undoes the matches it made, so the month can be uploaded again. */
	private void remove(Integer businessId, Gstr2bImport old) {
		for (Gstr2bLine l : lines.findByBusinessIdAndImportIdOrderByIdAsc(businessId, old.getId())) {
			if (l.getStockTransferId() != null) {
				transfers.setItc(businessId, l.getStockTransferId(), PurchaseInvoice.ITC_PENDING, null);
			}
			if (l.getPurchaseInvoiceId() == null) {
				continue;
			}
			invoices.lock(businessId, l.getPurchaseInvoiceId()).ifPresent(b -> {
				boolean byThisFile = old.getPeriod().equals(b.getItcMonth())
						&& (PurchaseInvoice.ITC_MATCHED.equals(b.getItcStatus())
								|| PurchaseInvoice.ITC_MISMATCHED.equals(b.getItcStatus()));
				if (byThisFile) {
					b.setItcStatus(PurchaseInvoice.ITC_PENDING);
					b.setItcMonth(null);
				}
			});
		}
		lines.deleteByBusinessIdAndImportId(businessId, old.getId());
		imports.delete(old);
		imports.flush();
		audit.record("Gstr2bImport", old.getId(), "REPLACE", Map.of("period", old.getPeriod().toString()), null);
	}

	private Matching matching(Integer businessId, Gstr2bImport file) {
		List<Gstr2bLine> all = lines.findByBusinessIdAndImportIdOrderByIdAsc(businessId, file.getId());
		Set<Long> listed = new HashSet<>();
		for (Gstr2bLine l : all) {
			if (l.getPurchaseInvoiceId() != null) {
				listed.add(l.getPurchaseInvoiceId());
			}
		}
		LocalDate start = file.getPeriod();
		Map<Long, PurchaseInvoice> bills = new LinkedHashMap<>();
		List<PurchaseInvoice> missing = new ArrayList<>();
		for (PurchaseInvoice b : invoices.creditBills(businessId, file.getRegistrationId(),
				start.withDayOfMonth(start.lengthOfMonth()))) {
			if (listed.contains(b.getId())) {
				bills.put(b.getId(), b);
			} else if (!b.getInvoiceDate().isBefore(start) && PurchaseInvoice.ITC_PENDING.equals(b.getItcStatus())) {
				missing.add(b);
			}
		}
		return new Matching(file, all, missing, bills);
	}

	// ---- reading the file ----

	private List<Gstr2bLine> read(String content) {
		return content.startsWith("{") ? readJson(content) : readCsv(content);
	}

	/** The portal's GSTR-2B JSON: data.docdata.b2b[].{ctin, trdnm, inv[].{inum, dt, itcavl, items[]}}. */
	private List<Gstr2bLine> readJson(String content) {
		JsonNode root;
		try {
			root = json.readTree(content);
		} catch (RuntimeException e) {
			throw ErpException.invalid("The file is not valid JSON");
		}
		JsonNode data = root.has("data") ? root.get("data") : root;
		JsonNode b2b = data.path("docdata").path("b2b");
		if (!b2b.isArray()) {
			throw ErpException.invalid("The file has no B2B invoices (docdata.b2b)");
		}
		List<Gstr2bLine> out = new ArrayList<>();
		for (JsonNode supplier : b2b) {
			String gstin = text(supplier, "ctin");
			for (JsonNode inv : supplier.path("inv")) {
				Gstr2bLine l = new Gstr2bLine();
				l.setSupplierGstin(gstin(gstin));
				l.setSupplierName(trim(text(supplier, "trdnm"), 200));
				l.setInvoiceNo(invoiceNo(text(inv, "inum")));
				l.setInvoiceDate(date(text(inv, "dt")));
				BigDecimal taxable = BigDecimal.ZERO, cgst = BigDecimal.ZERO, sgst = BigDecimal.ZERO, igst = BigDecimal.ZERO,
						cess = BigDecimal.ZERO;
				for (JsonNode item : inv.path("items")) {
					taxable = taxable.add(amount(item, "txval"));
					cgst = cgst.add(amount(item, "cgst"));
					sgst = sgst.add(amount(item, "sgst"));
					igst = igst.add(amount(item, "igst"));
					cess = cess.add(amount(item, "cess"));
				}
				set(l, taxable, cgst, sgst, igst, cess);
				l.setItcAvailable(!"N".equalsIgnoreCase(text(inv, "itcavl")));
				out.add(l);
			}
		}
		return out;
	}

	/** A CSV with a header: gstin, invoice_no, invoice_date, taxable, cgst, sgst, igst, cess, and optionally itc_available, supplier_name. */
	private List<Gstr2bLine> readCsv(String content) {
		String[] rows = content.split("\\r?\\n");
		List<String> head = List.of(rows[0].toLowerCase(Locale.ROOT).replace("\"", "").split("\\s*,\\s*"));
		for (String need : List.of("gstin", "invoice_no", "invoice_date", "taxable", "cgst", "sgst", "igst")) {
			if (!head.contains(need)) {
				throw ErpException.invalid("The CSV needs a column " + need);
			}
		}
		List<Gstr2bLine> out = new ArrayList<>();
		for (int r = 1; r < rows.length; r++) {
			if (rows[r].isBlank()) {
				continue;
			}
			String[] cells = rows[r].split("\\s*,\\s*", -1);
			Map<String, String> v = new HashMap<>();
			for (int i = 0; i < head.size() && i < cells.length; i++) {
				v.put(head.get(i), cells[i].replace("\"", "").trim());
			}
			Gstr2bLine l = new Gstr2bLine();
			try {
				l.setSupplierGstin(gstin(v.get("gstin")));
				l.setSupplierName(trim(v.get("supplier_name"), 200));
				l.setInvoiceNo(invoiceNo(v.get("invoice_no")));
				l.setInvoiceDate(date(v.get("invoice_date")));
				set(l, money(v.get("taxable")), money(v.get("cgst")), money(v.get("sgst")), money(v.get("igst")),
						money(v.get("cess")));
			} catch (ErpException e) {
				throw ErpException.invalid("Row " + (r + 1) + ": " + e.getMessage());
			}
			String avl = v.get("itc_available");
			l.setItcAvailable(avl == null || !(avl.equalsIgnoreCase("N") || avl.equalsIgnoreCase("no")
					|| avl.equalsIgnoreCase("false")));
			out.add(l);
		}
		return out;
	}

	private static void set(Gstr2bLine l, BigDecimal taxable, BigDecimal cgst, BigDecimal sgst, BigDecimal igst,
			BigDecimal cess) {
		l.setTaxable(taxable.setScale(2, RoundingMode.HALF_UP));
		l.setCgst(cgst.setScale(2, RoundingMode.HALF_UP));
		l.setSgst(sgst.setScale(2, RoundingMode.HALF_UP));
		l.setIgst(igst.setScale(2, RoundingMode.HALF_UP));
		l.setCess(cess.setScale(2, RoundingMode.HALF_UP));
	}

	private static LocalDate month(String period) {
		try {
			return YearMonth.parse(period == null ? "" : period.trim()).atDay(1);
		} catch (DateTimeParseException e) {
			throw ErpException.invalid("The month is written as YYYY-MM");
		}
	}

	private static LocalDate date(String s) {
		if (s == null || s.isBlank()) {
			throw ErpException.invalid("An invoice has no date");
		}
		for (DateTimeFormatter f : List.of(DateTimeFormatter.ofPattern("dd-MM-yyyy"), DateTimeFormatter.ISO_LOCAL_DATE,
				DateTimeFormatter.ofPattern("dd/MM/yyyy"))) {
			try {
				return LocalDate.parse(s.trim(), f);
			} catch (DateTimeParseException ignored) {
				// try the next form
			}
		}
		throw ErpException.invalid("The date " + s + " is not dd-mm-yyyy");
	}

	private static String gstin(String s) {
		if (s == null || !s.trim().matches("[0-9]{2}[A-Za-z0-9]{13}")) {
			throw ErpException.invalid("A supplier GSTIN is missing or not 15 characters");
		}
		return s.trim().toUpperCase(Locale.ROOT);
	}

	private static String invoiceNo(String s) {
		if (s == null || s.isBlank()) {
			throw ErpException.invalid("An invoice has no number");
		}
		return trim(s.trim(), 40);
	}

	private static BigDecimal amount(JsonNode n, String field) {
		JsonNode v = n.get(field);
		return v == null || v.isNull() ? BigDecimal.ZERO : v.decimalValue();
	}

	private static BigDecimal money(String s) {
		if (s == null || s.isBlank()) {
			return BigDecimal.ZERO;
		}
		try {
			return new BigDecimal(s.trim());
		} catch (NumberFormatException e) {
			throw ErpException.invalid("The amount " + s + " is not a number");
		}
	}

	private static String text(JsonNode n, String field) {
		JsonNode v = n.get(field);
		return v == null || v.isNull() ? null : v.asString();
	}

	private static boolean close(BigDecimal a, BigDecimal b) {
		return b != null && a.subtract(b).abs().compareTo(TOLERANCE) <= 0;
	}

	/** A bill number compared without case, spaces or punctuation. */
	static String number(String s) {
		return s == null ? "" : s.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
	}

	/** As {@link #number}, with leading zeros of each run of digits dropped: INV/0012 and INV-12 come close. */
	static String loose(String s) {
		return s == null ? "" : number(s.replaceAll("(?<![0-9])0+(?=[0-9])", ""));
	}

	/** The digits of a bill number without leading zeros: MP-0012 and 12/MP give 12. */
	static String digits(String s) {
		return s == null ? "" : s.replaceAll("[^0-9]", "").replaceFirst("^0+(?=[0-9])", "");
	}

	private static String trim(String s, int max) {
		return s == null ? null : s.length() > max ? s.substring(0, max) : s;
	}
}
