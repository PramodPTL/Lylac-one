package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * The earlier import files and the audit trail as lists on PostgreSQL (ADR 0052): paged, filtered and sorted
 * by the API with a total, no row twice or missing between pages, and never another pharmacy's rows.
 */
class ErpHistoryListsIntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final String IMP = ERP + "/imports";
	private static final String AUDIT = ERP + "/audit";

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void earlierFilesArePagedFilteredAndSorted() {
		Pharmacy p = activatedPharmacy("HIM");
		Long ready = file(p.owner(), "CUSTOMERS", "Customers May.csv", "name\nAsha\n");
		Long done = file(p.owner(), "CUSTOMERS", "customers june.csv", "name\nRavi\n");
		Long wrong = file(p.owner(), "SUPPLIERS", "Agencies.csv", "name\n\"\"\n");
		post(IMP + "/" + done + "/commit", p.owner(), null);
		assertEquals("INVALID", get(IMP + "/" + wrong, p.owner()).get("status"));

		// newest first when nothing is asked for, as before, now with the total
		ResponseEntity<List<Map<String, Object>>> all = list(IMP, p.owner());
		assertEquals(List.of(wrong, done, ready), ids(all));
		assertEquals("3", all.getHeaders().getFirst("X-Total-Count"));
		assertFalse(all.getBody().get(0).containsKey("content"));

		assertEquals(List.of(done, ready), ids(list(IMP + "?q=CUSTOMERS&kind=customers", p.owner())));
		assertEquals(List.of(done), ids(list(IMP + "?status=COMMITTED", p.owner())));
		assertEquals(List.of(wrong, done, ready), ids(list(IMP + "?sort=name&direction=asc", p.owner())));
		assertEquals(List.of(done, wrong, ready), ids(list(IMP + "?sort=status", p.owner())));
		LocalDate today = LocalDate.now();
		assertEquals(3, list(IMP + "?from=" + today + "&to=" + today, p.owner()).getBody().size());
		assertEquals(0, list(IMP + "?from=" + today.plusDays(1), p.owner()).getBody().size());
		assertEquals(0, list(IMP + "?to=" + today.minusDays(1), p.owner()).getBody().size());
		assertEquals(List.of(ready), ids(list(IMP + "?page=1&count=2", p.owner())));
		for (String bad : List.of("sort=content", "status=LOST", "kind=PEOPLE", "sort=name&direction=up", "from=yesterday")) {
			assertEquals(400, status(HttpMethod.GET, IMP + "?" + bad, p.owner(), null), bad);
		}
	}

	@Test
	void earlierFilesStayInTheirBranchAndPharmacy() throws Exception {
		Pharmacy p = activatedPharmacy("HIB");
		file(p.owner(), "CUSTOMERS", "mine.csv", "name\nAsha\n");
		HttpHeaders second = inBranch(p.owner(), addBranch(p, "Second"));
		Pharmacy other = activatedPharmacy("HIO");
		for (HttpHeaders who : List.of(second, other.owner())) {
			ResponseEntity<List<Map<String, Object>>> found = list(IMP + "?q=mine", who);
			assertTrue(found.getBody().isEmpty());
			assertEquals("0", found.getHeaders().getFirst("X-Total-Count"));
		}
	}

	@Test
	void theAuditTrailIsFilteredAndSorted() {
		Pharmacy p = activatedPharmacy("HAU");
		event(p, 5, "asha@example.com", "SalesInvoice", "SELL", "{\"number\":\"SI/77\"}");
		event(p, 5, "ravi@example.com", "Payment", "RECORD", "{\"number\":\"RCT/12\"}");
		event(p, 3, "asha@example.com", "Payment", "REVERSE", null);
		event(p, 3, "asha@example.com", "SomethingNew", "RECORD", null);
		LocalDate day = LocalDate.now();
		String old = "to=" + day.minusDays(2) + "&";

		assertEquals(List.of("SomethingNew", "Payment", "Payment", "SalesInvoice"), types(AUDIT + "?" + old, p));
		assertEquals(List.of("Payment", "SalesInvoice"),
				types(AUDIT + "?from=" + day.minusDays(5) + "&to=" + day.minusDays(5), p));
		assertEquals(List.of("SomethingNew", "Payment", "SalesInvoice"), types(AUDIT + "?" + old + "user=asha@example.com", p));
		assertEquals(List.of("SomethingNew", "Payment"), types(AUDIT + "?" + old + "action=RECORD", p));
		assertEquals(List.of("Payment", "Payment"), types(AUDIT + "?" + old + "module=MONEY", p));
		assertEquals(List.of("SomethingNew"), types(AUDIT + "?" + old + "module=OTHER", p));
		assertEquals(List.of("SalesInvoice"), types(AUDIT + "?q=si/77", p));
		assertEquals(List.of("Payment", "Payment", "SomethingNew", "SalesInvoice"),
				types(AUDIT + "?" + old + "sort=module&direction=asc", p));
		assertEquals("ravi@example.com", list(AUDIT + "?" + old + "sort=user&direction=desc", p.owner()).getBody().get(0).get("actor"));
		assertEquals("SELL", list(AUDIT + "?" + old + "sort=action&direction=desc", p.owner()).getBody().get(0).get("action"));
		assertEquals("MONEY", list(AUDIT + "?" + old + "action=REVERSE", p.owner()).getBody().get(0).get("module"));
		for (String bad : List.of("sort=before_json", "module=KITCHEN", "sort=date&direction=up")) {
			assertEquals(400, status(HttpMethod.GET, AUDIT + "?" + bad, p.owner(), null), bad);
		}

		Map<String, Object> choices = get(AUDIT + "/choices", p.owner());
		assertTrue(((List<?>) choices.get("users")).containsAll(List.of("asha@example.com", "ravi@example.com")));
		assertTrue(((List<?>) choices.get("actions")).contains("REVERSE"));
	}

	@Test
	void eventsOfTheSameMomentAreEachOnOnePage() {
		Pharmacy p = activatedPharmacy("HAP");
		for (int i = 0; i < 7; i++) {
			event(p, 4, "asha@example.com", "Payment", "RECORD", null);
		}
		for (String sort : List.of("date", "user", "action", "module")) {
			List<Long> seen = new ArrayList<>();
			for (int page = 0; page < 3; page++) {
				ResponseEntity<List<Map<String, Object>>> r = list(AUDIT + "?to=" + LocalDate.now().minusDays(4) + "&count=3&page="
						+ page + "&sort=" + sort + "&direction=desc", p.owner());
				assertEquals("7", r.getHeaders().getFirst("X-Total-Count"));
				seen.addAll(ids(r));
			}
			assertEquals(7, seen.size(), sort);
			assertEquals(7, seen.stream().distinct().count(), sort + ": " + seen);
		}
	}

	@Test
	void theAuditTrailIsReadOnlyAndOnlyOnesOwn() {
		Pharmacy p = activatedPharmacy("HAS");
		Pharmacy other = activatedPharmacy("HAT");
		event(p, 1, "asha@example.com", "Payment", "SECRET_MARK", null);
		assertTrue(list(AUDIT + "?action=SECRET_MARK", other.owner()).getBody().isEmpty());
		assertTrue(list(AUDIT + "?user=asha@example.com", other.owner()).getBody().isEmpty());
		Map<String, Object> choices = get(AUDIT + "/choices", other.owner());
		assertFalse(((List<?>) choices.get("users")).contains("asha@example.com"));
		assertFalse(((List<?>) choices.get("actions")).contains("SECRET_MARK"));
		for (HttpMethod write : List.of(HttpMethod.POST, HttpMethod.PUT, HttpMethod.DELETE)) {
			assertTrue(status(write, AUDIT, p.owner(), write == HttpMethod.DELETE ? null : Map.of()) >= 400, write.name());
		}

		// staff without the audit permission see neither the trail nor its choices
		Employee cashier = addEmployee(p.businessId(), p.code());
		Long role = getList(ERP + "/roles", p.owner()).stream().filter(r -> "CASHIER".equals(r.get("code")))
				.map(r -> ((Number) r.get("id")).longValue()).findFirst().orElseThrow();
		post(ERP + "/employees/assignments", p.owner(), Map.of("userId", cashier.userId(), "branchId", p.businessId(),
				"roleId", role));
		for (String path : List.of(AUDIT, AUDIT + "/choices", IMP)) {
			assertEquals(403, status(HttpMethod.GET, path, inBranch(cashier.headers(), p.businessId()), null), path);
		}
	}

	// ---- helpers ----

	private Long file(HttpHeaders who, String kind, String name, String content) {
		return ((Number) post(IMP, who, Map.of("kind", kind, "fileName", name, "content", content)).get("id")).longValue();
	}

	/** An audit record of some days ago, at noon. */
	private void event(Pharmacy p, int daysAgo, String actor, String type, String action, String after) {
		jdbc.update("insert into lylac_erp.erp_audit_event (business_id, actor_name, entity_type, entity_id, action, after_json, "
				+ "occurred_at) values (?, ?, ?, '1', ?, ?, ?)", p.businessId(), actor, type, action, after,
				java.sql.Timestamp.from(LocalDate.now().minusDays(daysAgo).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant()));
	}

	private List<String> types(String url, Pharmacy p) {
		return list(url, p.owner()).getBody().stream().map(r -> String.valueOf(r.get("entityType"))).toList();
	}

	private static List<Long> ids(ResponseEntity<List<Map<String, Object>>> r) {
		return r.getBody().stream().map(x -> ((Number) x.get("id")).longValue()).toList();
	}

	private ResponseEntity<List<Map<String, Object>>> list(String url, HttpHeaders who) {
		ResponseEntity<List<Map<String, Object>>> r = rest.exchange(url, HttpMethod.GET, new HttpEntity<>(who),
				new ParameterizedTypeReference<List<Map<String, Object>>>() {
				});
		assertEquals(HttpStatus.OK, r.getStatusCode(), url + " " + r.getBody());
		return r;
	}
}
