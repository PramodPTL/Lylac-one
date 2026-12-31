package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import com.lylac.erp.jobs.application.JobService;
import com.lylac.erp.jobs.application.JobWorker;

/**
 * Hardening V12.2: what happens when things run at once or fail. Two counters selling the last units,
 * a payment retried in parallel with the same key, two payments allocated to one invoice at once, an
 * import committed twice at once, and a background job that keeps failing.
 */
class ErpConcurrencyFailureTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final String SALES = ERP + "/sales";

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private JobWorker worker;

	@Autowired
	private JobService jobs;

	@Test
	void twoCountersSellingTheLastUnitsNeverSellThemTwice() throws Exception {
		Pharmacy p = ready("CCS");
		Integer branch = p.businessId();
		Employee second = addEmployee(branch, p.code());
		post(ERP + "/employees/assignments", p.owner(), Map.of("userId", second.userId(), "branchId", branch,
				"roleId", roleId(p, "CASHIER")));
		Long product = newProduct(p, unique("cc"), 0, "30049099", 12.0);
		Long s1 = id(post(SALES + "/pos/sessions", p.owner(), Map.of("counterName", "Counter 1", "openingFloat", 0)));
		Long s2 = id(post(SALES + "/pos/sessions", second.headers(), Map.of("counterName", "Counter 2", "openingFloat", 0)));
		for (int round = 0; round < 5; round++) {
			post(ERP + "/inventory/receipts", p.owner(), Map.of("productId", product, "batchNo", "R" + round, "expiryDate",
					LocalDate.now().plusYears(1).toString(), "quantity", 5, "purchaseCost", 10, "sellingPrice", 20, "mrp", 25));
			Map<String, Object> line = Map.of("productId", product, "quantity", 3, "discountPercent", 0);
			Object total = post(SALES + "/pos/quote", p.owner(), Map.of("lines", List.of(line))).get("grandTotal");
			List<Integer> codes = together(
					() -> postStatus(SALES + "/pos/sales", p.owner(), sale(s1, line, total)),
					() -> postStatus(SALES + "/pos/sales", second.headers(), sale(s2, line, total)));
			assertEquals(1, codes.stream().filter(c -> c == 200).count(), "round " + round + ": " + codes);
			assertEquals(1, codes.stream().filter(c -> c == 409).count(), "round " + round + ": " + codes);
			assertEquals(2, jdbc.queryForObject("select sum(on_hand) from lylac_erp.erp_inventory_balance where product_id = ?",
					Integer.class, product), "round " + round);
			// sell the rest so the next round starts at the same place
			Map<String, Object> rest = Map.of("productId", product, "quantity", 2, "discountPercent", 0);
			Object t = post(SALES + "/pos/quote", p.owner(), Map.of("lines", List.of(rest))).get("grandTotal");
			post(SALES + "/pos/sales", p.owner(), sale(s1, rest, t));
		}
		assertEquals(0, jdbc.queryForObject("select count(*) from lylac_erp.erp_inventory_balance where on_hand < 0 or reserved < 0",
				Integer.class));
	}

	@Test
	void aPaymentRetriedInParallelIsRecordedOnceAndTwoPaymentsNeverOverAllocateAnInvoice() throws Exception {
		Pharmacy p = ready("CCP");
		setting(p, "creditSalesEnabled", true);
		Long product = newProduct(p, unique("cp"), 0, "30049099", 12.0);
		post(ERP + "/inventory/receipts", p.owner(), Map.of("productId", product, "batchNo", "P1", "expiryDate",
				LocalDate.now().plusYears(1).toString(), "quantity", 50, "purchaseCost", 10, "sellingPrice", 100, "mrp", 120));
		Map<String, Object> c = new HashMap<>(Map.of("name", "Clinic", "creditAllowed", true, "creditLimit", 5000, "creditDays", 30));
		Long customer = id(post(SALES + "/customers", p.owner(), c));
		Long session = id(post(SALES + "/pos/sessions", p.owner(), Map.of("counterName", "C", "openingFloat", 0)));
		Map<String, Object> line = Map.of("productId", product, "quantity", 3, "discountPercent", 0);
		Object total = post(SALES + "/pos/quote", p.owner(), Map.of("customerId", customer, "lines", List.of(line))).get("grandTotal");
		Map<String, Object> sale = sale(session, line, total);
		sale.put("customerId", customer);
		sale.put("payments", List.of(Map.of("method", "CREDIT", "amount", total)));
		long invoice = id(post(SALES + "/pos/sales", p.owner(), sale));
		BigDecimal due = new BigDecimal(String.valueOf(total));
		Long cash = getList(ERP + "/payments/accounts", p.owner()).stream().filter(x -> "CASH".equals(x.get("kind")))
				.map(x -> ((Number) x.get("id")).longValue()).findFirst().orElseThrow();

		// the same receipt sent twice at once, with one key
		HttpHeaders keyed = new HttpHeaders();
		keyed.putAll(p.owner());
		keyed.set("Idempotency-Key", "retry-" + unique("k"));
		Map<String, Object> receipt = Map.of("direction", "IN", "partyType", "CUSTOMER", "partyId", customer,
				"cashBankAccountId", cash, "method", "CASH", "amount", 100);
		List<ResponseEntity<Map>> answers = togetherBodies(
				() -> rest.exchange(ERP + "/payments", HttpMethod.POST, new HttpEntity<>(receipt, keyed), Map.class),
				() -> rest.exchange(ERP + "/payments", HttpMethod.POST, new HttpEntity<>(receipt, keyed), Map.class));
		assertEquals(1, jdbc.queryForObject("select count(*) from lylac_erp.erp_payment where business_id = ? and idempotency_key = ?",
				Integer.class, p.businessId(), keyed.getFirst("Idempotency-Key")));
		assertTrue(answers.stream().anyMatch(r -> r.getStatusCode().value() == 200), answers.toString());
		assertTrue(answers.stream().noneMatch(r -> r.getStatusCode().value() >= 500), answers.toString());

		// two payments, each big enough for the whole bill, allocated to it at the same moment
		Long one = id(post(ERP + "/payments", p.owner(), Map.of("direction", "IN", "partyType", "CUSTOMER", "partyId", customer,
				"cashBankAccountId", cash, "method", "CASH", "amount", due)));
		Long two = id(post(ERP + "/payments", p.owner(), Map.of("direction", "IN", "partyType", "CUSTOMER", "partyId", customer,
				"cashBankAccountId", cash, "method", "CASH", "amount", due)));
		List<Map<String, Object>> alloc = List.of(Map.of("documentId", invoice, "amount", due));
		List<Integer> codes = together(() -> postStatus(ERP + "/payments/" + one + "/allocations", p.owner(), alloc),
				() -> postStatus(ERP + "/payments/" + two + "/allocations", p.owner(), alloc));
		assertEquals(1, codes.stream().filter(x -> x == 200).count(), codes.toString());
		BigDecimal allocated = jdbc.queryForObject("select coalesce(sum(amount), 0) from lylac_erp.erp_payment_allocation "
				+ "where business_id = ? and document_id = ?", BigDecimal.class, p.businessId(), invoice);
		assertEquals(0, due.compareTo(allocated), "allocated " + allocated + " of " + due);
	}

	@Test
	void anImportCommittedTwiceAtOnceGoesInOnce() throws Exception {
		Pharmacy p = ready("CCI");
		Map<String, Object> job = post(ERP + "/imports", p.owner(), Map.of("kind", "CUSTOMERS", "fileName", "customers.csv", "content",
				"name,phone\nParallel One,9000000001\nParallel Two,9000000002\n"));
		assertEquals("VALID", job.get("status"));
		List<Integer> codes = together(() -> postStatus(ERP + "/imports/" + id(job) + "/commit", p.owner(), Map.of()),
				() -> postStatus(ERP + "/imports/" + id(job) + "/commit", p.owner(), Map.of()));
		assertEquals(List.of(200, 409), codes.stream().sorted().toList());
		assertEquals(1, jdbc.queryForObject("select count(*) from lylac_erp.erp_customer_account where business_id = ? "
				+ "and name = 'Parallel One'", Integer.class, p.businessId()));
	}

	@Test
	void aFailingJobIsRetriedWithBackOffAndThenStops() {
		Pharmacy p = ready("CCJ");
		Long jobId = jobs.enqueue("DOCUMENT_PDF", "999999999", unique("failing-job"), p.businessId(), null).getId();
		for (int attempt = 1; attempt <= 5; attempt++) {
			jdbc.update("update lylac_erp.erp_background_job set next_run_at = now() - interval '1 second' where id = ?", jobId);
			worker.runOnce();
			Map<String, Object> row = jdbc.queryForMap("select status, attempts, next_run_at, last_error from "
					+ "lylac_erp.erp_background_job where id = ?", jobId);
			assertEquals(attempt, ((Number) row.get("attempts")).intValue());
			assertTrue(String.valueOf(row.get("last_error")).contains("No document"), String.valueOf(row.get("last_error")));
			if (attempt < 5) {
				assertEquals("PENDING", row.get("status"));
				// back-off grows: 1, 2, 4, 8 minutes
				long waitSeconds = jdbc.queryForObject("select extract(epoch from next_run_at - now())::bigint from "
						+ "lylac_erp.erp_background_job where id = ?", Long.class, jobId);
				assertTrue(waitSeconds > (60L << (attempt - 1)) - 10, "attempt " + attempt + " waits " + waitSeconds + "s");
				// and it does not run again before then
				worker.runOnce();
				assertEquals(attempt, jdbc.queryForObject("select attempts from lylac_erp.erp_background_job where id = ?",
						Integer.class, jobId));
			} else {
				assertEquals("FAILED", row.get("status"));
			}
		}
		worker.runOnce();
		assertEquals(5, jdbc.queryForObject("select attempts from lylac_erp.erp_background_job where id = ?", Integer.class, jobId));
	}

	/** Audit LYL-BE-002: a job finds records only in its own business, whatever id its payload holds. */
	@Test
	void aJobNeverTouchesAnotherBusinesssRecords() {
		Pharmacy a = ready("JIA");
		Pharmacy b = ready("JIB");
		Long document = jdbc.queryForObject("insert into lylac_erp.erp_document (business_id, created_at, branch_id, doc_type, source_type, "
				+ "source_id, number, doc_date, amount, content, content_hash, pdf_status, print_count) values (?, now(), ?, 'SALES_INVOICE', 'TEST', 1, ?, "
				+ "current_date, 0, '{}', 'x', 'PENDING', 0) returning id", Long.class, a.businessId(), a.businessId(), unique("D"));
		Long export = jdbc.queryForObject("insert into lylac_erp.erp_report_export (business_id, created_at, branch_id, report_key, format, "
				+ "date_from, date_to, status, row_count) values (?, now(), ?, 'PURCHASES_BY_SUPPLIER', 'csv', current_date, current_date, "
				+ "'PENDING', 0) returning id", Long.class, a.businessId(), a.businessId());
		Map<String, Object> before = jobRows(document, export);

		assertTrue(runJob("DOCUMENT_PDF", document, b).contains("No document"));
		assertTrue(runJob("REPORT_EXPORT", export, b).contains("No export"));
		assertEquals(before, jobRows(document, export), "a job of B changed a record of A");

		// the same jobs in A's own business do find them, so the refusals above are about the business
		assertFalse(runJob("DOCUMENT_PDF", document, a).contains("No document"));
		assertEquals("null", runJob("REPORT_EXPORT", export, a));
		assertEquals("READY", jobRows(document, export).get("export_status"));
	}

	private String runJob(String type, Long recordId, Pharmacy as) {
		Long job = jobs.enqueue(type, String.valueOf(recordId), unique("isolation-job"), as.businessId(), null).getId();
		worker.runOnce();
		Map<String, Object> row = jdbc.queryForMap("select attempts, last_error from lylac_erp.erp_background_job where id = ?", job);
		assertTrue(((Number) row.get("attempts")).intValue() > 0, "the job ran");
		return String.valueOf(row.get("last_error"));
	}

	private Map<String, Object> jobRows(Long document, Long export) {
		return jdbc.queryForMap("select d.pdf_status, d.pdf_error, d.pdf is null as no_pdf, e.status as export_status, e.error, "
				+ "e.data is null as no_data, e.finished_at from lylac_erp.erp_document d, lylac_erp.erp_report_export e "
				+ "where d.id = ? and e.id = ?", document, export);
	}

	// ---------------------------------------------------------------- helpers

	@SafeVarargs
	private static List<Integer> together(Callable<Integer>... tasks) throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(tasks.length);
		CountDownLatch start = new CountDownLatch(1);
		List<Future<Integer>> futures = new ArrayList<>();
		for (Callable<Integer> t : tasks) {
			futures.add(pool.submit(() -> {
				start.await();
				return t.call();
			}));
		}
		start.countDown();
		List<Integer> out = new ArrayList<>();
		for (Future<Integer> f : futures) {
			out.add(f.get(60, TimeUnit.SECONDS));
		}
		pool.shutdown();
		return out;
	}

	@SafeVarargs
	private static List<ResponseEntity<Map>> togetherBodies(Callable<ResponseEntity<Map>>... tasks) throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(tasks.length);
		CountDownLatch start = new CountDownLatch(1);
		List<Future<ResponseEntity<Map>>> futures = new ArrayList<>();
		for (Callable<ResponseEntity<Map>> t : tasks) {
			futures.add(pool.submit(() -> {
				start.await();
				return t.call();
			}));
		}
		start.countDown();
		List<ResponseEntity<Map>> out = new ArrayList<>();
		for (Future<ResponseEntity<Map>> f : futures) {
			out.add(f.get(60, TimeUnit.SECONDS));
		}
		pool.shutdown();
		return out;
	}

	private int postStatus(String url, HttpHeaders who, Object body) {
		return rest.exchange(url, HttpMethod.POST, new HttpEntity<>(body, who), String.class).getStatusCode().value();
	}

	private static Map<String, Object> sale(Long session, Map<String, Object> line, Object total) {
		Map<String, Object> s = new HashMap<>();
		s.put("idempotencyKey", unique("bill"));
		s.put("sessionId", session);
		s.put("lines", List.of(line));
		s.put("payments", List.of(Map.of("method", "CASH", "amount", total)));
		return s;
	}

	private Pharmacy ready(String prefix) {
		Pharmacy p = activatedPharmacy(prefix);
		registerGst(p, "REGULAR", "08");
		post(ERP + "/inventory/activation", p.owner(), null);
		return p;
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

	private static long id(Map<String, Object> m) {
		return ((Number) m.get("id")).longValue();
	}
}
