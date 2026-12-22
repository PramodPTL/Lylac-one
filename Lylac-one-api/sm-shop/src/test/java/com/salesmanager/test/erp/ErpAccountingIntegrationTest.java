package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.inventory.application.InventoryService;

import tools.jackson.databind.ObjectMapper;

/**
 * Phase 3 acceptance criteria (implementation-plan.md, phase 3: accounting core) on PostgreSQL:
 * balanced entries only (service and database), posted entries immutable, reversal nets to zero,
 * closed periods refuse postings, trial balance balances after random postings, books isolated, and
 * stock valued at batch cost (D25).
 */
class ErpAccountingIntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final String ACC = ERP + "/accounting";
	private static final ObjectMapper JSON = new ObjectMapper();

	@Autowired
	private JdbcTemplate jdbc;
	@Autowired
	private InventoryService inventory;

	@Test
	void activationCreatesTheBookChartRulesAndThisYearsMonths() {
		Pharmacy p = activatedPharmacy("BOOK");
		List<Map<String, Object>> accounts = getList(ACC + "/accounts", p.owner());
		assertTrue(accounts.size() >= 28, "standard chart: " + accounts.size());
		assertTrue(accounts.stream().anyMatch(a -> "1300".equals(a.get("code")) && "STOCK".equals(a.get("controlRole"))));
		String scheme = (String) get(ERP + "/configuration", p.owner()).get("gstScheme");
		boolean outputGst = accounts.stream().anyMatch(a -> "2200".equals(a.get("code")));
		assertEquals("REGULAR".equals(scheme), outputGst, "only the regular scheme has output GST accounts (" + scheme + ")");
		List<Map<String, Object>> rules = getList(ACC + "/posting-rules", p.owner());
		assertTrue(rules.stream().anyMatch(r -> "COGS".equals(r.get("role")) && "5100".equals(r.get("accountCode"))));
		List<Map<String, Object>> periods = getList(ACC + "/periods", p.owner());
		assertEquals(12, periods.size());
		assertEquals("OPEN", periods.get(0).get("status"));
		assertEquals(4, LocalDate.parse((String) periods.get(0).get("startDate")).getMonthValue(), "April to March");
	}

	@Test
	void aBalancedManualJournalPostsAndAnUnbalancedOneIsRefused() {
		Pharmacy p = activatedPharmacy("MJ");
		Map<String, Long> code = accountIds(p);
		Map<String, Object> entry = post(ACC + "/journals", p.owner(), journal("Owner brings in cash",
				line(code.get("1100"), 5000, 0), line(code.get("3100"), 0, 5000)));
		assertEquals("POSTED", entry.get("status"));
		assertTrue(String.valueOf(entry.get("number")).contains("/JV/"), entry.toString());

		assertEquals(400, status(HttpMethod.POST, ACC + "/journals", p.owner(), journal("Wrong",
				line(code.get("1100"), 100, 0), line(code.get("3100"), 0, 99))));
		assertEquals(400, status(HttpMethod.POST, ACC + "/journals", p.owner(), journal("One line",
				line(code.get("1100"), 100, 0))));
		// control accounts are kept by documents only
		assertEquals(400, status(HttpMethod.POST, ACC + "/journals", p.owner(), journal("Stock by hand",
				line(code.get("1300"), 100, 0), line(code.get("3100"), 0, 100))));
		assertEquals(1, getList(ACC + "/journals", p.owner()).size());
	}

	@Test
	void theDatabaseRefusesAnUnbalancedOrChangedEntry() {
		Pharmacy p = activatedPharmacy("DBJ");
		Map<String, Long> code = accountIds(p);
		Map<String, Object> entry = post(ACC + "/journals", p.owner(), journal("Rent paid",
				line(code.get("5400"), 1200, 0), line(code.get("1110"), 0, 1200)));
		long entryId = ((Number) entry.get("id")).longValue();

		// an extra line written straight into the database breaks the balance and is refused at commit
		assertThrows(Exception.class, () -> new TransactionTemplate(transactionManager).executeWithoutResult(s -> jdbc.update(
				"insert into lylac_erp.erp_journal_line (entry_id, business_id, line_no, account_id, branch_id, debit, credit) "
						+ "values (?, ?, 9, ?, ?, 10, 0)", entryId, p.businessId(), code.get("5400"), p.businessId())));
		assertThrows(Exception.class, () -> jdbc.update("update lylac_erp.erp_journal_line set debit = 1 where entry_id = ?", entryId));
		assertThrows(Exception.class, () -> jdbc.update("delete from lylac_erp.erp_journal_line where entry_id = ?", entryId));
		assertThrows(Exception.class, () -> jdbc.update("update lylac_erp.erp_journal_entry set total = 1 where id = ?", entryId));
		assertThrows(Exception.class, () -> jdbc.update("delete from lylac_erp.erp_journal_entry where id = ?", entryId));
		assertEquals(2, jdbc.queryForObject("select count(*) from lylac_erp.erp_journal_line where entry_id = ?",
				Integer.class, entryId));
	}

	@Test
	void aReversalNetsToZeroAndHappensOnce() {
		Pharmacy p = activatedPharmacy("REV");
		Map<String, Long> code = accountIds(p);
		Map<String, Object> entry = post(ACC + "/journals", p.owner(), journal("Electricity bill",
				line(code.get("5420"), 850.50, 0), line(code.get("1100"), 0, 850.50)));
		long id = ((Number) entry.get("id")).longValue();
		Map<String, Object> reversal = post(ACC + "/journals/" + id + "/reverse", p.owner(), Map.of("reason", "Entered twice"));
		assertEquals(id, ((Number) reversal.get("reversalOfId")).longValue());

		Map<String, Object> tb = get(ACC + "/trial-balance", p.owner());
		assertTrue(rows(tb).stream().allMatch(r -> new BigDecimal(String.valueOf(r.get("balanceDebit"))).signum() == 0
				&& new BigDecimal(String.valueOf(r.get("balanceCredit"))).signum() == 0), tb.toString());
		assertEquals("REVERSED", get(ACC + "/journals/" + id, p.owner()).get("status"));
		assertEquals(409, status(HttpMethod.POST, ACC + "/journals/" + id + "/reverse", p.owner(), Map.of("reason", "again")));
		long reversalId = ((Number) reversal.get("id")).longValue();
		assertEquals(409, status(HttpMethod.POST, ACC + "/journals/" + reversalId + "/reverse", p.owner(),
				Map.of("reason", "undo")));
	}

	@Test
	void aClosedMonthRefusesPostingsAndMonthsCloseInOrder() {
		Pharmacy p = activatedPharmacy("PER");
		Map<String, Long> code = accountIds(p);
		List<Map<String, Object>> periods = getList(ACC + "/periods", p.owner());
		LocalDate today = LocalDate.now();
		int current = -1;
		for (int i = 0; i < periods.size(); i++) {
			if (!LocalDate.parse((String) periods.get(i).get("startDate")).isAfter(today)
					&& !LocalDate.parse((String) periods.get(i).get("endDate")).isBefore(today)) {
				current = i;
			}
		}
		long currentId = ((Number) periods.get(current).get("id")).longValue();
		if (current > 0) {
			assertEquals(409, status(HttpMethod.POST, ACC + "/periods/" + currentId + "/close", p.owner(), null),
					"earlier months must close first");
		}
		for (int i = 0; i <= current; i++) {
			post(ACC + "/periods/" + ((Number) periods.get(i).get("id")).longValue() + "/close", p.owner(), null);
		}
		Map<String, Object> rent = journal("Rent", line(code.get("5400"), 100, 0), line(code.get("1100"), 0, 100));
		assertEquals(409, status(HttpMethod.POST, ACC + "/journals", p.owner(), rent));
		// the database refuses it too, even if the service were bypassed
		assertThrows(Exception.class, () -> new TransactionTemplate(transactionManager).executeWithoutResult(s -> {
			Long book = jdbc.queryForObject("select id from lylac_erp.erp_accounting_book where business_id = ?", Long.class,
					p.businessId());
			Long entry = jdbc.queryForObject("insert into lylac_erp.erp_journal_entry (business_id, created_at, book_id, "
					+ "branch_id, period_id, number, entry_date, source_type, total, status) values (?, now(), ?, ?, ?, "
					+ "'X/1', current_date, 'MANUAL', 5, 'POSTED') returning id", Long.class, p.businessId(), book,
					p.businessId(), currentId);
			jdbc.update("insert into lylac_erp.erp_journal_line (entry_id, business_id, line_no, account_id, branch_id, "
					+ "debit, credit) values (?, ?, 1, ?, ?, 5, 0), (?, ?, 2, ?, ?, 0, 5)", entry, p.businessId(),
					code.get("5400"), p.businessId(), entry, p.businessId(), code.get("1100"), p.businessId());
		}));

		if (current > 0) {
			long earlier = ((Number) periods.get(current - 1).get("id")).longValue();
			assertEquals(409, status(HttpMethod.POST, ACC + "/periods/" + earlier + "/reopen", p.owner(), null),
					"only the latest closed month reopens");
		}
		post(ACC + "/periods/" + currentId + "/reopen", p.owner(), null);
		post(ACC + "/journals", p.owner(), rent);
	}

	@Test
	void theTrialBalanceBalancesAfterRandomPostingsInTwoBranches() throws Exception {
		Pharmacy p = activatedPharmacy("TB");
		Integer second = addBranch(p, "Second branch");
		Map<String, Long> code = accountIds(p);
		List<Long> usable = List.of(code.get("1100"), code.get("1110"), code.get("1120"), code.get("3100"),
				code.get("4400"), code.get("5400"), code.get("5410"), code.get("5420"), code.get("5430"), code.get("2400"));
		Random random = new Random(20261222L);
		Map<Long, BigDecimal> net = new HashMap<>();
		Map<Long, BigDecimal> netSecond = new HashMap<>();
		for (int n = 0; n < 120; n++) {
			Integer branch = n % 3 == 0 ? second : p.businessId();
			int legs = 2 + random.nextInt(3);
			List<Map<String, Object>> lines = new ArrayList<>();
			BigDecimal debitTotal = BigDecimal.ZERO;
			for (int i = 0; i < legs - 1; i++) {
				BigDecimal amount = BigDecimal.valueOf(1 + random.nextInt(100_000), 2);
				Long account = usable.get(random.nextInt(usable.size()));
				lines.add(line(account, amount.doubleValue(), 0));
				debitTotal = debitTotal.add(amount);
				net.merge(account, amount, BigDecimal::add);
				if (branch.equals(second)) {
					netSecond.merge(account, amount, BigDecimal::add);
				}
			}
			Long creditAccount = usable.get(random.nextInt(usable.size()));
			lines.add(line(creditAccount, 0, debitTotal.doubleValue()));
			net.merge(creditAccount, debitTotal.negate(), BigDecimal::add);
			if (branch.equals(second)) {
				netSecond.merge(creditAccount, debitTotal.negate(), BigDecimal::add);
			}
			post(ACC + "/journals", inBranch(p.owner(), branch), Map.of("narration", "Random " + n, "lines", lines));
		}

		Map<String, Object> tb = get(ACC + "/trial-balance", p.owner());
		assertEquals(0, new BigDecimal(String.valueOf(tb.get("totalDebit")))
				.compareTo(new BigDecimal(String.valueOf(tb.get("totalCredit")))), tb.toString());
		for (Map<String, Object> row : rows(tb)) {
			Long account = ((Number) row.get("accountId")).longValue();
			BigDecimal shown = new BigDecimal(String.valueOf(row.get("balanceDebit")))
					.subtract(new BigDecimal(String.valueOf(row.get("balanceCredit"))));
			assertEquals(0, net.getOrDefault(account, BigDecimal.ZERO).compareTo(shown), "account " + row.get("code"));
		}
		// the second branch on its own balances too (D24: branch figures from one book)
		Map<String, Object> branchTb = get(ACC + "/trial-balance?branchOnly=true", inBranch(p.owner(), second));
		assertEquals(0, new BigDecimal(String.valueOf(branchTb.get("totalDebit")))
				.compareTo(new BigDecimal(String.valueOf(branchTb.get("totalCredit")))));
		for (Map<String, Object> row : rows(branchTb)) {
			Long account = ((Number) row.get("accountId")).longValue();
			BigDecimal shown = new BigDecimal(String.valueOf(row.get("balanceDebit")))
					.subtract(new BigDecimal(String.valueOf(row.get("balanceCredit"))));
			assertEquals(0, netSecond.getOrDefault(account, BigDecimal.ZERO).compareTo(shown));
		}
		// the ledger of one account ends at its trial balance figure
		Long cash = code.get("1100");
		Map<String, Object> ledger = get(ACC + "/ledger/" + cash + "?from=" + LocalDate.now().minusYears(1), p.owner());
		assertEquals(0, net.getOrDefault(cash, BigDecimal.ZERO).compareTo(new BigDecimal(String.valueOf(ledger.get("closing")))));
	}

	@Test
	void oneBusinessNeverSeesAnotherBusinessesBook() {
		Pharmacy a = activatedPharmacy("BKA");
		Pharmacy b = activatedPharmacy("BKB");
		Map<String, Long> codeA = accountIds(a);
		Map<String, Object> entry = post(ACC + "/journals", a.owner(), journal("A's rent",
				line(codeA.get("5400"), 700, 0), line(codeA.get("1100"), 0, 700)));
		long id = ((Number) entry.get("id")).longValue();

		assertEquals(404, status(HttpMethod.GET, ACC + "/journals/" + id, b.owner(), null));
		assertEquals(404, status(HttpMethod.POST, ACC + "/journals/" + id + "/reverse", b.owner(), Map.of("reason", "x")));
		assertEquals(404, status(HttpMethod.GET, ACC + "/ledger/" + codeA.get("1100"), b.owner(), null));
		// B cannot post to A's accounts either
		Map<String, Long> codeB = accountIds(b);
		assertEquals(404, status(HttpMethod.POST, ACC + "/journals", b.owner(), journal("Sneaky",
				line(codeA.get("5400"), 1, 0), line(codeB.get("1100"), 0, 1))));
		assertTrue(getList(ACC + "/journals", b.owner()).isEmpty());
		assertTrue(rows(get(ACC + "/trial-balance", b.owner())).isEmpty());
	}

	@Test
	void staffSeeOnlyWhatTheirRoleAllows() {
		Pharmacy p = activatedPharmacy("ACR");
		Employee cashier = addEmployee(p.businessId(), p.code());
		Employee manager = addEmployee(p.businessId(), p.code());
		post(ERP + "/employees/assignments", p.owner(), Map.of("userId", cashier.userId(), "branchId", p.businessId(),
				"roleId", roleId(p, "CASHIER")));
		post(ERP + "/employees/assignments", p.owner(), Map.of("userId", manager.userId(), "branchId", p.businessId(),
				"roleId", roleId(p, "MANAGER")));
		HttpHeaders c = inBranch(cashier.headers(), p.businessId());
		HttpHeaders m = inBranch(manager.headers(), p.businessId());
		assertEquals(403, status(HttpMethod.GET, ACC + "/trial-balance", c, null));
		assertEquals(200, status(HttpMethod.GET, ACC + "/trial-balance", m, null));
		Long period = ((Number) getList(ACC + "/periods", m).get(0).get("id")).longValue();
		assertEquals(403, status(HttpMethod.POST, ACC + "/periods/" + period + "/close", m, null),
				"closing months is for the owner");
	}

	@Test
	void stockIsValuedAtBatchCostAsItMoves() throws Exception {
		Pharmacy p = activatedPharmacy("VAL");
		Long product = createProduct(p, unique("val"), 7);
		post(ERP + "/inventory/activation", p.owner(), null);
		Map<String, Long> code = accountIds(p);
		// opening stock has no cost yet, so nothing is valued
		assertEquals(0, stockBalance(p, code).signum());

		// the pharmacy fills in the opening batch's cost: 7 units at 3.00
		Map<String, Object> opening = getList(ERP + "/inventory/batches", p.owner()).get(0);
		ResponseEntity<String> r = exchange(HttpMethod.PUT, ERP + "/inventory/batches/" + opening.get("id"), p.owner(),
				Map.of("purchaseCost", 3, "batchNo", "B-OPEN-1", "expiryDate", LocalDate.now().plusYears(1).toString()),
				String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
		assertEquals(0, new BigDecimal("21.00").compareTo(stockBalance(p, code)));

		// once its details are complete the cost is fixed
		assertEquals(409, status(HttpMethod.PUT, ERP + "/inventory/batches/" + opening.get("id"), p.owner(),
				Map.of("purchaseCost", 4)));

		// 10 more at 2.50, then 2 counted missing from the opening batch, then 4 sold first-expiry-first
		Map<String, Object> receipt = new HashMap<>();
		receipt.put("productId", product);
		receipt.put("batchNo", "B2");
		receipt.put("expiryDate", LocalDate.now().plusYears(2).toString());
		receipt.put("quantity", 10);
		receipt.put("purchaseCost", 2.5);
		receipt.put("sellingPrice", 4);
		receipt.put("mrp", 5);
		post(ERP + "/inventory/receipts", p.owner(), receipt);
		post(ERP + "/inventory/adjustments", p.owner(), Map.of("batchId", opening.get("id"), "quantity", -2,
				"reason", "Damaged"));
		ErpContext system = ErpContext.system(p.businessId(), p.businessId());
		var made = ErpContextHolder.callAs(system, () -> inventory.reserve(product, 4, 990_001L, null));
		made.forEach(x -> ErpContextHolder.runAs(system, () -> inventory.consume(x)));

		// stock account = value of what is left: (7 - 2 - 4) x 3.00 + 10 x 2.50 = 28.00
		assertEquals(0, new BigDecimal("28.00").compareTo(stockBalance(p, code)), stockBalance(p, code).toString());
		assertEquals(0, new BigDecimal("12.00").compareTo(accountBalance(p, code.get("5100"))), "cost of goods sold");
		assertEquals(0, new BigDecimal("6.00").compareTo(accountBalance(p, code.get("5210"))), "count difference");
		BigDecimal valued = jdbc.queryForObject("select coalesce(sum((b.on_hand + b.quarantined) * t.purchase_cost), 0) "
				+ "from lylac_erp.erp_inventory_balance b join lylac_erp.erp_inventory_batch t on t.id = b.batch_id "
				+ "where b.business_id = ?", BigDecimal.class, p.businessId());
		assertEquals(0, valued.compareTo(stockBalance(p, code)), "stock account equals the batches' value");
		Map<String, Object> tb = get(ACC + "/trial-balance", p.owner());
		assertEquals(0, new BigDecimal(String.valueOf(tb.get("totalDebit")))
				.compareTo(new BigDecimal(String.valueOf(tb.get("totalCredit")))));
	}

	// ---- helpers ----

	private Map<String, Long> accountIds(Pharmacy p) {
		Map<String, Long> out = new HashMap<>();
		for (Map<String, Object> a : getList(ACC + "/accounts", p.owner())) {
			out.put((String) a.get("code"), ((Number) a.get("id")).longValue());
		}
		return out;
	}

	private static Map<String, Object> line(Long account, double debit, double credit) {
		Map<String, Object> l = new HashMap<>();
		l.put("accountId", account);
		l.put("debit", debit);
		l.put("credit", credit);
		return l;
	}

	@SafeVarargs
	private static Map<String, Object> journal(String narration, Map<String, Object>... lines) {
		return Map.of("narration", narration, "lines", List.of(lines));
	}

	@SuppressWarnings("unchecked")
	private static List<Map<String, Object>> rows(Map<String, Object> tb) {
		return (List<Map<String, Object>>) tb.get("rows");
	}

	private BigDecimal stockBalance(Pharmacy p, Map<String, Long> code) {
		return accountBalance(p, code.get("1300"));
	}

	private BigDecimal accountBalance(Pharmacy p, Long account) {
		return jdbc.queryForObject("select coalesce(sum(debit - credit), 0) from lylac_erp.erp_journal_line "
				+ "where business_id = ? and account_id = ?", BigDecimal.class, p.businessId(), account);
	}

	private Long roleId(Pharmacy p, String code) {
		return getList(ERP + "/roles", p.owner()).stream().filter(r -> code.equals(r.get("code")))
				.map(r -> ((Number) r.get("id")).longValue()).findFirst().orElseThrow();
	}

	private Long createProduct(Pharmacy p, String sku, int quantity) throws Exception {
		Map<String, Object> product = new HashMap<>();
		product.put("sku", sku);
		product.put("available", true);
		product.put("visible", true);
		product.put("price", 25);
		product.put("quantity", quantity);
		product.put("descriptions", List.of(Map.of("language", "en", "name", "Medicine " + sku)));
		product.put("inventory", Map.of("sku", sku, "quantity", quantity,
				"price", Map.of("defaultPrice", true, "price", 25)));
		product.put("productSpecifications", Map.of("manufacturer", "DEFAULT"));
		ResponseEntity<String> r = exchange(HttpMethod.POST, "/api/v1/private/product?store=" + p.code(), p.owner(),
				product, String.class);
		assertEquals(HttpStatus.CREATED, r.getStatusCode(), r.getBody());
		return JSON.readTree(r.getBody()).get("id").asLong();
	}
}
