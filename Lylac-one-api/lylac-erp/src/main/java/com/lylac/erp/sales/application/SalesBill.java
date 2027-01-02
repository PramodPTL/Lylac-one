package com.lylac.erp.sales.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import com.lylac.erp.catalog.application.CatalogService.BillLabel;
import com.lylac.erp.documents.application.DocumentContent.Bill;
import com.lylac.erp.documents.application.DocumentContent.Field;
import com.lylac.erp.gst.domain.TaxSnapshot;
import com.lylac.erp.sales.domain.SalesInvoice;
import com.lylac.erp.sales.domain.SalesInvoiceCharge;
import com.lylac.erp.sales.domain.SalesInvoiceLine;
import com.lylac.erp.sales.domain.SalesPayment;

/** What the customer's A4 bill says (documents {@code BillPdf}): its words and sums, from an invoice. */
final class SalesBill {

	private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd-MM-yy");
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH);
	private static final DateTimeFormatter EXPIRY = DateTimeFormatter.ofPattern("MM/yy");
	private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
	/** A maker's name is shortened to what its narrow column holds. */
	private static final int MAKER = 5;

	/** The store as the bill names it. {@code legalName} is printed when it differs from the store's name. */
	record Store(String name, String legalName, String address, String phone, String logo, String drugLicence,
			String fssai, String reorderUrl) {
	}

	/** The people on the bill; any of them may be unknown. */
	record People(String customer, String customerGstin, String placeOfSupply, String billedBy) {
	}

	private SalesBill() {
	}

	/** @param taxed a tax invoice; a bill of supply shows no tax when there is none */
	static Bill of(SalesInvoice inv, Store store, String gstin, boolean taxed, People people, Map<Long, BillLabel> labels,
			List<String> terms) {
		List<TaxSnapshot> taxes = new ArrayList<>();
		List<List<String>> rows = new ArrayList<>();
		BigDecimal goods = BigDecimal.ZERO;
		BigDecimal atMrp = BigDecimal.ZERO;
		for (SalesInvoiceLine l : inv.getLines()) {
			BigDecimal total = l.getTax().total();
			BigDecimal mrp = l.unitMrp();
			BigDecimal price = pricePerUnit(l, total);
			boolean knownMrp = mrp != null && mrp.signum() > 0;
			// without an MRP there is nothing to save on, so the line counts at what it cost
			BigDecimal mrpTotal = knownMrp ? l.getMrp().multiply(BigDecimal.valueOf(l.getQuantity())) : total;
			BillLabel label = labels.get(l.getProductId());
			taxes.add(l.getTax());
			goods = goods.add(total);
			atMrp = atMrp.add(mrpTotal);
			rows.add(List.of(String.valueOf(l.getLineNo()),
					l.getProductName() + (l.getDrugSchedule() == null ? "" : " (Sch. " + l.getDrugSchedule() + ")"),
					maker(label), dash(l.getTax().getHsnCode()), packing(l, label), dash(l.getBatchNo()),
					l.getExpiryDate() == null ? "-" : l.getExpiryDate().format(EXPIRY),
					knownMrp ? money(mrp) : "-", l.quantityText(), knownMrp ? offMrp(mrpTotal, total) : "-", money(price),
					rate(l.getTax()), money(total)));
		}
		for (SalesInvoiceCharge ch : inv.getCharges()) {
			taxes.add(ch.getTax());
			rows.add(List.of(String.valueOf(inv.getLines().size() + ch.getLineNo()), "Delivery charge", "",
					dash(ch.getTax().getHsnCode()), "", "", "", "", "1", "", money(ch.getTax().total()), rate(ch.getTax()),
					money(ch.getTax().total())));
		}
		List<Field> net = new ArrayList<>();
		BigDecimal saving = money2(atMrp).subtract(goods);
		if (saving.signum() > 0) {
			net.add(Field.of("Total Saving", "Rs. " + money(saving)));
		}
		if (inv.getCreditAmount().signum() > 0) {
			net.add(new Field("Amount due", "Rs. " + money(inv.getCreditAmount()), true));
		}
		if (people.billedBy() != null) {
			net.add(Field.of("Billed By", people.billedBy()));
		}
		return new Bill(store.name(), address(store), store.logo(), ids(store, gstin), facts(inv), parties(inv, people),
				rows, breakUp(taxes), terms, taxBox(taxes, taxed), List.of(
						Field.of("Total Item(s)", String.valueOf(inv.getLines().stream()
								.map(SalesInvoiceLine::getProductId).distinct().count())), Field.of("Total MRP", money(atMrp)),
						Field.of("Round off", money(inv.getRoundOff()))),
				money(inv.getGrandTotal()), net, "WISHING YOU GOOD HEALTH AND LONG LIFE", store.reorderUrl());
	}

	/** The store's page on Lylac-One; null when the storefront's address is not set up or the store has no page name. */
	static String reorderUrl(String storefront, String slug) {
		if (!known(storefront) || !known(slug) || !storefront.trim().matches("https?://.+")) {
			return null;
		}
		return storefront.trim().replaceAll("/+$", "") + "/" + slug.trim();
	}

	private static List<String> address(Store store) {
		List<String> out = new ArrayList<>();
		if (known(store.legalName()) && !store.legalName().trim().equalsIgnoreCase(store.name().trim())) {
			out.add("(" + store.legalName().trim() + ")");
		}
		if (known(store.address())) {
			out.add(store.address());
		}
		if (known(store.phone())) {
			out.add("M. " + store.phone().trim());
		}
		return out;
	}

	private static List<Field> ids(Store store, String gstin) {
		List<Field> out = new ArrayList<>();
		if (known(store.drugLicence())) {
			out.add(Field.of("DRUG LICENCE", store.drugLicence().trim()));
		}
		if (known(store.fssai())) {
			out.add(Field.of("FSSAI", store.fssai().trim()));
		}
		if (known(gstin)) {
			out.add(Field.of("GSTIN", gstin));
			if (gstin.length() == 15) {
				// a GSTIN is the state, the holder's PAN, and three more characters
				out.add(Field.of("PAN", gstin.substring(2, 12)));
			}
		}
		return out;
	}

	private static List<Field> facts(SalesInvoice inv) {
		List<Field> out = new ArrayList<>();
		out.add(Field.of("Bill No", inv.getNumber()));
		if (inv.getOrderId() != null) {
			out.add(Field.of("Online order", String.valueOf(inv.getOrderId())));
		}
		if (!inv.getPayments().isEmpty()) {
			boolean split = inv.getPayments().size() > 1;
			List<String> paid = new ArrayList<>();
			for (SalesPayment p : inv.getPayments()) {
				String method = p.getMethod().length() <= 3 ? p.getMethod()
						: p.getMethod().charAt(0) + p.getMethod().substring(1).toLowerCase(Locale.ROOT);
				paid.add(split ? method + " " + money(p.getAmount()) : method);
			}
			out.add(Field.of("Payment", String.join(", ", paid)));
		}
		Instant made = inv.getCreatedAt();
		out.add(new Field(null, inv.getInvoiceDate().format(DAY)
				+ (made == null ? "" : " " + made.atZone(INDIA).format(TIME)), false));
		return out;
	}

	private static List<Field> parties(SalesInvoice inv, People people) {
		List<Field> out = new ArrayList<>();
		String patient = known(inv.getPatientName()) ? inv.getPatientName().trim() : people.customer();
		out.add(Field.of("PATIENT NAME", patient));
		if (!patient.equalsIgnoreCase(people.customer())) {
			out.add(Field.of("CUSTOMER", people.customer()));
		}
		if (known(people.customerGstin())) {
			out.add(Field.of("CUSTOMER GSTIN", people.customerGstin()));
		}
		if (known(inv.getPrescriberName())) {
			out.add(Field.of("DOCTOR", inv.getPrescriberName() + (known(inv.getPrescriberRegistration())
					? " (Reg. " + inv.getPrescriberRegistration() + ")" : "")));
		}
		if (known(people.placeOfSupply())) {
			out.add(Field.of("PLACE OF SUPPLY", people.placeOfSupply()));
		}
		return out;
	}

	/** What the MRP beside it is for: "10 tablet" for a strip, "100 ml" for a bottle, "1 tablet" for loose ones. */
	static String packing(SalesInvoiceLine l, BillLabel label) {
		String unit = l.getBaseUnit() == null ? "unit" : l.getBaseUnit().toLowerCase(Locale.ROOT);
		int pack = unitsPriced(l);
		return pack == 1 && label != null && known(label.content()) ? label.content() : pack + " " + unit;
	}

	/** The base units in the unit that {@link SalesInvoiceLine#unitMrp()} prices. */
	private static int unitsPriced(SalesInvoiceLine l) {
		boolean pack = l.getSoldUnit() != null && l.getSoldFactor() != null && l.getSoldFactor() > 1
				&& l.getQuantity() % l.getSoldFactor() == 0;
		return pack ? l.getSoldFactor() : 1;
	}

	/** What the customer paid for one of the unit that the MRP is for, tax included. */
	static BigDecimal pricePerUnit(SalesInvoiceLine l, BigDecimal total) {
		return l.getQuantity() == 0 ? total : total.multiply(BigDecimal.valueOf(unitsPriced(l)))
				.divide(BigDecimal.valueOf(l.getQuantity()), 2, RoundingMode.HALF_UP);
	}

	/** How far the price is below the MRP; a price at or above it has no discount. */
	private static String offMrp(BigDecimal mrpTotal, BigDecimal total) {
		BigDecimal off = mrpTotal.subtract(total).multiply(HUNDRED).divide(mrpTotal, 2, RoundingMode.HALF_UP);
		return money(off.max(BigDecimal.ZERO)) + "%";
	}

	private static List<Field> taxBox(List<TaxSnapshot> taxes, boolean taxed) {
		BigDecimal value = BigDecimal.ZERO, cgst = BigDecimal.ZERO, sgst = BigDecimal.ZERO, igst = BigDecimal.ZERO,
				cess = BigDecimal.ZERO;
		for (TaxSnapshot t : taxes) {
			value = value.add(t.getTaxableValue());
			cgst = cgst.add(t.getCgst());
			sgst = sgst.add(t.getSgst());
			igst = igst.add(t.getIgst());
			cess = cess.add(t.getCess());
		}
		BigDecimal tax = cgst.add(sgst).add(igst).add(cess);
		if (!taxed && tax.signum() == 0) {
			return List.of(Field.of("Value", money(value)));
		}
		List<Field> out = new ArrayList<>();
		out.add(Field.of("Taxable", money(value)));
		if (igst.signum() != 0) {
			out.add(Field.of("IGST", money(igst)));
		}
		if (igst.signum() == 0 || cgst.signum() != 0) {
			out.add(Field.of("CGST", money(cgst)));
			out.add(Field.of("SGST", money(sgst)));
		}
		if (cess.signum() != 0) {
			out.add(Field.of("Cess", money(cess)));
		}
		out.add(Field.of("Total GST", money(tax)));
		return out;
	}

	/** Value and tax at each rate, when the bill has more than one; else null. */
	private static String breakUp(List<TaxSnapshot> taxes) {
		Map<BigDecimal, BigDecimal[]> byRate = new TreeMap<>();
		for (TaxSnapshot t : taxes) {
			BigDecimal[] sums = byRate.computeIfAbsent(t.getRate() == null ? BigDecimal.ZERO : t.getRate(),
					r -> new BigDecimal[] { BigDecimal.ZERO, BigDecimal.ZERO });
			sums[0] = sums[0].add(t.getTaxableValue());
			sums[1] = sums[1].add(t.tax());
		}
		if (byRate.size() < 2) {
			return null;
		}
		List<String> parts = new ArrayList<>();
		byRate.forEach((rate, s) -> parts.add(percent(rate) + " on " + money(s[0]) + " = " + money(s[1])));
		return "GST by rate:  " + String.join("   |   ", parts);
	}

	private static String maker(BillLabel label) {
		String maker = label == null || label.maker() == null ? "" : label.maker().trim().toUpperCase(Locale.ROOT);
		return maker.length() > MAKER ? maker.substring(0, MAKER).trim() : maker;
	}

	private static String rate(TaxSnapshot t) {
		return percent(t.getRate() == null ? BigDecimal.ZERO : t.getRate());
	}

	private static String percent(BigDecimal v) {
		return v.stripTrailingZeros().toPlainString() + "%";
	}

	private static String money(BigDecimal v) {
		return SalesDocuments.money(v);
	}

	private static BigDecimal money2(BigDecimal v) {
		return v.setScale(2, RoundingMode.HALF_UP);
	}

	private static String dash(String v) {
		return known(v) ? v : "-";
	}

	private static boolean known(String v) {
		return v != null && !v.isBlank();
	}
}
