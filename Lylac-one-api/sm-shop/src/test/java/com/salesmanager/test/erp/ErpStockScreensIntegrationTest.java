package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

/** Manual stock adjustments and the expiry list of the Stock and batches screen, on PostgreSQL. */
class ErpStockScreensIntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final String ADJUST = ERP + "/inventory/adjustments";
	private static final String EXPIRY = ERP + "/inventory/expiry/batches";

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void anAdjustmentChangesStockLedgerAndAuditTogetherAndNeverGoesBelowZero() {
		Pharmacy p = ready("ADJ");
		Long product = newProduct(p, unique("adj"), 0, null, null);
		Long batch = receive(p.owner(), product, "A1", LocalDate.now().plusYears(1), 10, 2);

		Map<String, Object> less = adjustment(batch, -3, "DAMAGE");
		less.put("note", "Broken strips");
		less.put("expectedOnHand", 10);
		Map<String, Object> made = post(ADJUST, p.owner(), less);
		assertEquals(-3, made.get("onHandChange"));
		assertEquals(7, made.get("onHandAfter"));
		assertEquals("Damaged: Broken strips", made.get("reason"));
		assertEquals(12, post(ADJUST, p.owner(), adjustment(batch, 5, "COUNT_CORRECTION")).get("onHandAfter"));
		assertEquals(2, count("erp_inventory_movement where movement_type = 'ADJUSTMENT' and batch_id = " + batch));
		assertEquals(2, count("erp_audit_event where action = 'ADJUST' and entity_id = '" + batch + "'"));

		assertEquals(409, status(HttpMethod.POST, ADJUST, p.owner(), adjustment(batch, -13, "OTHER")), "below zero");
		Map<String, Object> stale = adjustment(batch, -1, "OTHER");
		stale.put("expectedOnHand", 10);
		assertEquals(409, status(HttpMethod.POST, ADJUST, p.owner(), stale), "stock moved since the person looked");
		assertEquals(400, status(HttpMethod.POST, ADJUST, p.owner(), adjustment(batch, 0, "OTHER")));
		assertEquals(400, status(HttpMethod.POST, ADJUST, p.owner(), adjustment(batch, -1, "MISPLACED")), "unknown reason");
		assertEquals(400, status(HttpMethod.POST, ADJUST, p.owner(), Map.of("batchId", batch, "quantity", -1)), "no reason");
		assertEquals(12, onHand(batch));
		assertEquals(2, count("erp_inventory_movement where movement_type = 'ADJUSTMENT' and batch_id = " + batch),
				"a refused change leaves no movement");
		assertEquals(2, count("erp_audit_event where action = 'ADJUST' and entity_id = '" + batch + "'"), "and no audit record");

		// sent twice, as on a double click: one change; the same key for another change is refused
		Map<String, Object> once = adjustment(batch, -2, "EXPIRED");
		once.put("idempotencyKey", unique("key"));
		assertEquals(10, post(ADJUST, p.owner(), once).get("onHandAfter"));
		assertEquals(10, post(ADJUST, p.owner(), once).get("onHandAfter"));
		once.put("quantity", -4);
		assertEquals(409, status(HttpMethod.POST, ADJUST, p.owner(), once));
		assertEquals(10, onHand(batch));
	}

	@Test
	void anAdjustmentNeedsThePermissionTheBranchAndAManagerForALargeOne() throws Exception {
		Pharmacy p = ready("ADP");
		Long product = newProduct(p, unique("adp"), 0, null, null);
		Long batch = receive(p.owner(), product, "P1", LocalDate.now().plusYears(1), 100, 2);

		assertEquals(403, status(HttpMethod.POST, ADJUST, employee(p, "CASHIER"), adjustment(batch, -1, "OTHER")));
		HttpHeaders pharmacist = employee(p, "PHARMACIST");
		assertEquals(403, status(HttpMethod.POST, ADJUST, pharmacist, adjustment(batch, -51, "OTHER")), "over the limit of 50");
		assertEquals(50, post(ADJUST, pharmacist, adjustment(batch, -50, "OTHER")).get("onHandAfter"));

		Integer branch = addBranch(p, "Second");
		assertEquals(404, status(HttpMethod.POST, ADJUST, inBranch(p.owner(), branch), adjustment(batch, -1, "OTHER")),
				"another branch's batch");
		assertEquals(404, status(HttpMethod.POST, ADJUST, ready("ADO").owner(), adjustment(batch, -1, "OTHER")),
				"another pharmacy's batch");
		assertEquals(50, onHand(batch));
	}

	@Test
	void adjustmentsAtTheSameMomentNeverTakeMoreThanThereIs() throws Exception {
		Pharmacy p = ready("ADC");
		Long product = newProduct(p, unique("adc"), 0, null, null);
		Long batch = receive(p.owner(), product, "C1", LocalDate.now().plusYears(1), 5, 2);
		int done = 0, refused = 0;
		ExecutorService pool = Executors.newFixedThreadPool(8);
		try {
			List<Future<Integer>> answers = new ArrayList<>();
			for (int i = 0; i < 12; i++) {
				answers.add(pool.submit(() -> status(HttpMethod.POST, ADJUST, p.owner(), adjustment(batch, -1, "DAMAGE"))));
			}
			for (Future<Integer> a : answers) {
				switch (a.get()) {
				case 200 -> done++;
				case 409 -> refused++;
				default -> throw new AssertionError("unexpected answer " + a.get());
				}
			}
		} finally {
			pool.shutdown();
		}
		assertEquals(5, done);
		assertEquals(7, refused);
		assertEquals(0, onHand(batch));
	}

	@Test
	void theExpiryListPagesFiltersAndSortsInTheBranchOnly() throws Exception {
		Pharmacy p = ready("EXL");
		LocalDate today = LocalDate.now();
		Long amox = newProduct(p, "AMOX" + unique("x"), 0, "30049099", 12.0);
		Long zinc = newProduct(p, "ZINC" + unique("x"), 0, "30049099", 12.0);
		Long gone = receive(p.owner(), zinc, "GONE", today.plusDays(5), 4, 10);
		jdbc.update("update lylac_erp.erp_inventory_batch set expiry_date = ? where id = ?", today.minusDays(1), gone);
		receive(p.owner(), amox, "TODAY", today, 1, 10);
		receive(p.owner(), zinc, "D30", today.plusDays(30), 3, 100);
		receive(p.owner(), amox, "D31", today.plusDays(31), 3, 1);
		receive(p.owner(), zinc, "D90", today.plusDays(90), 3, 5);
		receive(p.owner(), amox, "FAR", today.plusYears(2), 50, 1);
		Long empty = receive(p.owner(), amox, "EMPTY", today.plusDays(2), 1, 1);
		post(ADJUST, p.owner(), adjustment(empty, -1, "OTHER"));
		// bought from a supplier, so the list can be narrowed to what came from them
		Long supplier = ((Number) post(ERP + "/purchasing/suppliers", p.owner(), Map.of("name", "Any Agency", "stateCode", "08",
				"paymentTermsDays", 30, "openingBalance", 0)).get("id")).longValue();
		Map<String, Object> draft = post(ERP + "/purchasing/invoices", p.owner(), Map.of("supplierId", supplier,
				"supplierInvoiceNo", "E-1", "invoiceDate", today.toString(), "roundOff", 0, "lines",
				List.of(Map.of("productId", amox, "batchNo", "BOUGHT", "quantity", 2, "freeQuantity", 0, "rate", 20, "mrp", 34,
						"discountPercent", 0, "expiryDate", today.plusDays(60).toString()))));
		post(ERP + "/purchasing/invoices/" + draft.get("id") + "/receive", p.owner(), null);

		assertEquals(List.of("GONE", "TODAY", "D30", "D31", "BOUGHT", "D90", "FAR"), found(p.owner(), ""),
				"soonest first; a batch without stock is left out");
		assertEquals(List.of("GONE"), found(p.owner(), "?status=EXPIRED"));
		assertEquals(List.of("TODAY", "D30"), found(p.owner(), "?status=30"));
		assertEquals(List.of("TODAY", "D30", "D31", "BOUGHT"), found(p.owner(), "?status=60"));
		assertEquals(List.of("TODAY", "D30", "D31", "BOUGHT", "D90"), found(p.owner(), "?status=90"));
		assertEquals(List.of("D31", "BOUGHT"), found(p.owner(), "?from=" + today.plusDays(31) + "&to=" + today.plusDays(60)));
		assertEquals(List.of("D31"), found(p.owner(), "?status=90&from=" + today.plusDays(31) + "&to=" + today.plusDays(40)));
		assertEquals(List.of("BOUGHT"), found(p.owner(), "?supplierId=" + supplier));
		assertEquals(List.of("D30", "D31"), found(p.owner(), "?q=d3"), "by batch number");
		assertEquals(List.of("GONE", "D30", "D90"), found(p.owner(), "?q=zinc"), "by product");
		assertEquals(List.of(), found(p.owner(), "?q=100%25"), "a % in the text is only a character");

		assertEquals("FAR", found(p.owner(), "?sort=expiry&direction=desc").get(0));
		assertEquals("FAR", found(p.owner(), "?sort=quantity&direction=desc").get(0));
		assertEquals("D30", found(p.owner(), "?sort=value&direction=desc").get(0));
		assertEquals(List.of("TODAY", "D31", "FAR", "BOUGHT"), found(p.owner(), "?sort=product").subList(0, 4),
				"equal names in the order of their ids");
		assertEquals(400, status(HttpMethod.GET, EXPIRY + "?sort=batch_no", p.owner(), null));
		assertEquals(400, status(HttpMethod.GET, EXPIRY + "?status=45", p.owner(), null));
		assertEquals(400, status(HttpMethod.GET, EXPIRY + "?from=tomorrow", p.owner(), null));

		// D30, D31 and D90 hold 3 units each: with ties, every row is still on exactly one page
		List<Object> walked = new ArrayList<>();
		for (int page = 0; page < 4; page++) {
			ResponseEntity<List<Map<String, Object>>> r = page(p.owner(), "?sort=quantity&count=2&page=" + page);
			assertEquals("7", r.getHeaders().getFirst("X-Total-Count"));
			r.getBody().forEach(row -> walked.add(row.get("batchNo")));
		}
		assertEquals(7, walked.size());
		assertEquals(7, new HashSet<>(walked).size());

		Map<String, Object> totals = get(ERP + "/inventory/expiry/summary", p.owner());
		Map<String, Object> report = get(ERP + "/inventory/expiry", p.owner());
		for (String figure : List.of("windowDays", "nearBatches", "nearValue", "expiredBatches", "expiredValue")) {
			assertEquals(((Number) report.get(figure)).doubleValue(), ((Number) totals.get(figure)).doubleValue(), 0.001, figure);
		}

		assertEquals(List.of(), found(inBranch(p.owner(), addBranch(p, "Second")), ""), "another branch");
		Pharmacy other = ready("EXO");
		assertEquals(List.of(), found(other.owner(), ""), "another pharmacy");
		assertEquals(List.of(), found(other.owner(), "?supplierId=" + supplier));
	}

	private Pharmacy ready(String prefix) {
		Pharmacy p = activatedPharmacy(prefix);
		registerGst(p, "REGULAR", "08");
		post(ERP + "/inventory/activation", p.owner(), null);
		return p;
	}

	private Long receive(HttpHeaders who, Long product, String batchNo, LocalDate expiry, int quantity, double cost) {
		Map<String, Object> body = new HashMap<>(Map.of("productId", product, "batchNo", batchNo, "expiryDate",
				expiry.toString(), "quantity", quantity, "purchaseCost", cost, "sellingPrice", 120, "mrp", 150));
		return ((Number) post(ERP + "/inventory/receipts", who, body).get("id")).longValue();
	}

	/**
	 * Stock received on the receipts screen is opening stock with no purchase bill, so a shortage asks for the input tax
	 * credit taken on it (GST fix plan E1); these batches had none.
	 */
	private static Map<String, Object> adjustment(Long batch, int quantity, String reason) {
		return new HashMap<>(Map.of("batchId", batch, "quantity", quantity, "reasonCode", reason,
				"openingItc", Map.of("cgst", 0, "sgst", 0, "igst", 0)));
	}

	private HttpHeaders employee(Pharmacy p, String roleCode) {
		Long role = getList(ERP + "/roles", p.owner()).stream().filter(r -> roleCode.equals(r.get("code")))
				.map(r -> ((Number) r.get("id")).longValue()).findFirst().orElseThrow();
		Employee e = addEmployee(p.businessId(), p.code());
		post(ERP + "/employees/assignments", p.owner(), Map.of("userId", e.userId(), "branchId", p.businessId(), "roleId", role));
		return inBranch(e.headers(), p.businessId());
	}

	private ResponseEntity<List<Map<String, Object>>> page(HttpHeaders who, String query) {
		ResponseEntity<List<Map<String, Object>>> r = rest.exchange(java.net.URI.create(rest.getRootUri() + EXPIRY + query),
				HttpMethod.GET, new HttpEntity<>(who), new ParameterizedTypeReference<List<Map<String, Object>>>() {
				});
		assertEquals(HttpStatus.OK, r.getStatusCode(), String.valueOf(r.getBody()));
		return r;
	}

	private List<Object> found(HttpHeaders who, String query) {
		List<Object> numbers = page(who, query).getBody().stream().map(r -> r.get("batchNo")).toList();
		assertTrue(numbers.size() <= 25);
		return numbers;
	}

	private int onHand(Long batch) {
		return jdbc.queryForObject("select on_hand from lylac_erp.erp_inventory_balance where batch_id = ?", Integer.class, batch);
	}

	private int count(String from) {
		return jdbc.queryForObject("select count(*) from lylac_erp." + from, Integer.class);
	}
}
