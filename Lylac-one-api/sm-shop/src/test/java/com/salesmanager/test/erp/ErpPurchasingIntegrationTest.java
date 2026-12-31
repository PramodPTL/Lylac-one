package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Phase 5 acceptance criteria (implementation-plan.md, phase 5: suppliers and purchasing) on
 * PostgreSQL: stock rises only when goods are received, bill and receipt are traceable apart, free
 * units lower the batch cost, supplier balances equal the payables control lines, returns reverse
 * stock and tax, and businesses are isolated.
 */
class ErpPurchasingIntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final String PUR = ERP + "/purchasing";

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void aSuppliersOpeningBalanceIsPostedOnceAndShowsOnItsStatement() {
		Pharmacy p = ready("SUPO", "REGULAR");
		Map<String, Object> s = post(PUR + "/suppliers", p.owner(), supplier("Marwar Pharma Distributors",
				gstin("08", "AAACM1234K"), 5000));
		Long id = ((Number) s.get("id")).longValue();
		assertEquals("08", s.get("stateCode"));
		assertEquals(0, new BigDecimal("5000.00").compareTo(money(s.get("balance"))));
		Map<String, Object> statement = get(PUR + "/suppliers/" + id + "/statement", p.owner());
		assertEquals(1, rows(statement).size());
		assertEquals(0, new BigDecimal("5000.00").compareTo(money(statement.get("closing"))));
		// the same GSTIN cannot be a second supplier
		assertEquals(409, status(HttpMethod.POST, PUR + "/suppliers", p.owner(), supplier("Copy", gstin("08", "AAACM1234K"), 0)));
		assertEquals(400, status(HttpMethod.POST, PUR + "/suppliers", p.owner(), supplier("Bad", "08AAACM1234K1Z0", 0)));
	}

	@Test
	void receivingABillBooksStockAtCostWithFreeUnitsAndPostsIt() {
		Pharmacy p = ready("BILL", "REGULAR");
		Long product = newProduct(p, unique("amox"), 0, "30041010", 12.0);
		Long supplierId = supplierId(p, "Jodhpur Medical Agency", gstin("08", "AAACJ1234K"), 0);

		Map<String, Object> draft = post(PUR + "/invoices", p.owner(), bill(supplierId, "JMA/2026/118", 0.40,
				line(product, "AMX2611", 100, 10, 2.00, 10, 3.50)));
		long id = ((Number) draft.get("id")).longValue();
		assertEquals("DRAFT", draft.get("status"));
		// 100 × 2.00 less 10% = 180.00; CGST 6% + SGST 6% = 21.60; round off 0.40
		assertEquals(0, new BigDecimal("180.00").compareTo(money(draft.get("taxableTotal"))));
		assertEquals(0, new BigDecimal("21.60").compareTo(money(draft.get("taxTotal"))));
		assertEquals(0, new BigDecimal("202.00").compareTo(money(draft.get("grandTotal"))));
		assertEquals(0, stockOf(p, product), "a draft changes no stock");
		assertEquals(0, journalCount(p, "PURCHASE_INVOICE"));

		Map<String, Object> received = post(PUR + "/invoices/" + id + "/receive", p.owner(), null);
		assertEquals("RECEIVED", received.get("status"));
		assertTrue(String.valueOf(received.get("number")).contains("/PI/"));
		assertEquals(1, ((List<?>) received.get("goodsReceipts")).size(), "the receipt is its own record");
		assertEquals(110, stockOf(p, product), "free units come in too");
		// free units spread the cost: 180.00 over 110 units
		BigDecimal cost = jdbc.queryForObject("select purchase_cost from lylac_erp.erp_inventory_batch where business_id = ? "
				+ "and product_id = ?", BigDecimal.class, p.businessId(), product);
		assertEquals(0, new BigDecimal("1.6364").compareTo(cost));
		// the receipt's stock movement points at the goods receipt, not the bill
		assertEquals("GOODS_RECEIPT", jdbc.queryForObject("select reference_type from lylac_erp.erp_inventory_movement "
				+ "where business_id = ? and product_id = ? and movement_type = 'RECEIPT'", String.class, p.businessId(), product));

		Map<String, Long> code = accountIds(p);
		assertEquals(0, new BigDecimal("180.00").compareTo(balance(p, code.get("1300"))));
		assertEquals(0, new BigDecimal("10.80").compareTo(balance(p, code.get("1400"))));
		assertEquals(0, new BigDecimal("10.80").compareTo(balance(p, code.get("1410"))));
		assertEquals(0, new BigDecimal("-202.00").compareTo(balance(p, code.get("2100"))));
		assertSuppliersMatchPayables(p, code);

		// received bills cannot be received again, changed or cancelled
		assertEquals(409, status(HttpMethod.POST, PUR + "/invoices/" + id + "/receive", p.owner(), null));
		assertEquals(409, status(HttpMethod.POST, PUR + "/invoices/" + id + "/cancel", p.owner(), null));
		assertEquals(409, status(HttpMethod.PUT, PUR + "/invoices/" + id, p.owner(),
				bill(supplierId, "JMA/2026/118", 0, line(product, "AMX2611", 1, 0, 2.00, 0, 3.50))));
		// the same supplier bill number cannot be entered twice
		assertEquals(409, status(HttpMethod.POST, PUR + "/invoices", p.owner(),
				bill(supplierId, "jma/2026/118", 0, line(product, "AMX2612", 5, 0, 2.00, 0, 3.50))));
	}

	@Test
	void aReturnTakesStockOutAndTheSupplierOwesCostAndTaxBack() {
		Pharmacy p = ready("RET", "REGULAR");
		Long product = newProduct(p, unique("ret"), 0, "30041010", 12.0);
		Long supplierId = supplierId(p, "Sun Distributors", gstin("08", "AAACS1234K"), 0);
		Map<String, Object> bill = post(PUR + "/invoices", p.owner(), bill(supplierId, "SD-77", 0.40,
				line(product, "RT1", 100, 10, 2.00, 10, 3.50)));
		long id = ((Number) bill.get("id")).longValue();
		Map<String, Object> received = post(PUR + "/invoices/" + id + "/receive", p.owner(), null);
		Long lineId = ((Number) lines(received).get(0).get("id")).longValue();

		Map<String, Object> ret = post(PUR + "/returns", p.owner(), Map.of("invoiceId", id, "reason", "Damaged strips",
				"lines", List.of(Map.of("invoiceLineId", lineId, "quantity", 20))));
		// 20 × 1.6364 = 32.73 cost; tax back 20/110 of 21.60 = 1.96 + 1.96
		assertEquals(0, new BigDecimal("36.65").compareTo(money(ret.get("total"))));
		assertEquals(90, stockOf(p, product));
		Map<String, Long> code = accountIds(p);
		assertEquals(0, new BigDecimal("-165.35").compareTo(balance(p, code.get("2100"))), "202.00 less 36.65");
		assertSuppliersMatchPayables(p, code);
		// the stock account holds the 90 units left at their carried value, 90 × 1.6364 = 147.28 (phase 12); the
		// supplier still owes the line's 32.73, and the paise between the two go to rounding
		assertEquals(0, new BigDecimal("147.28").compareTo(balance(p, code.get("1300"))));
		// no more than was received can go back
		assertEquals(400, status(HttpMethod.POST, PUR + "/returns", p.owner(), Map.of("invoiceId", id, "reason", "x",
				"lines", List.of(Map.of("invoiceLineId", lineId, "quantity", 91)))));
		assertTrialBalanceBalances(p);
	}

	@Test
	void anotherStatesSupplierChargesIgstAndAnUnregisteredOneNoGst() {
		Pharmacy p = ready("IGST", "REGULAR");
		Long product = newProduct(p, unique("ig"), 0, "30049099", 12.0);
		Long delhi = supplierId(p, "Delhi Wholesale", gstin("07", "AAACD1234K"), 0);
		Map<String, Object> inter = post(PUR + "/invoices", p.owner(), bill(delhi, "DW-1", 0,
				line(product, "IG1", 10, 0, 10.00, 0, 15)));
		Map<String, Object> tax = tax(lines(inter).get(0));
		assertEquals(0, new BigDecimal("12.00").compareTo(money(tax.get("igst"))));
		assertEquals(0, money(tax.get("cgst")).signum());

		Map<String, Object> local = supplier("Local trader", null, 0);
		local.put("stateCode", "08");
		Long unregistered = ((Number) post(PUR + "/suppliers", p.owner(), local).get("id")).longValue();
		Map<String, Object> plain = post(PUR + "/invoices", p.owner(), bill(unregistered, "LT-1", 0,
				line(product, "IG2", 10, 0, 10.00, 0, 15)));
		assertEquals(0, money(plain.get("taxTotal")).signum());
		assertEquals("NON_GST", tax(lines(plain).get(0)).get("category"));
	}

	@Test
	void aCompositionPharmacyCarriesTheGstInStockCost() {
		Pharmacy p = ready("CMPP", "COMPOSITION");
		Long product = newProduct(p, unique("cm"), 0, "30049099", 12.0);
		Long supplierId = supplierId(p, "Composite Supply", gstin("08", "AAACC1234K"), 0);
		Map<String, Object> bill = post(PUR + "/invoices", p.owner(), bill(supplierId, "CS-1", 0,
				line(product, "CM1", 10, 0, 10.00, 0, 15)));
		post(PUR + "/invoices/" + ((Number) bill.get("id")).longValue() + "/receive", p.owner(), null);
		Map<String, Long> code = accountIds(p);
		// 100.00 + 12.00 GST, none of it claimable: all of it is stock
		assertEquals(0, new BigDecimal("112.00").compareTo(balance(p, code.get("1300"))));
		assertTrue(!code.containsKey("1400"), "no input GST accounts on the composition scheme");
		BigDecimal cost = jdbc.queryForObject("select purchase_cost from lylac_erp.erp_inventory_batch where business_id = ?",
				BigDecimal.class, p.businessId());
		assertEquals(0, new BigDecimal("11.2000").compareTo(cost));
	}

	@Test
	void aDraftCanBeCancelledAndBadLinesAreRefused() {
		Pharmacy p = ready("CAN", "REGULAR");
		Long product = newProduct(p, unique("cn"), 0, "30049099", 12.0);
		Long supplierId = supplierId(p, "Any Supplier", gstin("08", "AAACA1234K"), 0);
		Map<String, Object> draft = post(PUR + "/invoices", p.owner(), bill(supplierId, "AS-1", 0,
				line(product, "CN1", 10, 0, 10.00, 0, 15)));
		long id = ((Number) draft.get("id")).longValue();
		assertEquals("CANCELLED", post(PUR + "/invoices/" + id + "/cancel", p.owner(), null).get("status"));
		assertEquals(0, stockOf(p, product));
		// the bill number is free again once cancelled
		post(PUR + "/invoices", p.owner(), bill(supplierId, "AS-1", 0, line(product, "CN1", 10, 0, 10.00, 0, 15)));

		Map<String, Object> expired = line(product, "OLD", 10, 0, 10.00, 0, 15);
		expired.put("expiryDate", LocalDate.now().minusDays(1).toString());
		assertEquals(400, status(HttpMethod.POST, PUR + "/invoices", p.owner(), bill(supplierId, "AS-2", 0, expired)));
		assertEquals(400, status(HttpMethod.POST, PUR + "/invoices", p.owner(), bill(supplierId, "AS-3", 0,
				line(product, "HI", 10, 0, 10.00, 0, 15, 20.0))), "selling price above MRP");
		assertEquals(400, status(HttpMethod.POST, PUR + "/invoices", p.owner(), bill(supplierId, "AS-4", 5,
				line(product, "RO", 10, 0, 10.00, 0, 15))), "round off over a rupee");
	}

	@Test
	void anotherBusinessesSuppliersAndBillsAreNotFound() {
		Pharmacy a = ready("PUA", "REGULAR");
		Pharmacy b = ready("PUB", "REGULAR");
		Long product = newProduct(a, unique("pa"), 0, "30049099", 12.0);
		Long supplierId = supplierId(a, "A's Supplier", gstin("08", "AAACX1234K"), 0);
		Map<String, Object> draft = post(PUR + "/invoices", a.owner(), bill(supplierId, "X-1", 0,
				line(product, "X1", 10, 0, 10.00, 0, 15)));
		long id = ((Number) draft.get("id")).longValue();

		assertEquals(404, status(HttpMethod.GET, PUR + "/invoices/" + id, b.owner(), null));
		assertEquals(404, status(HttpMethod.POST, PUR + "/invoices/" + id + "/receive", b.owner(), null));
		assertEquals(404, status(HttpMethod.GET, PUR + "/suppliers/" + supplierId + "/statement", b.owner(), null));
		assertEquals(404, status(HttpMethod.POST, PUR + "/invoices", b.owner(), bill(supplierId, "X-2", 0,
				line(product, "X2", 10, 0, 10.00, 0, 15))));
		assertTrue(getList(PUR + "/suppliers", b.owner()).isEmpty());
		assertTrue(getList(PUR + "/invoices", b.owner()).isEmpty());
	}

	@Test
	void aDraftSavedBeforeTheUnitsChangeIsReceivedAsItWasSaved() {
		// a draft holds base-unit quantities and prices; receiving uses them and converts nothing again
		Pharmacy p = ready("UDRF", "REGULAR");
		Long product = newProduct(p, unique("drf"), 0, "30041010", 12.0);
		post(ERP + "/catalog/products/" + product + "/units", p.owner(),
				Map.of("unitCode", "STRIP", "factor", 15, "shopPrice", 100));
		Long supplierId = supplierId(p, "Old Draft Agency", gstin("08", "AAACD1234K"), 0);
		Map<String, Object> strip = line(product, "OLD1", 2, 0, 50.00, 0, 100.00);
		strip.put("unit", "STRIP");
		Map<String, Object> draft = post(PUR + "/invoices", p.owner(), bill(supplierId, "OLD/1", 0, strip));
		long id = ((Number) draft.get("id")).longValue();
		Map<String, Object> saved = jdbc.queryForMap("select quantity, mrp, selling_price, rate from "
				+ "lylac_erp.erp_purchase_invoice_line where product_id = ?", product);
		assertEquals(30, ((Number) saved.get("quantity")).intValue());
		assertEquals(0, new BigDecimal("6.6666").compareTo((BigDecimal) saved.get("mrp")), saved.toString());
		assertEquals(0, new BigDecimal("3.3333").compareTo((BigDecimal) saved.get("rate")), saved.toString());

		// as the draft would read had it been saved with the earlier half-up rounding
		jdbc.update("update lylac_erp.erp_purchase_invoice_line set mrp = 6.6667, selling_price = 6.6667 "
				+ "where product_id = ?", product);
		post(PUR + "/invoices/" + id + "/receive", p.owner(), null);
		Map<String, Object> batch = jdbc.queryForMap("select mrp, selling_price from lylac_erp.erp_inventory_batch "
				+ "where business_id = ? and product_id = ?", p.businessId(), product);
		assertEquals(0, new BigDecimal("6.6667").compareTo((BigDecimal) batch.get("mrp")), batch.toString());
		assertEquals(0, new BigDecimal("6.6667").compareTo((BigDecimal) batch.get("selling_price")), batch.toString());
		assertEquals(30, stockOf(p, product), "strips are not multiplied a second time");
	}

	// ---- units plan, phase 3 ----

	@Test
	void anOpenedBillShowsTheUnitRateAndMrpAsTyped() {
		Pharmacy p = ready("UTYP", "REGULAR");
		Long product = newProduct(p, unique("typ"), 0, "30041010", 12.0);
		post(ERP + "/catalog/products/" + product + "/units", p.owner(),
				Map.of("unitCode", "STRIP", "factor", 15, "shopPrice", 100));
		Long supplierId = supplierId(p, "Typed Agency", gstin("08", "AAACT1234K"), 0);
		Map<String, Object> strip = line(product, "TYP1", 10, 1, 100.00, 0, 34.00);
		strip.put("unit", "STRIP");
		Map<String, Object> loose = line(product, "TYP2", 7, 0, 7.00, 0, 2.50);
		Map<String, Object> bill = bill(supplierId, "TYP/1", 0, strip);
		bill.put("lines", List.of(strip, loose));
		long id = ((Number) post(PUR + "/invoices", p.owner(), bill).get("id")).longValue();

		Map<String, Object> opened = get(PUR + "/invoices/" + id, p.owner());
		Map<String, Object> typed = lines(opened).get(0);
		String base = (String) typed.get("baseUnit");
		assertNotNull(base);
		assertEquals(150, ((Number) typed.get("quantity")).intValue(), "stock stays in base units");
		assertEquals(15, ((Number) typed.get("freeQuantity")).intValue());
		assertEquals("STRIP", typed.get("boughtUnit"));
		assertEquals(15, ((Number) typed.get("boughtFactor")).intValue());
		assertEquals(0, new BigDecimal("100.00").compareTo(money(typed.get("boughtRate"))), typed.toString());
		assertEquals(0, new BigDecimal("34.00").compareTo(money(typed.get("boughtMrp"))), typed.toString());
		assertEquals(base, typed.get("baseUnit"));
		assertEquals(List.of(Map.of("unitCode", "STRIP", "factor", 15)), typed.get("packs"));
		Map<String, Object> plain = lines(opened).get(1);
		assertEquals(base, plain.get("boughtUnit"), "a line typed in base units records the base unit");
		assertEquals(1, ((Number) plain.get("boughtFactor")).intValue());
		assertEquals(0, new BigDecimal("7.00").compareTo(money(plain.get("boughtRate"))));

		Map<String, Object> saved = jdbc.queryForMap("select base_unit, bought_unit, bought_factor, bought_rate, bought_mrp "
				+ "from lylac_erp.erp_purchase_invoice_line where invoice_id = ? and batch_no = 'TYP1'", id);
		assertEquals(base, saved.get("base_unit"));
		assertEquals("STRIP", saved.get("bought_unit"));
		assertEquals(15, ((Number) saved.get("bought_factor")).intValue());
	}

	@Test
	void receivingRefusesALineTypedWithAnotherBaseUnitOrNone() {
		Pharmacy p = ready("URNM", "REGULAR");
		Long product = newProduct(p, unique("rnm"), 0, "30041010", 12.0);
		Long supplierId = supplierId(p, "Rename Agency", gstin("08", "AAACR1234K"), 0);
		long renamed = ((Number) post(PUR + "/invoices", p.owner(), bill(supplierId, "RNM/1", 0,
				line(product, "RNM1", 10, 0, 5.00, 0, 8.00))).get("id")).longValue();
		long old = ((Number) post(PUR + "/invoices", p.owner(), bill(supplierId, "RNM/2", 0,
				line(product, "RNM2", 10, 0, 5.00, 0, 8.00))).get("id")).longValue();

		// the person confirms the rename although a draft lists the product: the draft was typed in the old unit
		assertEquals(200, exchange(HttpMethod.PUT, ERP + "/catalog/products/" + product + "/profile", p.owner(),
				Map.of("baseUnit", "TABLET", "stockCountUnchanged", true), String.class).getStatusCode().value());
		ResponseEntity<String> refused = exchange(HttpMethod.POST, PUR + "/invoices/" + renamed + "/receive", p.owner(),
				null, String.class);
		assertEquals(409, refused.getStatusCode().value());
		assertTrue(refused.getBody().contains("LINE_UNIT_CHANGED"), refused.getBody());

		// a draft saved before units were recorded on lines has no base unit, and is typed again too
		jdbc.update("update lylac_erp.erp_purchase_invoice_line set base_unit = null where invoice_id = ?", old);
		ResponseEntity<String> unknown = exchange(HttpMethod.POST, PUR + "/invoices/" + old + "/receive", p.owner(),
				null, String.class);
		assertEquals(409, unknown.getStatusCode().value());
		assertTrue(unknown.getBody().contains("LINE_UNIT_CHANGED"), unknown.getBody());
		assertEquals(0, stockOf(p, product), "nothing was received");
		assertEquals("DRAFT", jdbc.queryForObject("select status from lylac_erp.erp_purchase_invoice where id = ?",
				String.class, renamed));

		// cancelled and typed again in the new unit, it is received
		post(PUR + "/invoices/" + renamed + "/cancel", p.owner(), null);
		long again = ((Number) post(PUR + "/invoices", p.owner(), bill(supplierId, "RNM/3", 0,
				line(product, "RNM3", 10, 0, 5.00, 0, 8.00))).get("id")).longValue();
		post(PUR + "/invoices/" + again + "/receive", p.owner(), null);
		assertEquals(10, stockOf(p, product));
	}

	// ---- helpers ----

	private Pharmacy ready(String prefix, String scheme) {
		Pharmacy p = activatedPharmacy(prefix);
		registerGst(p, scheme, "08");
		post(ERP + "/inventory/activation", p.owner(), null);
		return p;
	}

	private Long supplierId(Pharmacy p, String name, String gstin, double opening) {
		return ((Number) post(PUR + "/suppliers", p.owner(), supplier(name, gstin, opening)).get("id")).longValue();
	}

	private static Map<String, Object> supplier(String name, String gstin, double opening) {
		Map<String, Object> s = new HashMap<>();
		s.put("name", name);
		s.put("gstin", gstin);
		s.put("phone", "9829000000");
		s.put("drugLicence", "RJ-JOD-20B-1234");
		s.put("paymentTermsDays", 30);
		s.put("openingBalance", opening);
		return s;
	}

	private static Map<String, Object> bill(Long supplierId, String no, double roundOff, Map<String, Object> line) {
		Map<String, Object> b = new HashMap<>();
		b.put("supplierId", supplierId);
		b.put("supplierInvoiceNo", no);
		b.put("invoiceDate", LocalDate.now().toString());
		b.put("roundOff", roundOff);
		b.put("lines", List.of(line));
		return b;
	}

	private static Map<String, Object> line(Long product, String batch, int qty, int free, double rate, double discount,
			double mrp) {
		return line(product, batch, qty, free, rate, discount, mrp, null);
	}

	private static Map<String, Object> line(Long product, String batch, int qty, int free, double rate, double discount,
			double mrp, Double selling) {
		Map<String, Object> l = new HashMap<>();
		l.put("productId", product);
		l.put("batchNo", batch);
		l.put("expiryDate", LocalDate.now().plusYears(2).toString());
		l.put("mrp", mrp);
		l.put("sellingPrice", selling);
		l.put("quantity", qty);
		l.put("freeQuantity", free);
		l.put("rate", rate);
		l.put("discountPercent", discount);
		return l;
	}

	@SuppressWarnings("unchecked")
	private static List<Map<String, Object>> lines(Map<String, Object> invoice) {
		return (List<Map<String, Object>>) invoice.get("lines");
	}

	@SuppressWarnings("unchecked")
	private static List<Map<String, Object>> rows(Map<String, Object> ledger) {
		return (List<Map<String, Object>>) ledger.get("rows");
	}

	@SuppressWarnings("unchecked")
	private static Map<String, Object> tax(Map<String, Object> line) {
		return (Map<String, Object>) line.get("tax");
	}

	private static BigDecimal money(Object v) {
		return new BigDecimal(String.valueOf(v));
	}

	private int stockOf(Pharmacy p, Long product) {
		return jdbc.queryForObject("select coalesce(sum(on_hand), 0) from lylac_erp.erp_inventory_balance "
				+ "where business_id = ? and product_id = ?", Integer.class, p.businessId(), product);
	}

	private int journalCount(Pharmacy p, String sourceType) {
		return jdbc.queryForObject("select count(*) from lylac_erp.erp_journal_entry where business_id = ? and source_type = ?",
				Integer.class, p.businessId(), sourceType);
	}

	private Map<String, Long> accountIds(Pharmacy p) {
		Map<String, Long> out = new HashMap<>();
		for (Map<String, Object> a : getList(ERP + "/accounting/accounts", p.owner())) {
			out.put((String) a.get("code"), ((Number) a.get("id")).longValue());
		}
		return out;
	}

	/** Debit minus credit of an account. */
	private BigDecimal balance(Pharmacy p, Long account) {
		return jdbc.queryForObject("select coalesce(sum(debit - credit), 0) from lylac_erp.erp_journal_line "
				+ "where business_id = ? and account_id = ?", BigDecimal.class, p.businessId(), account);
	}

	/** Phase 5 acceptance: the suppliers' balances add up to the payables control account. */
	private void assertSuppliersMatchPayables(Pharmacy p, Map<String, Long> code) {
		BigDecimal suppliers = getList(PUR + "/suppliers", p.owner()).stream().map(s -> money(s.get("balance")))
				.reduce(BigDecimal.ZERO, BigDecimal::add);
		assertEquals(0, suppliers.compareTo(balance(p, code.get("2100")).negate()));
	}

	private void assertTrialBalanceBalances(Pharmacy p) {
		Map<String, Object> tb = get(ERP + "/accounting/trial-balance", p.owner());
		assertEquals(0, money(tb.get("totalDebit")).compareTo(money(tb.get("totalCredit"))));
	}
}
