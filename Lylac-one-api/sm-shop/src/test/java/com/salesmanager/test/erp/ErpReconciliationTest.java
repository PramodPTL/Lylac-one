package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import org.springframework.jdbc.core.JdbcTemplate;

import com.lylac.erp.accounting.application.LedgerService;
import com.lylac.erp.accounting.domain.PostingRoles;

/**
 * Hardening V12.3: after a mixed month of business in two branches (purchases and a purchase return,
 * counter sales for cash and on credit, a sales return, a receipt, a supplier payment, an expense with
 * GST, a stock count difference, an expiry write-off and a run of seeded random sales), the books and
 * the operational records still agree:
 * <ul>
 * <li>the stock account of each branch equals the value of that branch's batches;</li>
 * <li>the receivables and payables control accounts equal the sum of the customer and supplier ledgers;</li>
 * <li>the GST return data matches the GST accounts;</li>
 * <li>the trial balance balances, for the business and for each branch.</li>
 * </ul>
 */
@SuppressWarnings("unchecked")
class ErpReconciliationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final String SALES = ERP + "/sales";
	private static final LocalDate EVER = LocalDate.of(2000, 1, 1);

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private LedgerService ledger;

	@Test
	void booksAndRecordsAgreeAfterAMixedMonthInTwoBranches() throws Exception {
		Pharmacy p = activatedPharmacy("REC");
		registerGst(p, "REGULAR", "08");
		post(ERP + "/inventory/activation", p.owner(), null);
		Map<String, Object> settings = new HashMap<>(get(ERP + "/configuration", p.owner()));
		settings.put("creditSalesEnabled", true);
		exchange(HttpMethod.PUT, ERP + "/configuration", p.owner(), settings, String.class);
		Integer head = p.businessId();
		Integer second = addBranch(p, "Reconciliation second branch");
		HttpHeaders inSecond = inBranch(p.owner(), second);

		Long tablet = newProduct(p, unique("rec-tab"), 0, "30049099", 12.0);
		Long syrup = newProduct(p, unique("rec-syr"), 0, "30049011", 5.0);

		// purchases in the head branch, one line returned to the supplier
		Long supplier = id(post(ERP + "/purchasing/suppliers", p.owner(), Map.of("name", "Marwar Pharma Distributors",
				"gstin", gstin("08", "AAACM1234K"), "paymentTermsDays", 30, "openingBalance", 500)));
		Map<String, Object> bill = new HashMap<>();
		bill.put("supplierId", supplier);
		bill.put("supplierInvoiceNo", "MPD-901");
		bill.put("invoiceDate", LocalDate.now().toString());
		bill.put("roundOff", 0.30);
		bill.put("lines", List.of(billLine(tablet, "T-100", 200, 20, 2.10, 10, 4.00),
				billLine(syrup, "S-100", 60, 0, 38.50, 5, 70.00)));
		long billId = id(post(ERP + "/purchasing/invoices", p.owner(), bill));
		Map<String, Object> received = post(ERP + "/purchasing/invoices/" + billId + "/receive", p.owner(), null);
		Long tabletLine = ((Number) ((List<Map<String, Object>>) received.get("lines")).get(0).get("id")).longValue();
		post(ERP + "/purchasing/returns", p.owner(), Map.of("invoiceId", billId, "reason", "Broken strips",
				"lines", List.of(Map.of("invoiceLineId", tabletLine, "quantity", 15))));

		// the second branch receives its own stock at another cost
		post(ERP + "/inventory/receipts", inSecond, receipt(tablet, "T-200", 120, 1.95, 3.60, 4.00));
		post(ERP + "/inventory/receipts", inSecond, receipt(syrup, "S-200", 40, 36.00, 64.00, 70.00));

		// a credit customer buys, returns part, and pays some
		Long clinic = id(post(SALES + "/customers", p.owner(), Map.of("name", "Shanti Clinic", "creditAllowed", true,
				"creditLimit", 20000, "creditDays", 30)));
		Long headSession = id(post(SALES + "/pos/sessions", p.owner(), Map.of("counterName", "Head counter", "openingFloat", 500)));
		Long secondSession = id(post(SALES + "/pos/sessions", inSecond, Map.of("counterName", "Second counter", "openingFloat", 0)));
		Map<String, Object> credit = sell(p.owner(), headSession, clinic, "CREDIT",
				List.of(line(tablet, 30, 0), line(syrup, 4, 5)));
		Long creditLine = ((Number) ((List<Map<String, Object>>) credit.get("lines")).get(1).get("id")).longValue();
		post(SALES + "/returns", p.owner(), Map.of("invoiceId", credit.get("id"), "reason", "Wrong syrup", "refundMethod", "CREDIT",
				"lines", List.of(Map.of("invoiceLineId", creditLine, "quantity", 1))));
		Long cash = cashAccount(p);
		post(ERP + "/payments", p.owner(), Map.of("direction", "IN", "partyType", "CUSTOMER", "partyId", clinic,
				"cashBankAccountId", cash, "method", "CASH", "amount", 150,
				"allocations", List.of(Map.of("documentId", credit.get("id"), "amount", 150))));
		post(ERP + "/payments", p.owner(), Map.of("direction", "OUT", "partyType", "SUPPLIER", "partyId", supplier,
				"cashBankAccountId", cash, "method", "CASH", "amount", 400));

		// an expense with input GST, a counted difference and an expiry write-off
		Long category = getList(ERP + "/expenses/categories", p.owner()).stream().map(x -> id(x)).findFirst().orElseThrow();
		Map<String, Object> expense = new HashMap<>();
		expense.put("categoryId", category);
		expense.put("expenseDate", LocalDate.now().toString());
		expense.put("payee", "Jodhpur Electricals");
		expense.put("description", "Fridge repair");
		expense.put("supplierGstin", gstin("08", "AAFCJ1234L"));
		expense.put("supplierState", "08");
		expense.put("taxableAmount", 850);
		expense.put("gstRate", 18);
		expense.put("paidFromAccountId", cash);
		post(ERP + "/expenses", p.owner(), expense);
		Long secondTabletBatch = jdbc.queryForObject("select id from lylac_erp.erp_inventory_batch where business_id = ? and "
				+ "branch_id = ? and batch_no = 'T-200'", Long.class, p.businessId(), second);
		post(ERP + "/inventory/adjustments", inSecond, Map.of("batchId", secondTabletBatch, "quantity", -3, "reason", "Counted short"));
		post(ERP + "/inventory/receipts", p.owner(), Map.of("productId", syrup, "batchNo", "S-OLD", "expiryDate",
				LocalDate.now().plusDays(20).toString(), "quantity", 6, "purchaseCost", 30, "sellingPrice", 60, "mrp", 70));
		Long expired = jdbc.queryForObject("select id from lylac_erp.erp_inventory_batch where business_id = ? and batch_no = 'S-OLD'",
				Long.class, p.businessId());
		// the batch has since passed its date on the shelf
		jdbc.update("update lylac_erp.erp_inventory_batch set expiry_date = ? where id = ?", LocalDate.now().minusDays(3), expired);
		// received with no purchase bill: the credit taken on it is given (none), as GST fix plan E1 asks
		post(ERP + "/inventory/expiry/write-off", p.owner(), Map.of("batchId", expired, "reason", "Expired on the shelf",
				"openingItc", Map.of("cgst", 0, "sgst", 0, "igst", 0)));

		// a run of random cash sales in both branches, the same every run
		Random random = new Random(20261222L);
		int sales = 0;
		for (int i = 0; i < 24; i++) {
			boolean inHead = random.nextBoolean();
			List<Map<String, Object>> lines = new ArrayList<>();
			lines.add(line(tablet, 1 + random.nextInt(6), random.nextInt(3) * 5));
			if (random.nextInt(3) == 0) {
				lines.add(line(syrup, 1, 0));
			}
			sell(inHead ? p.owner() : inSecond, inHead ? headSession : secondSession, null, "CASH", lines);
			sales++;
		}
		assertEquals(24, sales);

		// 1. stock account per branch = value of that branch's batches
		for (Integer branch : List.of(head, second)) {
			BigDecimal value = jdbc.queryForObject("select coalesce(sum(round((b.on_hand + b.quarantined) * t.purchase_cost, 2)), 0) from "
					+ "lylac_erp.erp_inventory_balance b join lylac_erp.erp_inventory_batch t on t.id = b.batch_id "
					+ "where b.business_id = ? and b.branch_id = ?", BigDecimal.class, p.businessId(), branch);
			assertTrue(value.signum() > 0, "branch " + branch + " has stock");
			assertMoney(value, net(p, PostingRoles.STOCK, branch, true), "stock account of branch " + branch);
		}

		// 2. control accounts = sum of the party ledgers
		BigDecimal customers = ledger.partyBalances(p.businessId(), PostingRoles.RECEIVABLE, "CUSTOMER").values().stream()
				.reduce(BigDecimal.ZERO, BigDecimal::add);
		assertTrue(customers.signum() > 0, "the clinic still owes something");
		assertMoney(customers, net(p, PostingRoles.RECEIVABLE, null, true), "receivables control");
		BigDecimal suppliers = ledger.partyBalances(p.businessId(), PostingRoles.PAYABLE, "SUPPLIER").values().stream()
				.reduce(BigDecimal.ZERO, BigDecimal::add);
		assertTrue(suppliers.signum() > 0, "the supplier is still owed something");
		assertMoney(suppliers, net(p, PostingRoles.PAYABLE, null, false), "payables control");

		// 3. GST return data = GST accounts, for the business and each branch
		Map<String, Object> gst = get(ERP + "/gst/returns", p.owner());
		assertEquals(Boolean.TRUE, gst.get("booksMatch"), String.valueOf(gst.get("booksCheck")));
		assertEquals(Boolean.TRUE, get(ERP + "/gst/returns?branchOnly=true", inSecond).get("booksMatch"));

		// 4. the trial balance balances everywhere
		for (Integer branch : java.util.Arrays.asList(null, head, second)) {
			LedgerService.TrialBalance tb = ledger.trialBalance(p.businessId(), LocalDate.now(), branch);
			assertTrue(tb.balanced(), "trial balance of " + (branch == null ? "the business" : "branch " + branch) + ": "
					+ tb.totalDebit() + " / " + tb.totalCredit());
		}
		// and every journal entry on its own
		assertEquals(0, jdbc.queryForObject("select count(*) from (select e.id from lylac_erp.erp_journal_entry e join "
				+ "lylac_erp.erp_journal_line l on l.entry_id = e.id where e.business_id = ? group by e.id "
				+ "having sum(l.debit) <> sum(l.credit)) x", Integer.class, p.businessId()));
	}

	// ---------------------------------------------------------------- helpers

	/** Movement on a role's account since ever, in its natural direction. */
	private BigDecimal net(Pharmacy p, String role, Integer branch, boolean debitNature) {
		BigDecimal[] m = ledger.roleMovement(p.businessId(), role, EVER, LocalDate.now().plusDays(1), branch);
		return debitNature ? m[0].subtract(m[1]) : m[1].subtract(m[0]);
	}

	private Map<String, Object> sell(HttpHeaders who, Long session, Long customer, String method, List<Map<String, Object>> lines) {
		Map<String, Object> quote = new HashMap<>();
		quote.put("customerId", customer);
		quote.put("lines", lines);
		Object total = post(SALES + "/pos/quote", who, quote).get("grandTotal");
		Map<String, Object> sale = new HashMap<>(quote);
		sale.put("sessionId", session);
		sale.put("idempotencyKey", unique("bill"));
		sale.put("payments", List.of(Map.of("method", method, "amount", total)));
		return post(SALES + "/pos/sales", who, sale);
	}

	private static Map<String, Object> line(Long product, int qty, int discount) {
		return Map.of("productId", product, "quantity", qty, "discountPercent", discount);
	}

	private static Map<String, Object> receipt(Long product, String batch, int qty, double cost, double selling, double mrp) {
		return Map.of("productId", product, "batchNo", batch, "expiryDate", LocalDate.now().plusYears(2).toString(), "quantity", qty,
				"purchaseCost", cost, "sellingPrice", selling, "mrp", mrp);
	}

	private static Map<String, Object> billLine(Long product, String batch, int qty, int free, double rate, double discount,
			double mrp) {
		Map<String, Object> l = new HashMap<>();
		l.put("productId", product);
		l.put("batchNo", batch);
		l.put("expiryDate", LocalDate.now().plusYears(2).toString());
		l.put("mrp", mrp);
		l.put("quantity", qty);
		l.put("freeQuantity", free);
		l.put("rate", rate);
		l.put("discountPercent", discount);
		return l;
	}

	private Long cashAccount(Pharmacy p) {
		return getList(ERP + "/payments/accounts", p.owner()).stream().filter(x -> "CASH".equals(x.get("kind"))).map(x -> id(x))
				.findFirst().orElseThrow();
	}

	private static void assertMoney(BigDecimal expected, BigDecimal actual, String what) {
		assertEquals(0, expected.compareTo(actual), what + ": expected " + expected + " but books show " + actual);
	}

	private static Long id(Map<String, Object> m) {
		return ((Number) m.get("id")).longValue();
	}
}
