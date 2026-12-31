package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import com.lylac.erp.jobs.application.JobWorker;

/**
 * Phase 10 acceptance criteria (implementation-plan.md, phase 10, v2.0 modules V10.1, V10.2, V10.4) on
 * PostgreSQL: report figures reconcile with the ledger and the stock ledger; files come out as CSV,
 * Excel and PDF, at once or in the background; reports and dashboard figures follow permissions; a
 * business sees only its own figures.
 */
class ErpReportsIntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final String SALES = ERP + "/sales";
	private static final String PUR = ERP + "/purchasing";
	private static final String REP = ERP + "/reports";

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private JobWorker worker;

	@Test
	void reportsReconcileWithTheBooksAndTheStockLedger() {
		Pharmacy p = ready("REP");
		Pharmacy other = ready("REPX");
		setting(p, "creditSalesEnabled", true);
		Long para = newProduct(p, unique("rp"), 0, "30049099", 12.0);
		Long amox = newProduct(p, unique("ra"), 0, "30041010", 5.0);
		exchange(HttpMethod.PUT, ERP + "/catalog/products/" + amox + "/profile", p.owner(), Map.of("reorderLevel", 50), Map.class);
		Long supplier = id(post(PUR + "/suppliers", p.owner(), Map.of("name", "Marudhar Pharma Distributors",
				"gstin", gstin("08", "AAACM9876K"), "paymentTermsDays", 30, "openingBalance", 0)));
		post(PUR + "/invoices/" + id(post(PUR + "/invoices", p.owner(), bill(supplier, "MPD-77", para, "PX1", 200, 18.5)))
				+ "/receive", p.owner(), null);
		post(PUR + "/invoices/" + id(post(PUR + "/invoices", p.owner(), bill(supplier, "MPD-78", amox, "AX1", 60, 52)))
				+ "/receive", p.owner(), null);

		Long walkIn = id(post(SALES + "/customers", p.owner(), Map.of("name", "Counter customer")));
		Map<String, Object> clinic = new HashMap<>();
		clinic.put("name", "Shree Clinic");
		clinic.put("creditAllowed", true);
		clinic.put("creditLimit", 50000);
		clinic.put("creditDays", 30);
		Long credit = id(post(SALES + "/customers", p.owner(), clinic));
		Long session = id(post(SALES + "/pos/sessions", p.owner(), Map.of("counterName", "Counter 1", "openingFloat", 0)));
		Map<String, Object> cashSale = sell(p, session, walkIn, para, 10, "CASH");
		sell(p, session, credit, amox, 15, "CREDIT");
		sell(p, session, walkIn, amox, 2, "UPI");
		Map<String, Object> ret = new HashMap<>();
		ret.put("invoiceId", cashSale.get("id"));
		ret.put("reason", "Doctor changed the prescription");
		ret.put("refundMethod", "CASH");
		ret.put("sessionId", session);
		ret.put("lines", List.of(Map.of("invoiceLineId", ((Map<?, ?>) ((List<?>) cashSale.get("lines")).get(0)).get("id"),
				"quantity", 3)));
		post(SALES + "/returns", p.owner(), ret);

		// sales by day and by product match the sales, sales returns and cost of goods accounts
		Map<String, Object> byDay = get(REP + "/SALES_BY_DAY", p.owner());
		assertAllMatch(byDay);
		assertEquals(3, ((Number) map(byDay, "totals").get("invoices")).intValue());
		assertEquals(1, ((Number) map(byDay, "totals").get("returns")).intValue());
		Map<String, Object> byProduct = get(REP + "/SALES_BY_PRODUCT", p.owner());
		assertAllMatch(byProduct);
		assertEquals(2, rows(byProduct).size());
		Map<String, Object> paraRow = rows(byProduct).stream().filter(r -> ((Number) r.get("product_id")).longValue() == para)
				.findFirst().orElseThrow();
		assertEquals(10, ((Number) paraRow.get("sold")).intValue());
		assertEquals(3, ((Number) paraRow.get("returned")).intValue());

		// purchases by supplier equal the bills received
		Map<String, Object> purchases = get(REP + "/PURCHASES_BY_SUPPLIER", p.owner());
		assertEquals(2, ((Number) rows(purchases).get(0).get("bills")).intValue());
		assertMoney(jdbc.queryForObject("select sum(grand_total) from lylac_erp.erp_purchase_invoice where business_id = ?",
				BigDecimal.class, p.businessId()).toPlainString(), map(purchases, "totals").get("total"));

		// stock: units match the batches, value at cost matches the stock account
		Map<String, Object> stock = get(REP + "/CURRENT_STOCK", p.owner());
		assertAllMatch(stock);
		assertEquals(200 - 10 + 3 + 60 - 17, rows(stock).stream().mapToInt(r -> ((Number) r.get("on_hand")).intValue()
				+ ((Number) r.get("quarantined")).intValue()).sum());
		// each row names its unit, and no total adds one product's units to another's (units plan, phase 4)
		rows(stock).forEach(r -> assertEquals("UNIT", r.get("unit"), r.toString()));
		assertFalse(map(stock, "totals").containsKey("on_hand"));
		assertFalse(map(stock, "totals").containsKey("quarantined"));
		assertFalse(map(byProduct, "totals").containsKey("sold"));
		assertEquals("UNIT", paraRow.get("unit"));
		Map<String, Object> valuation = get(REP + "/STOCK_VALUATION", p.owner());
		assertAllMatch(valuation);
		assertMoney(String.valueOf(map(stock, "totals").get("value")), map(valuation, "totals").get("value"));
		// low stock: amoxicillin is at 43 against a reorder level of 50
		List<Map<String, Object>> low = rows(get(REP + "/LOW_STOCK", p.owner()));
		assertEquals(1, low.size());
		assertEquals("UNIT", low.get(0).get("unit"));
		assertEquals(43, ((Number) low.get(0).get("available")).intValue());
		assertEquals(7, ((Number) low.get(0).get("shortfall")).intValue());

		// outstanding balances match the receivables and payables accounts
		Map<String, Object> customers = get(REP + "/CUSTOMER_OUTSTANDING", p.owner());
		assertAllMatch(customers);
		assertEquals("Shree Clinic", rows(customers).get(0).get("name"));
		Map<String, Object> suppliers = get(REP + "/SUPPLIER_OUTSTANDING", p.owner());
		assertAllMatch(suppliers);
		assertMoney(String.valueOf(map(purchases, "totals").get("total")), map(suppliers, "totals").get("balance"));

		// a range longer than a year is refused; another business sees none of this
		assertEquals(400, status(HttpMethod.GET, REP + "/SALES_BY_DAY?from=" + LocalDate.now().minusYears(2) + "&to="
				+ LocalDate.now(), p.owner(), null));
		assertTrue(rows(get(REP + "/SALES_BY_DAY", other.owner())).isEmpty());
		assertTrue(rows(get(REP + "/CURRENT_STOCK", other.owner())).isEmpty());
		assertTrue(rows(get(REP + "/CUSTOMER_OUTSTANDING", other.owner())).isEmpty());

		// the dashboard shows today's net sales and stock value from the same figures
		List<Map<String, Object>> widgets = widgets(p.owner());
		assertMoney(String.valueOf(map(byDay, "totals").get("net")), widget(widgets, "SALES_TODAY"));
		assertMoney(String.valueOf(map(stock, "totals").get("value")), widget(widgets, "STOCK_VALUE"));
		assertMoney("1", widget(widgets, "LOW_STOCK"));
		assertMoney(String.valueOf(map(customers, "totals").get("balance")), widget(widgets, "RECEIVABLES"));
	}

	@Test
	void reportFilesComeOutAtOnceOrInTheBackgroundForTheirOwnerOnly() {
		Pharmacy p = ready("RPF");
		Pharmacy other = ready("RPFX");
		Long product = newProduct(p, unique("rf"), 0, "30049099", 12.0);
		Long supplier = id(post(PUR + "/suppliers", p.owner(), Map.of("name", "Rajputana Medicos", "stateCode", "08",
				"paymentTermsDays", 15, "openingBalance", 0)));
		post(PUR + "/invoices/" + id(post(PUR + "/invoices", p.owner(), bill(supplier, "RM-1", product, "B1", 40, 30)))
				+ "/receive", p.owner(), null);

		ResponseEntity<byte[]> csv = exchange(HttpMethod.GET, REP + "/STOCK_VALUATION/export?format=csv", p.owner(), null, byte[].class);
		String text = new String(csv.getBody());
		assertTrue(text.startsWith("SKU,Product,Batch,Expiry,Status,Unit,Held,Unit cost,Value"), text);
		// the held units are per product, in its unit: no total adds them across products (units plan, phase 4)
		assertTrue(text.contains(",UNIT,40,"), text);
		assertTrue(text.contains("Total,,,,,,,,1200.00"), text);
		ResponseEntity<byte[]> xlsx = exchange(HttpMethod.GET, REP + "/STOCK_VALUATION/export?format=xlsx", p.owner(), null, byte[].class);
		assertEquals("PK", new String(xlsx.getBody(), 0, 2), new String(xlsx.getBody()));
		ResponseEntity<byte[]> pdf = exchange(HttpMethod.GET, REP + "/PURCHASES_BY_SUPPLIER/export?format=pdf", p.owner(), null, byte[].class);
		assertEquals("%PDF", new String(pdf.getBody(), 0, 4));
		assertEquals(400, status(HttpMethod.GET, REP + "/STOCK_VALUATION/export?format=doc", p.owner(), null));

		// in the background: requested, made by the job, downloaded by the person who asked
		Map<String, Object> req = post(REP + "/exports", p.owner(), Map.of("report", "PURCHASES_BY_SUPPLIER", "format", "xlsx",
				"from", LocalDate.now().withDayOfMonth(1).toString(), "to", LocalDate.now().toString()));
		assertEquals("PENDING", req.get("status"));
		worker.runOnce();
		Map<String, Object> made = getList(REP + "/exports", p.owner()).get(0);
		assertEquals("READY", made.get("status"), String.valueOf(made));
		assertEquals(1, ((Number) made.get("rowCount")).intValue());
		ResponseEntity<byte[]> file = exchange(HttpMethod.GET, REP + "/exports/" + id(req) + "/file", p.owner(), null, byte[].class);
		assertEquals("PK", new String(file.getBody(), 0, 2));

		// a colleague in the same business, and another business, cannot take that file
		Integer branch = (Integer) get(ERP + "/context", p.owner()).get("branchId");
		Employee manager = addEmployee(branch, p.code());
		post(ERP + "/employees/assignments", p.owner(), Map.of("userId", manager.userId(), "branchId", branch,
				"roleId", roleId(p, "MANAGER")));
		assertEquals(404, status(HttpMethod.GET, REP + "/exports/" + id(req) + "/file", manager.headers(), null));
		assertTrue(getList(REP + "/exports", manager.headers()).isEmpty());
		assertEquals(404, status(HttpMethod.GET, REP + "/exports/" + id(req) + "/file", other.owner(), null));
	}

	@Test
	void reportsAndDashboardFiguresFollowPermissions() {
		Pharmacy p = ready("RPP");
		Integer branch = (Integer) get(ERP + "/context", p.owner()).get("branchId");
		Employee pharmacist = addEmployee(branch, p.code());
		post(ERP + "/employees/assignments", p.owner(), Map.of("userId", pharmacist.userId(), "branchId", branch,
				"roleId", roleId(p, "PHARMACIST")));
		Employee cashier = addEmployee(branch, p.code());
		post(ERP + "/employees/assignments", p.owner(), Map.of("userId", cashier.userId(), "branchId", branch,
				"roleId", roleId(p, "CASHIER")));

		// the pharmacist sees stock and sales reports but not money owed, and cannot export
		List<String> keys = getList(REP, pharmacist.headers()).stream().map(d -> (String) d.get("key")).toList();
		assertTrue(keys.contains("CURRENT_STOCK"));
		assertFalse(keys.contains("CUSTOMER_OUTSTANDING"));
		assertEquals(200, status(HttpMethod.GET, REP + "/CURRENT_STOCK", pharmacist.headers(), null));
		assertEquals(403, status(HttpMethod.GET, REP + "/CUSTOMER_OUTSTANDING", pharmacist.headers(), null));
		assertEquals(403, status(HttpMethod.GET, REP + "/CURRENT_STOCK/export?format=csv", pharmacist.headers(), null));
		assertEquals(403, status(HttpMethod.POST, REP + "/exports", pharmacist.headers(),
				Map.of("report", "CURRENT_STOCK", "format", "csv")));
		// the cashier has no reports at all
		assertEquals(403, status(HttpMethod.GET, REP, cashier.headers(), null));
		assertEquals(403, status(HttpMethod.GET, REP + "/SALES_BY_DAY", cashier.headers(), null));

		// dashboard figures follow the same permissions
		List<String> owner = widgets(p.owner()).stream().map(w -> (String) w.get("key")).toList();
		assertTrue(owner.containsAll(List.of("SALES_TODAY", "STOCK_VALUE", "LOW_STOCK", "RECEIVABLES", "PAYABLES")), owner.toString());
		List<String> ph = widgets(pharmacist.headers()).stream().map(w -> (String) w.get("key")).toList();
		assertTrue(ph.contains("STOCK_VALUE"));
		assertFalse(ph.contains("RECEIVABLES"));
		assertFalse(ph.contains("PAYABLES"));
	}

	// ---------------------------------------------------------------- helpers

	private Pharmacy ready(String prefix) {
		Pharmacy p = activatedPharmacy(prefix);
		registerGst(p, "REGULAR", "08");
		post(ERP + "/inventory/activation", p.owner(), null);
		return p;
	}

	private Map<String, Object> sell(Pharmacy p, Long session, Long customer, Long product, int qty, String method) {
		Map<String, Object> line = Map.of("productId", product, "quantity", qty, "discountPercent", 0);
		Object total = post(SALES + "/pos/quote", p.owner(), Map.of("customerId", customer, "lines", List.of(line)))
				.get("grandTotal");
		Map<String, Object> sale = new HashMap<>();
		sale.put("idempotencyKey", unique("bill"));
		sale.put("sessionId", session);
		sale.put("customerId", customer);
		sale.put("lines", List.of(line));
		sale.put("payments", List.of(Map.of("method", method, "amount", total)));
		return post(SALES + "/pos/sales", p.owner(), sale);
	}

	private void setting(Pharmacy p, String name, Object value) {
		Map<String, Object> change = new HashMap<>(get(ERP + "/configuration", p.owner()));
		change.put(name, value);
		exchange(HttpMethod.PUT, ERP + "/configuration", p.owner(), change, String.class);
	}

	private Long roleId(Pharmacy p, String code) {
		return getList(ERP + "/roles", p.owner()).stream().filter(r -> code.equals(r.get("code"))).map(r -> id(r))
				.findFirst().orElseThrow();
	}

	@SuppressWarnings("unchecked")
	private List<Map<String, Object>> widgets(HttpHeaders who) {
		return (List<Map<String, Object>>) get(ERP + "/dashboard", who).get("widgets");
	}

	private static Object widget(List<Map<String, Object>> widgets, String key) {
		return widgets.stream().filter(w -> key.equals(w.get("key"))).findFirst().orElseThrow().get("value");
	}

	private static Map<String, Object> bill(Long supplier, String no, Long product, String batch, int qty, double rate) {
		Map<String, Object> l = new HashMap<>();
		l.put("productId", product);
		l.put("batchNo", batch);
		l.put("expiryDate", LocalDate.now().plusYears(2).toString());
		l.put("mrp", 120);
		l.put("sellingPrice", 112);
		l.put("quantity", qty);
		l.put("freeQuantity", 0);
		l.put("rate", rate);
		l.put("discountPercent", 0);
		Map<String, Object> b = new HashMap<>();
		b.put("supplierId", supplier);
		b.put("supplierInvoiceNo", no);
		b.put("invoiceDate", LocalDate.now().toString());
		b.put("roundOff", 0);
		b.put("lines", List.of(l));
		return b;
	}

	@SuppressWarnings("unchecked")
	private static void assertAllMatch(Map<String, Object> report) {
		List<Map<String, Object>> checks = (List<Map<String, Object>>) report.get("checks");
		assertFalse(checks.isEmpty(), "the report carries its checks");
		for (Map<String, Object> c : checks) {
			assertEquals(Boolean.TRUE, c.get("matches"), report.get("key") + ": " + c);
		}
	}

	@SuppressWarnings("unchecked")
	private static List<Map<String, Object>> rows(Map<String, Object> m) {
		return (List<Map<String, Object>>) m.get("rows");
	}

	@SuppressWarnings("unchecked")
	private static Map<String, Object> map(Map<String, Object> m, String key) {
		return (Map<String, Object>) m.get(key);
	}

	private static long id(Map<String, Object> m) {
		return ((Number) m.get("id")).longValue();
	}

	private static void assertMoney(String expected, Object actual) {
		assertEquals(0, new BigDecimal(expected).compareTo(new BigDecimal(String.valueOf(actual))),
				"expected " + expected + " but was " + actual);
	}
}
