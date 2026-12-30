package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import com.lylac.erp.payments.application.ExpenseService;

/**
 * Phase 7 acceptance criteria (implementation-plan.md, phase 7: payments, cash and bank, expenses) on
 * PostgreSQL: payment, allocation and journal are separate linked rows; allocating more than is open is
 * refused; replaying a payment with the same idempotency key creates nothing new; the daily cash closing
 * variance posts once; settlements, expenses and statements keep the books balanced; businesses are isolated.
 */
class ErpPaymentsIntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final String SALES = ERP + "/sales";
	private static final String PAY = ERP + "/payments";
	private static final String EXP = ERP + "/expenses";

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private ExpenseService expenseService;

	@Test
	void aReceiptSettlesCreditInvoicesAndNeverMoreThanIsOpen() {
		Pharmacy p = ready("RCPT");
		setting(p, "creditSalesEnabled", true);
		Long customer = creditCustomer(p, "Dr. Sameer Clinic", 1000);
		Long product = stocked(p, "rc");
		Long session = openSession(p.owner(), 0);
		Map<String, Object> inv = post(SALES + "/pos/sales", p.owner(), sale(session, customer, product, 3, "CREDIT", 336));
		long invoiceId = id(inv);
		Long cash = account(p, "CASH");

		Map<String, Object> receipt = post(PAY, p.owner(), payment("IN", "CUSTOMER", customer, cash, 300, null,
				List.of(Map.of("documentId", invoiceId, "amount", 300))));
		assertTrue(String.valueOf(receipt.get("number")).contains("/RCT/"));
		assertMoney("300.00", receipt.get("allocated"));
		// payment, allocation and journal entry are separate rows that point at each other
		long entry = ((Number) receipt.get("journalEntryId")).longValue();
		assertEquals("PAYMENT", jdbc.queryForObject("select source_type from lylac_erp.erp_journal_entry where id = ?",
				String.class, entry));
		assertEquals(1, jdbc.queryForObject("select count(*) from lylac_erp.erp_payment_allocation where payment_id = ?",
				Integer.class, id(receipt)));
		assertMoney("36.00", open(p, "CUSTOMER", customer).get(0).get("open"));

		// a second receipt cannot take more than the 36.00 still open
		Map<String, Object> second = post(PAY, p.owner(), payment("IN", "CUSTOMER", customer, cash, 100, null, null));
		assertEquals(409, status(HttpMethod.POST, PAY + "/" + id(second) + "/allocations", p.owner(),
				List.of(Map.of("documentId", invoiceId, "amount", 50))));
		Map<String, Object> allocated = post(PAY + "/" + id(second) + "/allocations", p.owner(),
				List.of(Map.of("documentId", invoiceId, "amount", 36)));
		assertMoney("64.00", allocated.get("unallocated"));
		assertTrue(open(p, "CUSTOMER", customer).isEmpty());
		// the 64.00 left over is an advance: the customer's account is in credit
		assertMoney("-64.00", partyBalance(p, "RECEIVABLE", "CUSTOMER", customer));
		// more than the payment itself cannot be allocated either
		assertEquals(409, status(HttpMethod.POST, PAY + "/" + id(second) + "/allocations", p.owner(),
				List.of(Map.of("documentId", invoiceId, "amount", 65))));

		// reversing the first receipt opens the invoice again and puts the customer back in debt
		Map<String, Object> reversed = post(PAY + "/" + id(receipt) + "/reverse", p.owner(), Map.of("reason", "Cheque bounced"));
		assertEquals("REVERSED", reversed.get("status"));
		assertMoney("300.00", open(p, "CUSTOMER", customer).get(0).get("open"));
		assertMoney("236.00", partyBalance(p, "RECEIVABLE", "CUSTOMER", customer));
		assertEquals(409, status(HttpMethod.POST, PAY + "/" + id(receipt) + "/reverse", p.owner(), Map.of("reason", "again")));
		assertTrialBalanceBalances(p);
	}

	@Test
	void replayingAPaymentWithTheSameKeyCreatesNothingNew() {
		Pharmacy p = ready("IDEM");
		Long supplier = supplier(p, "Marwar Pharma");
		Long bank = account(p, "BANK");
		HttpHeaders keyed = new HttpHeaders();
		keyed.putAll(p.owner());
		keyed.set("Idempotency-Key", "pay-2026-12-22-001");
		Map<String, Object> body = payment("OUT", "SUPPLIER", supplier, bank, 500, null, null);
		Map<String, Object> first = post(PAY, keyed, body);
		Map<String, Object> again = post(PAY, keyed, body);
		assertEquals(id(first), id(again));
		assertEquals(1, jdbc.queryForObject("select count(*) from lylac_erp.erp_payment where business_id = ?", Integer.class,
				p.businessId()));
		assertEquals(1, jdbc.queryForObject("select count(*) from lylac_erp.erp_journal_entry where business_id = ? "
				+ "and source_type = 'PAYMENT'", Integer.class, p.businessId()));
		// the supplier was paid in advance: the payable is in debit
		assertMoney("500.00", partyBalance(p, "PAYABLE", "SUPPLIER", supplier));
	}

	@Test
	void supplierPaymentsSettleReceivedBillsAndShowInTheAgeing() {
		Pharmacy p = ready("SUPP");
		Long product = newProduct(p, unique("sp"), 0, "30049099", 12.0);
		Long supplier = supplier(p, "Jodhpur Medical Agency");
		Map<String, Object> bill = post(ERP + "/purchasing/invoices", p.owner(), bill(supplier, "JMA-9", product));
		long billId = id(bill);
		post(ERP + "/purchasing/invoices/" + billId + "/receive", p.owner(), null);
		Long bank = account(p, "BANK");
		post(PAY, p.owner(), payment("OUT", "SUPPLIER", supplier, bank, 150, "BANK_TRANSFER",
				List.of(Map.of("documentId", billId, "amount", 150))));
		List<Map<String, Object>> open = open(p, "SUPPLIER", supplier);
		assertEquals(1, open.size());
		assertMoney("52.00", open.get(0).get("open"));
		List<Map<String, Object>> ageing = getList(PAY + "/ageing?partyType=SUPPLIER", p.owner());
		assertEquals(1, ageing.size());
		assertMoney("52.00", ageing.get(0).get("notDue"));
		assertMoney("52.00", ageing.get(0).get("total"));
		// 40 days on, the same bill is 10 days overdue
		List<Map<String, Object>> later = getList(PAY + "/ageing?partyType=SUPPLIER&asOf=" + LocalDate.now().plusDays(40),
				p.owner());
		assertMoney("52.00", later.get(0).get("days1to30"));
		assertMoney("-52.00", partyBalance(p, "PAYABLE", "SUPPLIER", supplier));
		assertTrialBalanceBalances(p);
	}

	@Test
	void theDailyCashCountPostsItsDifferenceOnce() {
		Pharmacy p = ready("CLOSE");
		Long product = stocked(p, "cl");
		Long session = openSession(p.owner(), 500);
		post(SALES + "/pos/sales", p.owner(), sale(session, null, product, 3, "CASH", 336));
		Map<String, Object> closed = post(SALES + "/pos/sessions/" + session + "/close", p.owner(), Map.of("countedCash", 830));
		assertMoney("836.00", closed.get("expectedCash"));
		assertMoney("-6.00", closed.get("variance"));
		assertMoney("6.00", roleBalance(p, "CASH_OVER_SHORT"));
		assertEquals(409, status(HttpMethod.POST, SALES + "/pos/sessions/" + session + "/count", p.owner(),
				Map.of("countedCash", 836)));
		assertEquals(1, jdbc.queryForObject("select count(*) from lylac_erp.erp_journal_entry where business_id = ? "
				+ "and source_type = 'CASH_CLOSING'", Integer.class, p.businessId()));

		// a session closed without a count is counted later, also once
		Long next = openSession(p.owner(), 0);
		post(SALES + "/pos/sales", p.owner(), sale(next, null, product, 1, "CASH", 112));
		post(SALES + "/pos/sessions/" + next + "/close", p.owner(), null);
		Map<String, Object> counted = post(SALES + "/pos/sessions/" + next + "/count", p.owner(), Map.of("countedCash", 115));
		assertMoney("3.00", counted.get("variance"));
		assertMoney("3.00", roleBalance(p, "CASH_OVER_SHORT"));
		assertEquals(409, status(HttpMethod.POST, SALES + "/pos/sessions/" + next + "/count", p.owner(),
				Map.of("countedCash", 112)));
		assertTrialBalanceBalances(p);
	}

	@Test
	void cardAndUpiSettleIntoTheBankLessChargesAndNewAccountsOpenOnce() {
		Pharmacy p = ready("SETL");
		Long product = stocked(p, "st");
		Long session = openSession(p.owner(), 0);
		post(SALES + "/pos/sales", p.owner(), sale(session, null, product, 3, "UPI", 336));
		Long clearing = account(p, "UPI_SETTLEMENT");
		Long bank = account(p, "BANK");
		Map<String, Object> settled = post(PAY + "/transfers", p.owner(), Map.of("fromAccountId", clearing, "toAccountId", bank,
				"amount", 336, "charges", 6, "reference", "UTR 5512"));
		assertEquals("SETTLEMENT", settled.get("kind"));
		assertMoney("0.00", roleBalance(p, "CARD_UPI_CLEARING"));
		assertMoney("330.00", roleBalance(p, "BANK"));
		assertMoney("6.00", roleBalance(p, "GATEWAY_CHARGES"));
		// charges only belong to a settlement
		Long cash = account(p, "CASH");
		assertEquals(400, status(HttpMethod.POST, PAY + "/transfers", p.owner(), Map.of("fromAccountId", bank, "toAccountId",
				cash, "amount", 100, "charges", 1)));

		Map<String, Object> hdfc = post(PAY + "/accounts", p.owner(), Map.of("name", "HDFC current account", "kind", "BANK",
				"bankName", "HDFC Bank", "accountLast4", "4421", "openingBalance", 10000));
		assertEquals(409, status(HttpMethod.POST, PAY + "/accounts/" + id(hdfc) + "/opening", p.owner(), Map.of("amount", 1)));
		assertEquals(400, status(HttpMethod.POST, PAY + "/accounts", p.owner(), Map.of("name", "Full number", "kind", "BANK",
				"accountLast4", "50100012344421")));
		Map<String, Object> row = getList(PAY + "/cash-book", p.owner()).stream()
				.filter(r -> "HDFC current account".equals(r.get("name"))).findFirst().orElseThrow();
		assertMoney("10000.00", row.get("closing"));
		Map<String, Object> bankRow = getList(PAY + "/cash-book", p.owner()).stream()
				.filter(r -> ((Number) r.get("id")).longValue() == bank).findFirst().orElseThrow();
		assertMoney("330.00", bankRow.get("received"));
		assertTrialBalanceBalances(p);
	}

	@Test
	void expensesPostWithClaimableGstArePaidLaterAndRecurOncePerMonth() {
		Pharmacy p = ready("EXPS");
		Map<String, Long> category = new HashMap<>();
		getList(EXP + "/categories", p.owner()).forEach(c -> category.put((String) c.get("name"), ((Number) c.get("id")).longValue()));
		Long cash = account(p, "CASH");
		Long bank = account(p, "BANK");

		Map<String, Object> rent = post(EXP, p.owner(), expense(category.get("Rent"), "Mehta Properties", 10000, 0, null, cash));
		assertMoney("10000.00", rent.get("total"));
		assertMoney("-10000.00", roleBalance(p, "CASH"));

		// a bill with the supplier's GSTIN: 18% split into CGST and SGST in the same state, claimed, owed for now
		Map<String, Object> power = post(EXP, p.owner(), expense(category.get("Electricity"), "Jodhpur Discom", 1000, 18,
				gstin("08", "AAACJ5678K"), null));
		assertEquals(true, power.get("gstClaimed"));
		assertMoney("90.00", power.get("cgst"));
		assertMoney("1180.00", power.get("total"));
		assertMoney("90.00", roleBalance(p, "INPUT_CGST"));
		assertMoney("-1180.00", roleBalance(p, "EXPENSES_PAYABLE"));
		post(EXP + "/" + id(power) + "/pay", p.owner(), Map.of("cashBankAccountId", bank, "reference", "NEFT 7781"));
		assertMoney("0.00", roleBalance(p, "EXPENSES_PAYABLE"));
		assertEquals(409, status(HttpMethod.POST, EXP + "/" + id(power) + "/pay", p.owner(), Map.of("cashBankAccountId", bank)));

		// the bill's scan is kept privately; a file that is not a PDF or picture is refused
		byte[] pdf = "%PDF-1.4 test receipt".getBytes();
		post(EXP + "/" + id(power) + "/receipt", p.owner(), Map.of("fileName", "discom-dec.pdf", "contentType",
				"application/pdf", "data", Base64.getEncoder().encodeToString(pdf)));
		ResponseEntity<byte[]> back = exchange(HttpMethod.GET, EXP + "/" + id(power) + "/receipt", p.owner(), null, byte[].class);
		assertEquals(HttpStatus.OK, back.getStatusCode());
		assertArrayEquals(pdf, back.getBody());
		assertEquals(400, status(HttpMethod.POST, EXP + "/" + id(rent) + "/receipt", p.owner(), Map.of("fileName", "x.pdf",
				"contentType", "application/pdf", "data", Base64.getEncoder().encodeToString("MZ not a pdf".getBytes()))));

		// rent on the 5th of every month from October: by December 10 three are recorded, and a rerun adds none
		Map<String, Object> monthly = new HashMap<>();
		monthly.put("categoryId", category.get("Rent"));
		monthly.put("payee", "Mehta Properties");
		monthly.put("taxableAmount", 10000);
		monthly.put("dayOfMonth", 5);
		monthly.put("firstDate", "2026-10-01");
		post(EXP + "/recurring", p.owner(), monthly);
		int made = expenseService.runRecurring(LocalDate.of(2026, 12, 10));
		assertTrue(made >= 3, "made " + made);
		assertEquals(3, jdbc.queryForObject("select count(*) from lylac_erp.erp_expense where business_id = ? "
				+ "and recurring_id is not null", Integer.class, p.businessId()));
		expenseService.runRecurring(LocalDate.of(2026, 12, 10));
		assertEquals(3, jdbc.queryForObject("select count(*) from lylac_erp.erp_expense where business_id = ? "
				+ "and recurring_id is not null", Integer.class, p.businessId()));
		assertMoney("-30000.00", roleBalance(p, "EXPENSES_PAYABLE"));
		assertTrialBalanceBalances(p);
	}

	@Test
	void anExpenseCategoryIsAddedOnceWhateverItsCapitalsAndSpaces() throws Exception {
		Pharmacy a = ready("CATA");
		Pharmacy b = ready("CATB");
		String url = EXP + "/categories";
		Map<String, Object> fuel = post(url, a.owner(), Map.of("name", "  Fuel   and  travel "));
		assertEquals("Fuel and travel", fuel.get("name"));
		// without an account its expenses go to other expenses
		assertEquals("5430", jdbc.queryForObject("select code from lylac_erp.erp_account where id = ? and business_id = ?",
				String.class, ((Number) fuel.get("accountId")).longValue(), a.businessId()));
		for (String same : List.of("Fuel and travel", "FUEL AND TRAVEL", " fuel  and\ttravel", "rent")) {
			assertEquals(409, status(HttpMethod.POST, url, a.owner(), Map.of("name", same)), same);
		}
		assertEquals(400, status(HttpMethod.POST, url, a.owner(), Map.of("name", "  ")));
		assertEquals(400, status(HttpMethod.POST, url, a.owner(), Map.of("name", "x".repeat(81))));

		// another business has its own names, never sees these, and cannot use this one's account
		assertEquals(0, getList(url, b.owner()).stream().filter(c -> "Fuel and travel".equals(c.get("name"))).count());
		assertEquals(404, status(HttpMethod.POST, url, b.owner(), Map.of("name", "Fuel", "accountId", fuel.get("accountId"))));
		assertEquals(200, status(HttpMethod.POST, url, b.owner(), Map.of("name", "Fuel and travel")));

		// two people adding the same name at the same moment: one is refused
		List<Callable<Integer>> both = List.of(() -> status(HttpMethod.POST, url, a.owner(), Map.of("name", "Tea")),
				() -> status(HttpMethod.POST, url, a.owner(), Map.of("name", "TEA ")));
		List<Integer> answers = new ArrayList<>();
		try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
			for (Future<Integer> f : pool.invokeAll(both)) {
				answers.add(f.get());
			}
		}
		answers.sort(null);
		assertEquals(List.of(200, 409), answers);
	}

	@Test
	void onlyStaffWhoManageExpensesAddACategory() {
		Pharmacy p = ready("CATR");
		Employee cashier = addEmployee(p.businessId(), p.code());
		Long role = getList(ERP + "/roles", p.owner()).stream().filter(r -> "CASHIER".equals(r.get("code")))
				.map(ErpPaymentsIntegrationTest::id).findFirst().orElseThrow();
		post(ERP + "/employees/assignments", p.owner(), Map.of("userId", cashier.userId(), "branchId", p.businessId(),
				"roleId", role));
		assertEquals(403, status(HttpMethod.POST, EXP + "/categories", inBranch(cashier.headers(), p.businessId()),
				Map.of("name", "Fuel")));
	}

	@Test
	void profitAndLossAndBalanceSheetComeFromTheSameBooks() {
		Pharmacy p = ready("STMT");
		Long product = stocked(p, "pl");
		Long session = openSession(p.owner(), 0);
		post(SALES + "/pos/sales", p.owner(), sale(session, null, product, 3, "CASH", 336));
		Map<String, Long> category = new HashMap<>();
		getList(EXP + "/categories", p.owner()).forEach(c -> category.put((String) c.get("name"), ((Number) c.get("id")).longValue()));
		post(EXP, p.owner(), expense(category.get("Rent"), "Mehta Properties", 50, 0, null, account(p, "CASH")));

		Map<String, Object> pl = get(ERP + "/accounting/profit-and-loss", p.owner());
		// sales 300.00 less cost of goods 240.00 and rent 50.00
		assertMoney("10.00", pl.get("netProfit"));
		Map<String, Object> bs = get(ERP + "/accounting/balance-sheet", p.owner());
		assertEquals(true, bs.get("balanced"));
		assertMoney("10.00", bs.get("profitNotYetClosed"));
	}

	@Test
	void anotherBusinessesPaymentsExpensesAndAccountsAreNotFound() {
		Pharmacy a = ready("PYA");
		Pharmacy b = ready("PYB");
		setting(a, "creditSalesEnabled", true);
		Long customer = creditCustomer(a, "A's clinic", 1000);
		Long product = stocked(a, "pa");
		Long session = openSession(a.owner(), 0);
		long invoiceId = id(post(SALES + "/pos/sales", a.owner(), sale(session, customer, product, 1, "CREDIT", 112)));
		Long cashA = account(a, "CASH");
		Map<String, Object> receipt = post(PAY, a.owner(), payment("IN", "CUSTOMER", customer, cashA, 50, null, null));
		Map<String, Long> category = new HashMap<>();
		getList(EXP + "/categories", a.owner()).forEach(c -> category.put((String) c.get("name"), ((Number) c.get("id")).longValue()));
		Map<String, Object> exp = post(EXP, a.owner(), expense(category.get("Rent"), "Landlord", 100, 0, null, cashA));

		Long cashB = account(b, "CASH");
		assertEquals(404, status(HttpMethod.GET, PAY + "/" + id(receipt), b.owner(), null));
		assertEquals(404, status(HttpMethod.POST, PAY + "/" + id(receipt) + "/reverse", b.owner(), Map.of("reason", "x")));
		assertEquals(404, status(HttpMethod.POST, PAY, b.owner(), payment("IN", "CUSTOMER", customer, cashB, 10, null, null)));
		assertEquals(404, status(HttpMethod.POST, PAY, b.owner(), payment("OUT", "SUPPLIER", supplier(b, "B's supplier"), cashA,
				10, null, null)));
		Map<String, Object> bReceipt = post(PAY, b.owner(), payment("IN", "CUSTOMER", creditCustomer(b, "B's clinic", 0), cashB,
				10, null, null));
		assertEquals(404, status(HttpMethod.POST, PAY + "/" + id(bReceipt) + "/allocations", b.owner(),
				List.of(Map.of("documentId", invoiceId, "amount", 10))));
		assertEquals(404, status(HttpMethod.GET, EXP + "/" + id(exp), b.owner(), null));
		assertEquals(404, status(HttpMethod.GET, EXP + "/" + id(exp) + "/receipt", b.owner(), null));
		assertEquals(404, status(HttpMethod.POST, EXP, b.owner(), expense(category.get("Rent"), "x", 10, 0, null, cashB)));
		assertTrue(getList(PAY + "/open?partyType=CUSTOMER", b.owner()).isEmpty());
		assertEquals(0, getList(PAY + "/accounts", b.owner()).stream().filter(r -> ((Number) r.get("id")).longValue() == cashA)
				.count());
	}

	// ---- helpers ----

	private Pharmacy ready(String prefix) {
		Pharmacy p = activatedPharmacy(prefix);
		registerGst(p, "REGULAR", "08");
		post(ERP + "/inventory/activation", p.owner(), null);
		return p;
	}

	private Long stocked(Pharmacy p, String sku) {
		Long product = newProduct(p, unique(sku), 0, "30049099", 12.0);
		Map<String, Object> body = new HashMap<>();
		body.put("productId", product);
		body.put("batchNo", "B" + sku.toUpperCase());
		body.put("expiryDate", LocalDate.now().plusYears(1).toString());
		body.put("quantity", 20);
		body.put("purchaseCost", 80);
		body.put("sellingPrice", 112);
		body.put("mrp", 120);
		post(ERP + "/inventory/receipts", p.owner(), body);
		return product;
	}

	private Long openSession(HttpHeaders who, double openingFloat) {
		return id(post(SALES + "/pos/sessions", who, Map.of("counterName", "Counter 1", "openingFloat", openingFloat)));
	}

	private static Map<String, Object> sale(Long session, Long customer, Long product, int qty, String method, double amount) {
		Map<String, Object> s = new HashMap<>();
		s.put("idempotencyKey", unique("bill"));
		s.put("sessionId", session);
		s.put("customerId", customer);
		s.put("lines", List.of(Map.of("productId", product, "quantity", qty, "discountPercent", 0)));
		s.put("payments", List.of(Map.of("method", method, "amount", amount)));
		return s;
	}

	private Long creditCustomer(Pharmacy p, String name, double limit) {
		Map<String, Object> c = new HashMap<>();
		c.put("name", name);
		c.put("creditAllowed", limit > 0);
		c.put("creditLimit", limit);
		c.put("creditDays", 15);
		return id(post(SALES + "/customers", p.owner(), c));
	}

	private Long supplier(Pharmacy p, String name) {
		Map<String, Object> s = new HashMap<>();
		s.put("name", name);
		s.put("gstin", gstin("08", "AAAC" + (char) ('A' + Math.abs(name.hashCode()) % 26) + "1234K"));
		s.put("paymentTermsDays", 30);
		s.put("openingBalance", 0);
		return id(post(ERP + "/purchasing/suppliers", p.owner(), s));
	}

	private static Map<String, Object> bill(Long supplier, String no, Long product) {
		Map<String, Object> l = new HashMap<>();
		l.put("productId", product);
		l.put("batchNo", "PB1");
		l.put("expiryDate", LocalDate.now().plusYears(2).toString());
		l.put("mrp", 3.5);
		l.put("quantity", 100);
		l.put("freeQuantity", 10);
		l.put("rate", 2.00);
		l.put("discountPercent", 10);
		Map<String, Object> b = new HashMap<>();
		b.put("supplierId", supplier);
		b.put("supplierInvoiceNo", no);
		b.put("invoiceDate", LocalDate.now().toString());
		b.put("roundOff", 0.40);
		b.put("lines", List.of(l));
		return b;
	}

	private Long account(Pharmacy p, String kind) {
		return getList(PAY + "/accounts", p.owner()).stream().filter(a -> kind.equals(a.get("kind")))
				.map(a -> ((Number) a.get("id")).longValue()).findFirst().orElseThrow();
	}

	private static Map<String, Object> payment(String direction, String partyType, Long partyId, Long account, double amount,
			String method, List<Map<String, Object>> allocations) {
		Map<String, Object> m = new HashMap<>();
		m.put("direction", direction);
		m.put("partyType", partyType);
		m.put("partyId", partyId);
		m.put("cashBankAccountId", account);
		m.put("method", method == null ? "CASH" : method);
		m.put("amount", amount);
		m.put("allocations", allocations);
		return m;
	}

	private static Map<String, Object> expense(Long category, String payee, double amount, double gstRate, String gstin,
			Long paidFrom) {
		Map<String, Object> e = new HashMap<>();
		e.put("categoryId", category);
		e.put("payee", payee);
		e.put("taxableAmount", amount);
		e.put("gstRate", gstRate);
		e.put("supplierGstin", gstin);
		e.put("paidFromAccountId", paidFrom);
		return e;
	}

	private List<Map<String, Object>> open(Pharmacy p, String partyType, Long partyId) {
		return getList(PAY + "/open?partyType=" + partyType + "&partyId=" + partyId, p.owner());
	}

	private void setting(Pharmacy p, String name, Object value) {
		Map<String, Object> change = new HashMap<>(get(ERP + "/configuration", p.owner()));
		change.put(name, value);
		ResponseEntity<String> r = exchange(HttpMethod.PUT, ERP + "/configuration", p.owner(), change, String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
	}

	private static long id(Map<String, Object> m) {
		return ((Number) m.get("id")).longValue();
	}

	private static void assertMoney(String expected, Object actual) {
		assertEquals(0, new BigDecimal(expected).compareTo(new BigDecimal(String.valueOf(actual))),
				"expected " + expected + " but was " + actual);
	}

	private BigDecimal roleBalance(Pharmacy p, String role) {
		return jdbc.queryForObject("select coalesce(sum(l.debit - l.credit), 0) from lylac_erp.erp_journal_line l "
				+ "join lylac_erp.erp_posting_rule r on r.account_id = l.account_id and r.business_id = l.business_id "
				+ "where l.business_id = ? and r.role = ?", BigDecimal.class, p.businessId(), role);
	}

	private BigDecimal partyBalance(Pharmacy p, String role, String partyType, Long partyId) {
		return jdbc.queryForObject("select coalesce(sum(l.debit - l.credit), 0) from lylac_erp.erp_journal_line l "
				+ "join lylac_erp.erp_posting_rule r on r.account_id = l.account_id and r.business_id = l.business_id "
				+ "where l.business_id = ? and r.role = ? and l.party_type = ? and l.party_id = ?", BigDecimal.class,
				p.businessId(), role, partyType, partyId);
	}

	private void assertTrialBalanceBalances(Pharmacy p) {
		Map<String, Object> tb = get(ERP + "/accounting/trial-balance", p.owner());
		assertEquals(0, new BigDecimal(String.valueOf(tb.get("totalDebit"))).compareTo(new BigDecimal(String.valueOf(tb.get("totalCredit")))));
	}
}
