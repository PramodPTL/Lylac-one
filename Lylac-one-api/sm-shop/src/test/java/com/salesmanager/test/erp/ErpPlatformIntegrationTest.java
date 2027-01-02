package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.reference.language.LanguageService;
import com.salesmanager.core.business.services.user.GroupService;
import com.salesmanager.core.business.services.user.UserService;
import com.salesmanager.core.model.user.User;

/**
 * Phase 11 acceptance criteria (implementation-plan.md, phase 11; V11.1 and V11.3 per D3) on
 * PostgreSQL: Lylac-One's own book is separate from every pharmacy's, and no pharmacy transaction ever
 * creates a platform entry; platform users hold a separate permission set; platform users read a
 * pharmacy's books only while that pharmacy's owner has granted support access, and each read is
 * audited in the pharmacy's own trail.
 */
class ErpPlatformIntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final String PLAT = ERP + "/platform";

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private UserService users;

	@Autowired
	private GroupService groups;

	@Autowired
	private MerchantStoreService stores;

	@Autowired
	private LanguageService languages;

	@Autowired
	private PasswordEncoder passwords;

	@Test
	void thePlatformBookIsSeparateFromEveryPharmacyBook() {
		HttpHeaders admin = login("admin@lylac-one.com", "password");
		Pharmacy p = activatedPharmacy("PLB");
		// pharmacy activity: an opening balance posts in the pharmacy's own book
		post(ERP + "/purchasing/suppliers", p.owner(), Map.of("name", "Opening supplier", "stateCode", "08",
				"paymentTermsDays", 10, "openingBalance", 500));

		List<Map<String, Object>> accounts = getList(PLAT + "/books/accounts", admin);
		Long bank = account(accounts, "1110"), capital = account(accounts, "3100"), hosting = account(accounts, "5400"),
				receivable = account(accounts, "1200");
		assertTrue(accounts.stream().anyMatch(a -> "Subscription income".equals(a.get("name"))));
		assertEquals("PLATFORM", jdbc.queryForObject("select owner_type from lylac_erp.erp_accounting_book where business_id = 0",
				String.class));

		Map<String, Object> funded = post(PLAT + "/books/journals", admin, journal("Founders put money in",
				line(bank, 100000, 0), line(capital, 0, 100000)));
		assertTrue(String.valueOf(funded.get("number")).startsWith("PLATFORM/JV/"), String.valueOf(funded.get("number")));
		assertEquals("PLATFORM_MANUAL", funded.get("sourceType"));
		Map<String, Object> hostingBill = post(PLAT + "/books/journals", admin, journal("Server rent for December",
				line(hosting, 5000, 0), line(bank, 0, 5000)));
		// accounts kept by documents cannot take a hand-made entry here either
		assertEquals(400, status(HttpMethod.POST, PLAT + "/books/journals", admin, journal("x",
				line(receivable, 10, 0), line(bank, 0, 10))));

		Map<String, Object> tb = get(PLAT + "/books/trial-balance", admin);
		assertMoney(String.valueOf(tb.get("totalCredit")), tb.get("totalDebit"));
		Map<String, Object> pl = get(PLAT + "/books/profit-and-loss", admin);
		assertMoney("5000", ((Map<?, ?>) pl.get("expenses")).get("total"));
		Map<String, Object> reversal = post(PLAT + "/books/journals/" + id(hostingBill) + "/reverse", admin,
				Map.of("reason", "Billed twice"));
		assertEquals("PLATFORM_REVERSAL", reversal.get("sourceType"));
		assertEquals(3, getList(PLAT + "/books/journals", admin).size());

		// nothing a pharmacy does lands in the platform book, and nothing of the platform in a pharmacy's
		assertEquals(0, jdbc.queryForObject("select count(*) from lylac_erp.erp_journal_entry where business_id = 0 "
				+ "and source_type not like 'PLATFORM\\_%'", Integer.class));
		assertEquals(0, jdbc.queryForObject("select count(*) from lylac_erp.erp_journal_entry where business_id <> 0 "
				+ "and source_type like 'PLATFORM\\_%'", Integer.class));
		assertTrue(jdbc.queryForObject("select count(*) from lylac_erp.erp_journal_entry where business_id = ?",
				Integer.class, p.businessId()) > 0);
		// and the database refuses it even if code tried
		Long platformEntry = id(funded);
		Long pharmacyEntry = jdbc.queryForObject("select min(id) from lylac_erp.erp_journal_entry where business_id = ?",
				Long.class, p.businessId());
		assertTrue(assertThrows(Exception.class, () -> copyEntry(platformEntry, "MANUAL")).getMessage()
				.contains("does not belong"));
		assertTrue(assertThrows(Exception.class, () -> copyEntry(pharmacyEntry, "PLATFORM_MANUAL")).getMessage()
				.contains("does not belong"));

		// each side's endpoints do not exist for the other
		assertEquals(404, status(HttpMethod.GET, PLAT + "/books/accounts", p.owner(), null));
		assertEquals(404, status(HttpMethod.GET, ERP + "/accounting/trial-balance", admin, null));
	}

	@Test
	void platformUsersReadAPharmacysBooksOnlyUnderItsOwnersGrant() {
		HttpHeaders admin = login("admin@lylac-one.com", "password");
		Pharmacy p = activatedPharmacy("PLS");
		Pharmacy other = activatedPharmacy("PLSX");
		post(ERP + "/purchasing/suppliers", p.owner(), Map.of("name", "Supplier with a balance", "stateCode", "08",
				"paymentTermsDays", 10, "openingBalance", 750));
		String supportEmail = unique("support").toLowerCase() + "@example.com";
		Long support = platformUser(supportEmail);
		HttpHeaders agent = login(supportEmail, PASSWORD);

		// a new platform user holds nothing until given it; the first admin holds everything
		assertTrue(((List<?>) get(PLAT + "/me", agent).get("permissions")).isEmpty());
		// with platform.taxclasses.manage (GST fix plan phase 2) and platform.products.manage (medicine list plan)
		assertEquals(7, ((List<?>) get(PLAT + "/me", admin).get("permissions")).size());
		assertEquals(403, status(HttpMethod.GET, PLAT + "/books/accounts", agent, null));
		assertEquals(403, status(HttpMethod.GET, PLAT + "/users", agent, null));
		exchange(HttpMethod.PUT, PLAT + "/users/" + support + "/permissions/platform.books.view", admin, null, List.class);
		assertEquals(200, status(HttpMethod.GET, PLAT + "/books/accounts", agent, null));
		assertEquals(403, status(HttpMethod.POST, PLAT + "/books/journals", agent, journal("x", line(1L, 1, 0), line(2L, 0, 1))));
		Long firstAdmin = getList(PLAT + "/users", admin).stream().filter(u -> Boolean.TRUE.equals(u.get("firstAdmin")))
				.map(u -> ((Number) u.get("userId")).longValue()).findFirst().orElseThrow();
		assertEquals(409, status(HttpMethod.DELETE, PLAT + "/users/" + firstAdmin + "/permissions/platform.books.view", admin, null));
		Long ownerId = getList(ERP + "/employees", p.owner()).stream().filter(e -> Boolean.TRUE.equals(e.get("owner")))
				.map(e -> ((Number) e.get("userId")).longValue()).findFirst().orElseThrow();
		assertEquals(404, status(HttpMethod.PUT, PLAT + "/users/" + ownerId + "/permissions/platform.books.view", admin, null),
				"a pharmacy owner is not a platform user");

		// without the support permission, or without the pharmacy's grant, the books stay closed
		String books = PLAT + "/support/" + p.businessId() + "/trial-balance";
		assertEquals(403, status(HttpMethod.GET, books, agent, null));
		exchange(HttpMethod.PUT, PLAT + "/users/" + support + "/permissions/platform.support.read", admin, null, List.class);
		assertEquals(403, status(HttpMethod.GET, books, agent, null));

		// only the owner grants, for a limited time
		Integer branch = (Integer) get(ERP + "/context", p.owner()).get("branchId");
		Employee manager = addEmployee(branch, p.code());
		post(ERP + "/employees/assignments", p.owner(), Map.of("userId", manager.userId(), "branchId", branch,
				"roleId", roleId(p, "MANAGER")));
		assertEquals(403, status(HttpMethod.POST, ERP + "/support-access", manager.headers(),
				Map.of("hours", 2, "reason", "Help with GST report")));
		assertEquals(400, status(HttpMethod.POST, ERP + "/support-access", p.owner(), Map.of("hours", 100, "reason", "x")));
		Map<String, Object> grant = post(ERP + "/support-access", p.owner(), Map.of("hours", 2,
				"reason", "Help reconciling the supplier balance"));
		assertEquals(Boolean.TRUE, grant.get("active"));
		assertEquals(1, getList(PLAT + "/support/grants", agent).stream()
				.filter(g -> p.businessId().equals(g.get("businessId"))).count());

		Map<String, Object> tb = get(books, agent);
		assertTrue(((List<?>) tb.get("rows")).size() > 0);
		assertMoney(String.valueOf(tb.get("totalCredit")), tb.get("totalDebit"));
		assertEquals(200, status(HttpMethod.GET, PLAT + "/support/" + p.businessId() + "/profit-and-loss", agent, null));
		// the pharmacy sees who looked, in its own audit trail
		assertEquals(2, jdbc.queryForObject("select count(*) from lylac_erp.erp_audit_event where business_id = ? "
				+ "and entity_type = 'SupportRead' and actor_user_id = ?", Integer.class, p.businessId(), support));
		// another pharmacy's grant does not open this one, and this one's does not open another
		assertEquals(403, status(HttpMethod.GET, PLAT + "/support/" + other.businessId() + "/trial-balance", agent, null));

		// the owner takes it back; the books close at once
		exchange(HttpMethod.DELETE, ERP + "/support-access/" + id(grant), p.owner(), null, Map.class);
		assertEquals(403, status(HttpMethod.GET, books, agent, null));
		assertFalse(Boolean.TRUE.equals(getList(ERP + "/support-access", p.owner()).get(0).get("active")));

		// platform reports list pharmacies without any of their figures
		exchange(HttpMethod.PUT, PLAT + "/users/" + support + "/permissions/platform.reports.view", admin, null, List.class);
		List<Map<String, Object>> businesses = getList(PLAT + "/reports/businesses", agent);
		Map<String, Object> row = businesses.stream().filter(b -> p.businessId().equals(b.get("business_id"))).findFirst()
				.orElseThrow();
		assertFalse(row.containsKey("balance"));
		assertEquals(Boolean.FALSE, row.get("support_open"));
		assertEquals(1, jdbc.queryForObject("select count(*) from lylac_erp.erp_audit_event where business_id = 0 "
				+ "and entity_type = 'PlatformPermission' and entity_id = ? and action = 'GRANT' "
				+ "and after_json like '%platform.support.read%'", Integer.class, String.valueOf(support)));
	}

	@Test
	void theOverviewFlagsLicencesPerBranchAndShowsTheLastSignIn() throws Exception {
		HttpHeaders admin = login("admin@lylac-one.com", "password");
		Pharmacy p = activatedPharmacy("PLO");
		Integer branch = addBranch(p, "Station Road branch");
		String licence = "update salesmanager.merchant_store set drug_license_number = ?, license_expiry_date = ? where merchant_id = ?";
		jdbc.update(licence, "RJ-20B-1", java.sql.Date.valueOf(LocalDate.now().plusDays(200)), p.businessId());
		jdbc.update(licence, "RJ-20B-2", java.sql.Date.valueOf(LocalDate.now().minusDays(1)), branch);

		Map<String, Object> main = overviewStore(admin, p.businessId());
		Map<String, Object> second = overviewStore(admin, branch);
		assertEquals("VALID", main.get("license_state"));
		assertEquals("EXPIRED", second.get("license_state"));
		assertEquals(-1, ((Number) second.get("license_days_left")).intValue());
		assertEquals(p.businessId(), second.get("business_id"));
		assertEquals(Boolean.TRUE, second.get("branch"));
		assertTrue(main.get("last_sign_in") != null, "the owner has just signed in");
		jdbc.update(licence, "RJ-20B-2", java.sql.Date.valueOf(LocalDate.now().plusDays(60)), branch);
		assertEquals("EXPIRING", overviewStore(admin, branch).get("license_state"));
		jdbc.update(licence, " ", null, branch);
		assertEquals("MISSING", overviewStore(admin, branch).get("license_state"));

		// only platform users who may see platform reports, and never a pharmacy
		String agent = unique("viewer").toLowerCase() + "@example.com";
		platformUser(agent);
		assertEquals(403, status(HttpMethod.GET, PLAT + "/reports/overview", login(agent, PASSWORD), null));
		assertEquals(404, status(HttpMethod.GET, PLAT + "/reports/overview", p.owner(), null));
	}

	// ---------------------------------------------------------------- helpers

	@SuppressWarnings("unchecked")
	private Map<String, Object> overviewStore(HttpHeaders admin, Integer storeId) {
		return ((List<Map<String, Object>>) get(PLAT + "/reports/overview", admin).get("stores")).stream()
				.filter(s -> storeId.equals(s.get("store_id"))).findFirst().orElseThrow();
	}

	/** A second platform (SUPERADMIN) user in the platform store, as an installation would add one. */
	private Long platformUser(String email) {
		return new TransactionTemplate(transactionManager).execute(s -> {
			try {
				User u = new User();
				u.setAdminName(email);
				u.setAdminEmail(email);
				u.setFirstName("Neha");
				u.setLastName("Support");
				u.setAdminPassword(passwords.encode(PASSWORD));
				u.setMerchantStore(stores.getByCode("DEFAULT"));
				u.setDefaultLanguage(languages.defaultLanguage());
				u.setGroups(new ArrayList<>(List.of(groups.findByName("SUPERADMIN"))));
				u.setActive(true);
				users.saveOrUpdate(u);
				return u.getId();
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		});
	}

	/** Copies a journal entry under another source type, as buggy code might, to show the database refuses it. */
	private void copyEntry(Long entryId, String sourceType) {
		List<String> cols = jdbc.queryForList("select column_name from information_schema.columns where table_schema = "
				+ "'lylac_erp' and table_name = 'erp_journal_entry' and column_name not in ('id', 'number', 'source_type', "
				+ "'source_key')", String.class);
		String list = String.join(", ", cols);
		jdbc.update("insert into lylac_erp.erp_journal_entry (" + list + ", number, source_type) select " + list
				+ ", 'COPY-' || id, ? from lylac_erp.erp_journal_entry where id = ?", sourceType, entryId);
	}

	private Long roleId(Pharmacy p, String code) {
		return getList(ERP + "/roles", p.owner()).stream().filter(r -> code.equals(r.get("code"))).map(r -> id(r))
				.findFirst().orElseThrow();
	}

	private static Long account(List<Map<String, Object>> accounts, String code) {
		return accounts.stream().filter(a -> code.equals(a.get("code"))).map(a -> id(a)).findFirst().orElseThrow();
	}

	private static Map<String, Object> line(Long accountId, double debit, double credit) {
		Map<String, Object> l = new HashMap<>();
		l.put("accountId", accountId);
		l.put("debit", debit);
		l.put("credit", credit);
		return l;
	}

	@SafeVarargs
	private static Map<String, Object> journal(String narration, Map<String, Object>... lines) {
		Map<String, Object> j = new HashMap<>();
		j.put("date", LocalDate.now().toString());
		j.put("narration", narration);
		j.put("lines", List.of(lines));
		return j;
	}

	private static long id(Map<String, Object> m) {
		return ((Number) m.get("id")).longValue();
	}

	private static void assertMoney(String expected, Object actual) {
		assertEquals(0, new BigDecimal(expected).compareTo(new BigDecimal(String.valueOf(actual))),
				"expected " + expected + " but was " + actual);
	}
}
