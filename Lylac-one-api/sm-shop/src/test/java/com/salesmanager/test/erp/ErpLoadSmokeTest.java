package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import com.lylac.erp.accounting.application.BookService;
import com.lylac.erp.accounting.domain.PostingRoles;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;

/**
 * Hardening V12.4, a load smoke test at the D26 volumes: 3 times an assumed pilot of 2,000 products,
 * 3 branches and 300 invoices a day per branch, so 6,000 products, 3 branches and 900 invoices a day per
 * branch for 30 days (81,000 invoices, 243,000 lines, 81,000 journal entries with 324,000 lines, 243,000
 * stock movements). The bulk data goes in by SQL, shaped like what the application writes; then the
 * screens and reports a pharmacy uses every day are timed through the API, and the query plans of the
 * heaviest reads are written out.
 *
 * Opt-in, because it takes minutes: {@code -Dlylac.loadSmoke=true -Dtest=ErpLoadSmokeTest}. Run it alone,
 * since product ids are cloned well above the sequencer. Results go to {@code target/load-smoke.md}.
 */
@EnabledIfSystemProperty(named = "lylac.loadSmoke", matches = "true")
class ErpLoadSmokeTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final int PRODUCTS = 6_000;
	private static final int PER_DAY = 900;
	private static final int DAYS = 30;
	/** A smoke budget, not a target: any everyday read slower than this on this data is a finding. */
	private static final long BUDGET_MS = 3_000;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private BookService books;

	@Test
	void everydayReadsStayFastAtThreeTimesPilotVolumes() throws Exception {
		Pharmacy p = activatedPharmacy("LOAD");
		registerGst(p, "REGULAR", "08");
		post(ERP + "/inventory/activation", p.owner(), null);
		Integer head = p.businessId();
		List<Integer> branches = List.of(head, addBranch(p, "Load branch two"), addBranch(p, "Load branch three"));
		Long template = newProduct(p, unique("load"), 0, "30049099", 12.0);
		// one real sale per branch, so sessions, the walk-in customer and the numbering exist as the app makes them
		Map<Integer, Long> sessions = new LinkedHashMap<>();
		for (Integer b : branches) {
			HttpHeaders who = inBranch(p.owner(), b);
			post(ERP + "/inventory/receipts", who, Map.of("productId", template, "batchNo", "LOAD-" + b, "expiryDate",
					LocalDate.now().plusYears(2).toString(), "quantity", 10, "purchaseCost", 40, "sellingPrice", 100, "mrp", 112));
			Long session = ((Number) post(ERP + "/sales/pos/sessions", who, Map.of("counterName", "Load " + b, "openingFloat", 0))
					.get("id")).longValue();
			Object total = post(ERP + "/sales/pos/quote", who, Map.of("lines", List.of(Map.of("productId", template, "quantity", 1))))
					.get("grandTotal");
			post(ERP + "/sales/pos/sales", who, Map.of("idempotencyKey", unique("bill"), "sessionId", session, "lines", List.of(Map.of("productId", template,
					"quantity", 1, "discountPercent", 0)), "payments", List.of(Map.of("method", "CASH", "amount", total))));
			sessions.put(b, session);
		}
		Long walkIn = jdbc.queryForObject("select id from lylac_erp.erp_customer_account where business_id = ? and walk_in",
				Long.class, p.businessId());
		LocalDate first = LocalDate.now().minusDays(DAYS - 1);
		ErpContextHolder.runAs(ErpContext.system(p.businessId(), head), () -> new TransactionTemplate(transactionManager)
				.executeWithoutResult(s -> {
					for (LocalDate d = first; !d.isAfter(LocalDate.now()); d = d.plusDays(1)) {
						books.period(books.book(p.businessId()), d);
					}
				}));

		long started = System.nanoTime();
		Map<String, Long> load = new LinkedHashMap<>();
		new TransactionTemplate(transactionManager).executeWithoutResult(s -> {
			long t = System.nanoTime();
			cloneProducts(template, PRODUCTS - 1);
			load.put("products", ms(t));
			t = System.nanoTime();
			batches(p.businessId(), template);
			load.put("batches and balances", ms(t));
			t = System.nanoTime();
			sales(p.businessId(), branches, sessions, walkIn, template, first);
			load.put("invoices, lines, journal entries and movements", ms(t));
		});
		load.put("commit and deferred checks (total)", ms(started));
		jdbc.execute("analyze");

		int invoices = jdbc.queryForObject("select count(*) from lylac_erp.erp_sales_invoice where business_id = ?", Integer.class,
				p.businessId());
		assertEquals(PER_DAY * DAYS * branches.size() + branches.size(), invoices);

		// time the everyday reads, three runs each, owner and one branch
		String from = first.toString();
		String to = LocalDate.now().toString();
		List<String> urls = new ArrayList<>();
		for (Map<String, Object> r : getList(ERP + "/reports", p.owner())) {
			urls.add(ERP + "/reports/" + r.get("key") + "?from=" + from + "&to=" + to);
		}
		urls.add(ERP + "/dashboard");
		urls.add(ERP + "/sales/invoices");
		urls.add(ERP + "/inventory/stock");
		urls.add(ERP + "/inventory/stock?q=" + "LOAD");
		// the counter searches while the cashier types: every product matches, one matches, none does
		urls.add(ERP + "/sales/pos/products?q=medicine");
		urls.add(ERP + "/sales/pos/products?q=L5999");
		urls.add(ERP + "/sales/pos/products?q=paracetamol");
		urls.add(ERP + "/inventory/expiry");
		urls.add(ERP + "/accounting/trial-balance");
		urls.add(ERP + "/accounting/profit-and-loss?from=" + from + "&to=" + to);
		urls.add(ERP + "/accounting/balance-sheet");
		urls.add(ERP + "/accounting/journals?from=" + from + "&to=" + to);
		urls.add(ERP + "/gst/returns?from=" + LocalDate.now().withDayOfMonth(1) + "&to=" + to);
		urls.add(ERP + "/payments/cash-book?from=" + from + "&to=" + to);
		Map<String, long[]> timings = new LinkedHashMap<>();
		List<String> slow = new ArrayList<>();
		for (String url : urls) {
			long[] runs = new long[3];
			for (int i = 0; i < 3; i++) {
				long t = System.nanoTime();
				ResponseEntity<String> r = rest.exchange(url, HttpMethod.GET, new HttpEntity<>(p.owner()), String.class);
				runs[i] = ms(t);
				assertTrue(r.getStatusCode().is2xxSuccessful(), url + " -> " + r.getStatusCode() + " " + r.getBody());
			}
			timings.put(url.replace(ERP, ""), runs);
			if (median(runs) > BUDGET_MS) {
				slow.add(url + " " + median(runs) + " ms");
			}
		}

		// query plans of the heaviest reads
		StringBuilder plans = new StringBuilder();
		plan(plans, "Sales by day, 30 days, whole business", "select invoice_date, count(*), sum(grand_total) from "
				+ "lylac_erp.erp_sales_invoice where business_id = " + p.businessId() + " and invoice_date between '" + from
				+ "' and '" + to + "' group by invoice_date");
		plan(plans, "Sales by product, 30 days, one branch", "select l.product_id, sum(l.quantity), sum(l.taxable_value) from "
				+ "lylac_erp.erp_sales_invoice_line l join lylac_erp.erp_sales_invoice i on i.id = l.invoice_id where i.business_id = "
				+ p.businessId() + " and i.branch_id = " + head + " and i.invoice_date between '" + from + "' and '" + to
				+ "' group by l.product_id");
		plan(plans, "Trial balance totals", "select l.account_id, sum(l.debit), sum(l.credit) from lylac_erp.erp_journal_line l "
				+ "join lylac_erp.erp_journal_entry e on e.id = l.entry_id where e.business_id = " + p.businessId()
				+ " and e.entry_date <= '" + to + "' group by l.account_id");
		plan(plans, "Stock of one branch", "select b.product_id, sum(b.on_hand) from lylac_erp.erp_inventory_balance b where "
				+ "b.business_id = " + p.businessId() + " and b.branch_id = " + head + " group by b.product_id");

		StringBuilder out = new StringBuilder("# Load smoke results\n\n");
		out.append("Data: ").append(PRODUCTS).append(" products, ").append(branches.size()).append(" branches, ")
				.append(invoices).append(" invoices over ").append(DAYS).append(" days.\n\n");
		out.append("| Bulk load step | ms |\n|---|---|\n");
		load.forEach((k, v) -> out.append("| ").append(k).append(" | ").append(v).append(" |\n"));
		out.append("\n| Read (owner, whole business) | run 1 ms | run 2 ms | run 3 ms | median ms |\n|---|---|---|---|---|\n");
		timings.forEach((k, v) -> out.append("| `").append(k).append("` | ").append(v[0]).append(" | ").append(v[1]).append(" | ")
				.append(v[2]).append(" | ").append(median(v)).append(" |\n"));
		out.append("\n## Query plans\n\n").append(plans);
		Path file = Path.of("target", "load-smoke.md");
		Files.writeString(file, out);
		System.out.println(out);
		assertEquals(List.of(), slow, "reads over the " + BUDGET_MS + " ms smoke budget; see " + file.toAbsolutePath());
	}

	// ---------------------------------------------------------------- bulk data

	private void cloneProducts(Long template, int count) {
		long base = jdbc.queryForObject("select max(product_id) from salesmanager.product", Long.class) + 1_000_000L;
		copy("salesmanager", "product", List.of("product_id", "sku"),
				"%d + g, sku || '-L' || g".formatted(base), "product_id = " + template, count);
		long desc = jdbc.queryForObject("select max(description_id) from salesmanager.product_description", Long.class) + 1_000_000L;
		copy("salesmanager", "product_description", List.of("description_id", "product_id", "name"),
				"%d + g, %d + g, name || ' ' || g".formatted(desc, base), "product_id = " + template, count);
		for (String[] t : new String[][] { { "lylac_erp", "erp_product_profile" }, { "lylac_storefront", "pharmacy_product" } }) {
			boolean hasId = Boolean.TRUE.equals(jdbc.queryForObject("select count(*) > 0 from information_schema.columns where "
					+ "table_schema = ? and table_name = ? and column_name = 'id'", Boolean.class, t[0], t[1]));
			if (Boolean.TRUE.equals(jdbc.queryForObject("select count(*) > 0 from information_schema.tables where table_schema = ? "
					+ "and table_name = ?", Boolean.class, t[0], t[1]))) {
				copy(t[0], t[1], hasId ? List.of("id", "product_id") : List.of("product_id"),
						hasId ? "default, %d + g".formatted(base) : "%d + g".formatted(base), "product_id = " + template, count);
			}
		}
	}

	/** Copies the template row count times; the first columns are given by expressions over g (1..count). */
	private void copy(String schema, String table, List<String> set, String expressions, String where, int count) {
		List<String> rest = jdbc.queryForList("select column_name from information_schema.columns where table_schema = ? and "
				+ "table_name = ? order by ordinal_position", String.class, schema, table);
		rest.removeAll(set);
		String restList = String.join(", ", rest.stream().map(c -> "\"" + c + "\"").toList());
		boolean defaultId = expressions.startsWith("default");
		List<String> target = new ArrayList<>(set);
		String select = expressions;
		if (defaultId) {
			target.remove("id");
			select = expressions.substring("default, ".length());
		}
		jdbc.update("insert into " + schema + "." + table + " (" + String.join(", ", target) + (rest.isEmpty() ? "" : ", " + restList)
				+ ") select " + select + (rest.isEmpty() ? "" : ", " + restList) + " from " + schema + "." + table
				+ ", generate_series(1, " + count + ") g where " + where);
	}

	private void batches(Integer business, Long template) {
		jdbc.update("""
				insert into lylac_erp.erp_inventory_batch (business_id, created_at, branch_id, product_id, batch_no, expiry_date,
				    purchase_cost, selling_price, mrp, status, details_incomplete, version)
				select ?, now(), br.store_id, pr.product_id, 'LB-' || pr.product_id, current_date + (90 + pr.product_id % 600)::int,
				    round((20 + pr.product_id % 180) * 0.6, 4), 20 + pr.product_id % 180, 22 + pr.product_id % 180, 'ACTIVE', false, 0
				from lylac_erp.erp_branch br, salesmanager.product pr
				where br.business_id = ? and pr.merchant_id = ? and pr.product_id <> ?
				""", business, business, business, template);
		jdbc.update("""
				insert into lylac_erp.erp_inventory_balance (business_id, created_at, branch_id, batch_id, product_id, on_hand, reserved,
				    quarantined)
				select business_id, now(), branch_id, id, product_id, 50 + (id % 400)::int, 0, 0 from lylac_erp.erp_inventory_batch
				where business_id = ? and batch_no like 'LB-%'
				""", business);
	}

	private void sales(Integer business, List<Integer> branches, Map<Integer, Long> sessions, Long walkIn, Long template,
			LocalDate first) {
		Map<String, Long> account = new LinkedHashMap<>();
		for (String role : List.of(PostingRoles.CASH, PostingRoles.SALES, PostingRoles.OUTPUT_CGST, PostingRoles.OUTPUT_SGST)) {
			account.put(role, books.accountFor(business, role));
		}
		long firstClone = jdbc.queryForObject("select min(product_id) from salesmanager.product where merchant_id = ? and "
				+ "product_id <> ?", Long.class, business, template);
		Long book = jdbc.queryForObject("select id from lylac_erp.erp_accounting_book where business_id = ?", Long.class, business);
		for (Integer branch : branches) {
			// invoices: n runs over days x per-day; each sells 3 products picked from n
			jdbc.update("""
					insert into lylac_erp.erp_sales_invoice (business_id, created_at, branch_id, number, channel, customer_account_id,
					    pos_session_id, invoice_date, place_of_supply, taxable_total, tax_total, discount_total, round_off, grand_total,
					    credit_amount, issued_by)
					select ?, now(), ?, 'LOAD/' || ? || '/SI/' || n, 'POS', ?, ?, ?::date + (n / ?)::int, '08', 0, 0, 0, 0, 0, 0, null
					from generate_series(0, ? - 1) n
					""", business, branch, branch, walkIn, sessions.get(branch), first, PER_DAY, PER_DAY * DAYS);
			jdbc.update("""
					insert into lylac_erp.erp_sales_invoice_line (invoice_id, business_id, line_no, product_id, product_name, batch_id,
					    batch_no, expiry_date, quantity, mrp, unit_price, discount_percent, hsn_code, taxable_value, gst_rate, cgst, sgst,
					    igst, cess, tax_category, cost_value, returned_quantity)
					select i.id, i.business_id, k, b.product_id, 'Load product', b.id, b.batch_no, b.expiry_date, 1 + (i.id % 3)::int,
					    b.mrp, b.selling_price, 0, '30049099', round(b.selling_price * (1 + (i.id % 3)) / 1.12, 2), 12,
					    round(b.selling_price * (1 + (i.id % 3)) / 1.12 * 0.06, 2), round(b.selling_price * (1 + (i.id % 3)) / 1.12 * 0.06, 2),
					    0, 0, 'TAXABLE', round(b.purchase_cost * (1 + (i.id % 3)), 2), 0
					from lylac_erp.erp_sales_invoice i
					cross join generate_series(1, 3) k
					join lylac_erp.erp_inventory_batch b on b.branch_id = i.branch_id
					    and b.product_id = ? + ((i.id * 7 + k * 1931) % ?) and b.batch_no = 'LB-' || (? + ((i.id * 7 + k * 1931) % ?))
					where i.business_id = ? and i.branch_id = ? and i.number like 'LOAD/%'
					""", firstClone, PRODUCTS - 1, firstClone, PRODUCTS - 1, business, branch);
			// headers carry their lines' totals; the guard that blocks edits of issued invoices is lifted for this bulk fill only
			jdbc.update("""
					create temporary table if not exists load_totals (id bigint primary key, taxable numeric, tax numeric) on commit drop
					""");
			jdbc.update("delete from load_totals");
			jdbc.update("""
					insert into load_totals select invoice_id, sum(taxable_value), sum(cgst + sgst) from lylac_erp.erp_sales_invoice_line l
					join lylac_erp.erp_sales_invoice i on i.id = l.invoice_id where i.business_id = ? and i.branch_id = ?
					and i.number like 'LOAD/%' group by invoice_id
					""", business, branch);
			jdbc.execute("alter table lylac_erp.erp_sales_invoice disable trigger trg_erp_sales_invoice_guard");
			jdbc.update("update lylac_erp.erp_sales_invoice i set taxable_total = t.taxable, tax_total = t.tax, grand_total = "
					+ "t.taxable + t.tax from load_totals t where t.id = i.id");
			jdbc.execute("alter table lylac_erp.erp_sales_invoice enable trigger trg_erp_sales_invoice_guard");
			// journal entries, one per invoice, and their four lines
			jdbc.update("""
					insert into lylac_erp.erp_journal_entry (business_id, created_at, book_id, branch_id, period_id, number, entry_date,
					    source_type, source_id, source_key, narration, total, status)
					select i.business_id, now(), ?, i.branch_id, p.id, 'LOAD/' || i.branch_id || '/JV/' || i.id, i.invoice_date,
					    'SALES_INVOICE', i.id, 'sale:' || i.id, 'Load sale ' || i.number, t.taxable + t.tax, 'POSTED'
					from lylac_erp.erp_sales_invoice i join load_totals t on t.id = i.id
					join lylac_erp.erp_accounting_period p on p.book_id = ? and i.invoice_date between p.start_date and p.end_date
					""", book, book);
			jdbc.update("""
					insert into lylac_erp.erp_journal_line (entry_id, business_id, line_no, account_id, branch_id, debit, credit, description)
					select e.id, e.business_id, x.n, x.account, e.branch_id, x.debit, x.credit, 'Load'
					from lylac_erp.erp_journal_entry e join load_totals t on t.id = e.source_id
					cross join lateral (values (1, ?::bigint, e.total, 0::numeric), (2, ?::bigint, 0::numeric, t.taxable),
					    (3, ?::bigint, 0::numeric, round(t.tax / 2, 2)), (4, ?::bigint, 0::numeric, t.tax - round(t.tax / 2, 2))) x(n, account, debit, credit)
					where e.business_id = ? and e.branch_id = ? and e.number like 'LOAD/%' and (x.debit > 0 or x.credit > 0)
					""", account.get(PostingRoles.CASH), account.get(PostingRoles.SALES), account.get(PostingRoles.OUTPUT_CGST),
					account.get(PostingRoles.OUTPUT_SGST), business, branch);
			// stock movements of the sold units (balances were loaded as they stand after them)
			jdbc.update("""
					insert into lylac_erp.erp_inventory_movement (business_id, created_at, branch_id, batch_id, product_id, movement_type,
					    on_hand_change, reserved_change, quarantined_change, on_hand_after, reserved_after, quarantined_after,
					    reference_type, reference_id, value_change)
					select l.business_id, now(), i.branch_id, l.batch_id, l.product_id, 'SALE', -l.quantity, 0, 0, 0, 0, 0,
					    'SALES_INVOICE', i.id, -l.cost_value
					from lylac_erp.erp_sales_invoice_line l join lylac_erp.erp_sales_invoice i on i.id = l.invoice_id
					where i.business_id = ? and i.branch_id = ? and i.number like 'LOAD/%'
					""", business, branch);
		}
	}

	// ---------------------------------------------------------------- helpers

	private void plan(StringBuilder out, String title, String sql) {
		out.append("### ").append(title).append("\n\n```\n");
		for (String line : jdbc.queryForList("explain (analyze, buffers off) " + sql, String.class)) {
			out.append(line).append('\n');
		}
		out.append("```\n\n");
	}

	private static long ms(long since) {
		return (System.nanoTime() - since) / 1_000_000;
	}

	private static long median(long[] runs) {
		List<Long> l = new ArrayList<>();
		for (long r : runs) {
			l.add(r);
		}
		Collections.sort(l);
		return l.get(l.size() / 2);
	}
}
