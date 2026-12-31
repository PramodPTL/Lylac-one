package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.lylac.erp.common.security.PlatformEndpoint;

/**
 * Hardening V12.1: tenant and branch isolation across every ERP endpoint, found by reading the
 * application's own request mappings so a new endpoint is covered without editing this test.
 * <ul>
 * <li>Every ERP endpoint refuses an anonymous caller.</li>
 * <li>Pharmacy endpoints do not exist for a platform user, platform endpoints do not exist for a pharmacy.</li>
 * <li>Every endpoint with an id in its path, called by business B with each id that belongs to business
 * A (from every ERP table), answers with an error and never with A's data or a change to it.</li>
 * <li>Every list endpoint, called by business B, shows none of A's names.</li>
 * <li>Ids in request bodies (products, suppliers, invoices, batches, users) are refused across businesses.</li>
 * <li>An employee of one branch reaches no record of another branch of the same business.</li>
 * </ul>
 */
class ErpIsolationSuiteTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final Pattern VAR = Pattern.compile("\\{([^}]+)}");
	private static final Map<String, String> TEXT_VARS = Map.of("kind", "PRODUCTS", "key", "SALES_BY_DAY", "role", "SALES",
			"permission", "platform.books.view", "status", "QUARANTINED", "active", "false", "format", "csv");

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	@Qualifier("requestMappingHandlerMapping")
	private RequestMappingHandlerMapping mappings;

	private record Endpoint(String pattern, HttpMethod method, boolean platform) {
	}

	@Test
	void everyErpEndpointKeepsBusinessesAndBranchesApart() throws Exception {
		List<Endpoint> endpoints = endpoints();
		assertTrue(endpoints.size() > 100, "found " + endpoints.size() + " ERP endpoints");

		String marker = "ISOA" + System.nanoTime() % 100000;
		// B first, then every ERP id moves on, so none of A's ids is also one of B's
		Pharmacy b = rich("ISB", "ISOB" + System.nanoTime() % 100000);
		skipIds();
		Pharmacy a = rich("ISA", marker);
		HttpHeaders admin = login("admin@lylac-one.com", "password");

		// 1. anonymous callers and the wrong side are refused everywhere
		HttpHeaders anonymous = new HttpHeaders();
		anonymous.setContentType(MediaType.APPLICATION_JSON);
		List<String> problems = new ArrayList<>();
		for (Endpoint e : endpoints) {
			String url = fill(e.pattern(), "1");
			int anon = call(e.method(), url, anonymous);
			if (anon != 401 && anon != 403) {
				problems.add("anonymous " + e.method() + " " + url + " -> " + anon);
			}
			int wrongSide = call(e.method(), url, e.platform() ? a.owner() : admin);
			if (wrongSide != 404) {
				problems.add((e.platform() ? "pharmacy owner on platform " : "platform user on pharmacy ") + e.method() + " "
						+ url + " -> " + wrongSide);
			}
		}

		// 2. B reaches none of A's records by id
		Set<Long> aIds = ids(a.businessId(), null);
		Set<Long> bIds = ids(b.businessId(), null);
		aIds.removeAll(bIds);
		assertTrue(aIds.size() > 30, "business A has " + aIds.size() + " ids to try");
		int calls = 0;
		for (Endpoint e : endpoints) {
			if (e.platform() || !e.pattern().contains("{")) {
				continue;
			}
			for (Long id : aIds) {
				String url = fill(e.pattern(), String.valueOf(id));
				ResponseEntity<String> r = exchangeRaw(e.method(), url, b.owner());
				calls++;
				int s = r.getStatusCode().value();
				if (s >= 200 && s < 300 && !harmless(e, r.getBody(), marker)) {
					problems.add("business B " + e.method() + " " + url + " -> " + s + " " + abbreviate(r.getBody()));
				}
				if (r.getBody() != null && r.getBody().contains(marker)) {
					problems.add("business B saw A's data at " + e.method() + " " + url);
				}
			}
		}

		// 3. B's lists show none of A's names
		for (Endpoint e : endpoints) {
			if (e.platform() || e.pattern().contains("{") || e.method() != HttpMethod.GET) {
				continue;
			}
			ResponseEntity<String> r = exchangeRaw(HttpMethod.GET, e.pattern(), b.owner());
			if (r.getBody() != null && r.getBody().contains(marker)) {
				problems.add("business B saw A's data in GET " + e.pattern());
			}
		}

		// 4. ids in bodies are refused across businesses
		Long aProduct = jdbc.queryForObject("select min(product_id) from salesmanager.product where merchant_id = ?", Long.class,
				a.businessId());
		Long aSupplier = one("select min(id) from lylac_erp.erp_supplier where business_id = ?", a);
		Long aCustomer = one("select max(id) from lylac_erp.erp_customer_account where business_id = ?", a);
		Long aInvoice = one("select min(id) from lylac_erp.erp_sales_invoice where business_id = ?", a);
		Long aLine = one("select min(l.id) from lylac_erp.erp_sales_invoice_line l join lylac_erp.erp_sales_invoice i on i.id = l.invoice_id where i.business_id = ?", a);
		Long aBatch = one("select min(id) from lylac_erp.erp_inventory_batch where business_id = ?", a);
		Long aUser = getList(ERP + "/employees", a.owner()).stream().map(x -> ((Number) x.get("userId")).longValue())
				.findFirst().orElseThrow();
		Long bRole = getList(ERP + "/roles", b.owner()).stream().map(x -> ((Number) x.get("id")).longValue()).findFirst().orElseThrow();
		Integer bBranch = (Integer) get(ERP + "/context", b.owner()).get("branchId");
		Long bSession = jdbc.queryForObject("select min(id) from lylac_erp.erp_pos_session where business_id = ? and status = 'OPEN' "
				+ "and branch_id = ?", Long.class, b.businessId(), b.businessId());
		Map<String, Object> bodies = new java.util.LinkedHashMap<>();
		bodies.put(ERP + "/inventory/receipts", Map.of("productId", aProduct, "batchNo", "X1", "expiryDate",
				LocalDate.now().plusYears(1).toString(), "quantity", 5, "purchaseCost", 10, "sellingPrice", 12, "mrp", 15));
		bodies.put(ERP + "/sales/pos/quote", Map.of("customerId", aCustomer, "lines", List.of(Map.of("productId", aProduct, "quantity", 1))));
		bodies.put(ERP + "/sales/pos/sales", Map.of("idempotencyKey", unique("bill"), "sessionId", bSession, "lines", List.of(Map.of("productId", aProduct, "quantity", 1)),
				"payments", List.of(Map.of("method", "CASH", "amount", 25))));
		bodies.put(ERP + "/sales/returns", Map.of("invoiceId", aInvoice, "reason", "x", "refundMethod", "CREDIT",
				"lines", List.of(Map.of("invoiceLineId", aLine, "quantity", 1))));
		bodies.put(ERP + "/purchasing/invoices", Map.of("supplierId", aSupplier, "supplierInvoiceNo", "Z", "invoiceDate",
				LocalDate.now().toString(), "lines", List.of(Map.of("productId", aProduct, "batchNo", "Z", "quantity", 1, "rate", 1))));
		bodies.put(ERP + "/employees/assignments", Map.of("userId", aUser, "branchId", bBranch, "roleId", bRole));
		bodies.put(ERP + "/inventory/expiry/write-off", Map.of("batchId", aBatch, "reason", "x"));
		Long bCash = getList(ERP + "/payments/accounts", b.owner()).stream().filter(x -> "CASH".equals(x.get("kind")))
				.map(x -> ((Number) x.get("id")).longValue()).findFirst().orElseThrow();
		bodies.put(ERP + "/payments", Map.of("direction", "IN", "partyType", "CUSTOMER", "partyId", aCustomer, "amount", 10,
				"method", "CASH", "cashBankAccountId", bCash));
		for (Map.Entry<String, Object> en : bodies.entrySet()) {
			ResponseEntity<String> r = rest.exchange(en.getKey(), HttpMethod.POST, new HttpEntity<>(en.getValue(), b.owner()),
					String.class);
			int s = r.getStatusCode().value();
			if (s >= 200 && s < 300) {
				problems.add("business B used A's ids in POST " + en.getKey() + " -> " + s + " " + abbreviate(r.getBody()));
			}
		}

		// 5. an employee of the head branch reaches nothing of the second branch
		Integer head = (Integer) get(ERP + "/context", a.owner()).get("branchId");
		Integer second = jdbc.queryForObject("select max(store_id) from lylac_erp.erp_branch where business_id = ?", Integer.class,
				a.businessId());
		Employee manager = addEmployee(head, a.code());
		post(ERP + "/employees/assignments", a.owner(), Map.of("userId", manager.userId(), "branchId", head,
				"roleId", roleId(a, "MANAGER")));
		assertEquals(404, status(HttpMethod.GET, ERP + "/sales/invoices", inBranch(manager.headers(), second), null));
		Set<Long> secondIds = ids(a.businessId(), second);
		secondIds.removeAll(ids(a.businessId(), head));
		secondIds.removeAll(businessLevelIds(a.businessId()));
		assertTrue(secondIds.size() > 5, "the second branch has " + secondIds.size() + " ids to try");
		for (Endpoint e : endpoints) {
			if (e.platform() || !e.pattern().contains("{")) {
				continue;
			}
			for (Long id : secondIds) {
				String url = fill(e.pattern(), String.valueOf(id));
				ResponseEntity<String> r = exchangeRaw(e.method(), url, manager.headers());
				calls++;
				int s = r.getStatusCode().value();
				if (s >= 200 && s < 300 && !harmless(e, r.getBody(), "SECOND-BRANCH")) {
					problems.add("head-branch manager " + e.method() + " " + url + " -> " + s + " " + abbreviate(r.getBody()));
				}
			}
		}
		assertEquals(List.of(), problems, calls + " calls by id across " + endpoints.size() + " endpoints");
	}

	// ---------------------------------------------------------------- the data

	/** A business with a record in most ERP tables, every name carrying the marker; a second branch with its own stock and sale. */
	private Pharmacy rich(String prefix, String marker) throws Exception {
		Pharmacy p = activatedPharmacy(prefix);
		registerGst(p, "REGULAR", "08");
		post(ERP + "/inventory/activation", p.owner(), null);
		Map<String, Object> settings = new HashMap<>(get(ERP + "/configuration", p.owner()));
		settings.put("creditSalesEnabled", true);
		exchange(HttpMethod.PUT, ERP + "/configuration", p.owner(), settings, String.class);
		Long product = newProduct(p, unique(marker), 0, "30049099", 12.0);
		Long supplier = id(post(ERP + "/purchasing/suppliers", p.owner(), Map.of("name", marker + " supplier", "stateCode", "08",
				"paymentTermsDays", 30, "openingBalance", 100)));
		Map<String, Object> line = new HashMap<>(Map.of("productId", product, "batchNo", marker.substring(0, 4) + "B1",
				"expiryDate", LocalDate.now().plusYears(2).toString(), "mrp", 120, "sellingPrice", 112, "quantity", 50,
				"freeQuantity", 0, "rate", 50, "discountPercent", 0));
		Long bill = id(post(ERP + "/purchasing/invoices", p.owner(), Map.of("supplierId", supplier, "supplierInvoiceNo",
				marker + "-1", "invoiceDate", LocalDate.now().toString(), "roundOff", 0, "lines", List.of(line))));
		post(ERP + "/purchasing/invoices/" + bill + "/receive", p.owner(), null);
		Map<String, Object> cust = new HashMap<>(Map.of("name", marker + " customer", "creditAllowed", true, "creditLimit", 10000,
				"creditDays", 30));
		Long customer = id(post(ERP + "/sales/customers", p.owner(), cust));
		Long session = id(post(ERP + "/sales/pos/sessions", p.owner(), Map.of("counterName", marker, "openingFloat", 0)));
		Map<String, Object> sl = Map.of("productId", product, "quantity", 3, "discountPercent", 0);
		Object total = post(ERP + "/sales/pos/quote", p.owner(), Map.of("customerId", customer, "lines", List.of(sl))).get("grandTotal");
		Map<String, Object> inv = post(ERP + "/sales/pos/sales", p.owner(), Map.of("idempotencyKey", unique("bill"), "sessionId", session, "customerId", customer,
				"lines", List.of(sl), "payments", List.of(Map.of("method", "CREDIT", "amount", total))));
		post(ERP + "/sales/returns", p.owner(), Map.of("invoiceId", inv.get("id"), "reason", marker + " return", "refundMethod",
				"CREDIT", "lines", List.of(Map.of("invoiceLineId", ((Map<?, ?>) ((List<?>) inv.get("lines")).get(0)).get("id"),
						"quantity", 1))));
		Long cash = getList(ERP + "/payments/accounts", p.owner()).stream().filter(x -> "CASH".equals(x.get("kind")))
				.map(x -> ((Number) x.get("id")).longValue()).findFirst().orElseThrow();
		post(ERP + "/payments", p.owner(), Map.of("direction", "IN", "partyType", "CUSTOMER", "partyId", customer,
				"cashBankAccountId", cash, "amount", 50, "method", "CASH", "reference", marker.substring(0, 4)));
		Long category = getList(ERP + "/expenses/categories", p.owner()).stream().map(x -> ((Number) x.get("id")).longValue())
				.findFirst().orElseThrow();
		post(ERP + "/expenses", p.owner(), Map.of("categoryId", category, "taxableAmount", 200, "expenseDate",
				LocalDate.now().toString(), "payee", marker + " landlord", "description", marker + " expense", "paidFromAccountId", cash));
		Long doc = getList(ERP + "/documents", p.owner()).stream().map(x -> ((Number) x.get("id")).longValue()).findFirst().orElseThrow();
		post(ERP + "/documents/" + doc + "/attachments", p.owner(), Map.of("fileName", marker + ".pdf", "data",
				Base64.getEncoder().encodeToString("%PDF-1.4 x".getBytes())));
		post(ERP + "/imports", p.owner(), Map.of("kind", "CUSTOMERS", "fileName", marker + ".csv", "content", "name\n" + marker + " imported\n"));
		post(ERP + "/reports/exports", p.owner(), Map.of("report", "CURRENT_STOCK", "format", "csv"));
		post(ERP + "/roles", p.owner(), Map.of("code", "R" + marker.substring(4), "name", marker + " role",
				"permissions", List.of("inventory.view")));
		post(ERP + "/support-access", p.owner(), Map.of("hours", 1, "reason", marker + " support"));
		// a second branch with its own stock and sale, its ids apart from the head branch's
		skipIds();
		Integer second = addBranch(p, marker + " second branch");
		HttpHeaders inSecond = inBranch(p.owner(), second);
		post(ERP + "/inventory/receipts", inSecond, Map.of("productId", product, "batchNo", "SECOND-BRANCH", "expiryDate",
				LocalDate.now().plusYears(1).toString(), "quantity", 20, "purchaseCost", 40, "sellingPrice", 112, "mrp", 120));
		Long s2 = id(post(ERP + "/sales/pos/sessions", inSecond, Map.of("counterName", "SECOND-BRANCH", "openingFloat", 0)));
		Object t2 = post(ERP + "/sales/pos/quote", inSecond, Map.of("lines", List.of(sl))).get("grandTotal");
		post(ERP + "/sales/pos/sales", inSecond, Map.of("idempotencyKey", unique("bill"), "sessionId", s2, "lines", List.of(sl),
				"payments", List.of(Map.of("method", "CASH", "amount", t2))));
		return p;
	}

	/** Moves every ERP id sequence on by a million, so records made after this never share an id with those made before. */
	private void skipIds() {
		for (String seq : jdbc.queryForList("select sequencename from pg_sequences where schemaname = 'lylac_erp'", String.class)) {
			jdbc.queryForObject("select setval('lylac_erp.\"" + seq + "\"', coalesce((select last_value from pg_sequences "
					+ "where schemaname = 'lylac_erp' and sequencename = ?), 1) + 1000000)", Long.class, seq);
		}
	}

	/** Every id of every ERP table of a business (of one branch, when given), and its product ids. */
	private Set<Long> ids(Integer businessId, Integer branchId) {
		Set<Long> ids = new TreeSet<>();
		for (String table : jdbc.queryForList("select table_name from information_schema.columns where table_schema = 'lylac_erp' "
				+ "and column_name = 'business_id' and table_name in (select table_name from information_schema.columns "
				+ "where table_schema = 'lylac_erp' and column_name = 'id')", String.class)) {
			boolean branchTable = Boolean.TRUE.equals(jdbc.queryForObject("select count(*) > 0 from information_schema.columns "
					+ "where table_schema = 'lylac_erp' and table_name = ? and column_name = 'branch_id'", Boolean.class, table));
			if (branchId != null && !branchTable) {
				continue;
			}
			ids.addAll(jdbc.queryForList("select id from lylac_erp." + table + " where business_id = ?"
					+ (branchId != null ? " and branch_id = ?" : ""), Long.class,
					branchId != null ? new Object[] { businessId, branchId } : new Object[] { businessId }));
		}
		if (branchId == null) {
			ids.addAll(jdbc.queryForList("select product_id from salesmanager.product where merchant_id in "
					+ "(select store_id from lylac_erp.erp_branch where business_id = ?)", Long.class, businessId));
			ids.addAll(jdbc.queryForList("select store_id::bigint from lylac_erp.erp_branch where business_id = ?", Long.class, businessId));
		}
		return ids;
	}

	/** Ids of the business's records that belong to no branch (customers, suppliers, roles...), which every branch may see. */
	private Set<Long> businessLevelIds(Integer businessId) {
		Set<Long> ids = new TreeSet<>();
		for (String table : jdbc.queryForList("select c.table_name from information_schema.columns c where c.table_schema = 'lylac_erp' "
				+ "and c.column_name = 'business_id' and exists (select 1 from information_schema.columns i where i.table_schema = "
				+ "'lylac_erp' and i.table_name = c.table_name and i.column_name = 'id') and not exists (select 1 from "
				+ "information_schema.columns b where b.table_schema = 'lylac_erp' and b.table_name = c.table_name and "
				+ "b.column_name = 'branch_id')", String.class)) {
			ids.addAll(jdbc.queryForList("select id from lylac_erp." + table + " where business_id = ?", Long.class, businessId));
		}
		return ids;
	}


	// ---------------------------------------------------------------- endpoints

	private List<Endpoint> endpoints() {
		List<Endpoint> out = new ArrayList<>();
		for (Map.Entry<RequestMappingInfo, HandlerMethod> m : mappings.getHandlerMethods().entrySet()) {
			RequestMappingInfo info = m.getKey();
			if (info.getPathPatternsCondition() == null) {
				continue;
			}
			boolean platform = AnnotatedElementUtils.hasAnnotation(m.getValue().getBeanType(), PlatformEndpoint.class)
					|| AnnotatedElementUtils.hasAnnotation(m.getValue().getMethod(), PlatformEndpoint.class);
			for (String pattern : info.getPathPatternsCondition().getPatternValues()) {
				if (!pattern.startsWith(ERP)) {
					continue;
				}
				Set<RequestMethod> methods = info.getMethodsCondition().getMethods();
				for (RequestMethod rm : methods.isEmpty() ? Set.of(RequestMethod.GET) : methods) {
					out.add(new Endpoint(pattern, HttpMethod.valueOf(rm.name()), platform));
				}
			}
		}
		out.sort((x, y) -> (x.pattern() + x.method()).compareTo(y.pattern() + y.method()));
		return out;
	}

	private static String fill(String pattern, String number) {
		Matcher m = VAR.matcher(pattern);
		StringBuilder b = new StringBuilder();
		while (m.find()) {
			String name = m.group(1);
			m.appendReplacement(b, TEXT_VARS.getOrDefault(name, number));
		}
		m.appendTail(b);
		return b.toString();
	}

	/**
	 * A 2xx answer that cannot be A's record: a pharmacy-wide template, import sample or catalogue row with nothing of A in it,
	 * or a role or permission whose answer is a constant.
	 */
	private static boolean harmless(Endpoint e, String body, String marker) {
		if (body != null && body.contains(marker)) {
			return false;
		}
		return e.method() == HttpMethod.GET && (e.pattern().contains("/templates/") || e.pattern().contains("/samples/")
				|| (e.pattern().endsWith("/reports/{key}")
				|| e.pattern().endsWith("/reports/{key}/export")));
	}

	private int call(HttpMethod method, String url, HttpHeaders who) {
		return exchangeRaw(method, url, who).getStatusCode().value();
	}

	private ResponseEntity<String> exchangeRaw(HttpMethod method, String url, HttpHeaders who) {
		Object body = method == HttpMethod.GET || method == HttpMethod.DELETE ? null : Map.of();
		return rest.exchange(url, method, new HttpEntity<>(body, who), String.class);
	}

	private Long one(String sql, Pharmacy p) {
		return jdbc.queryForObject(sql, Long.class, p.businessId());
	}

	private Long roleId(Pharmacy p, String code) {
		return getList(ERP + "/roles", p.owner()).stream().filter(r -> code.equals(r.get("code"))).map(r -> id(r))
				.findFirst().orElseThrow();
	}

	private static long id(Map<String, Object> m) {
		return ((Number) m.get("id")).longValue();
	}

	private static String abbreviate(String s) {
		return s == null ? "" : s.length() > 160 ? s.substring(0, 160) : s;
	}
}
