package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Lylac-One's shared medicine list (docs/v2/medicine-list-plan.md) on PostgreSQL. */
class ErpMedicineListIntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final String LIST = ERP + "/platform/products";

	private HttpHeaders admin;

	@BeforeEach
	void platformAdmin() {
		admin = login("admin@lylac-one.com", "password");
	}

	@Test
	void aMedicineKeepsItsUnitsPacksAndGst() {
		String name = unique("Dolo 650");
		Map<String, Object> saved = post(LIST, admin, medicine(name, Map.of()));

		assertEquals("TABLET", saved.get("baseUnit"));
		assertEquals(Boolean.TRUE, saved.get("complete"));
		assertEquals(List.of(Map.of("unitCode", "STRIP", "factor", 15, "sellable", true),
				Map.of("unitCode", "BOX", "factor", 150, "sellable", false)), saved.get("packs"), "smallest first");

		Map<String, Object> change = medicine(name, Map.of("gstRate", 12, "status", "RETIRED",
				"packs", List.of(Map.of("unitCode", "STRIP", "factor", 10))));
		Map<String, Object> changed = put(LIST + "/" + saved.get("id"), change);
		assertEquals(12, ((Number) changed.get("gstRate")).intValue());
		assertEquals(List.of(Map.of("unitCode", "STRIP", "factor", 10, "sellable", true)), changed.get("packs"));
		assertEquals("RETIRED", changed.get("status"));
	}

	@Test
	void theSameMedicineIsRefusedAndAWrongOneSaysWhy() {
		String name = unique("Crocin");
		post(LIST, admin, medicine(name, Map.of()));

		assertEquals(409, status(HttpMethod.POST, LIST, admin, medicine("  " + name.toLowerCase() + " ", Map.of())));
		// another maker or strength is another medicine
		post(LIST, admin, medicine(name, Map.of("manufacturer", "Another Maker")));
		post(LIST, admin, medicine(name, Map.of("strength", "1000 mg")));

		String other = unique("Wrong");
		assertEquals(400, status(HttpMethod.POST, LIST, admin, medicine(" ", Map.of())));
		assertEquals(400, status(HttpMethod.POST, LIST, admin, medicine(other, Map.of("hsnCode", "30045"))));
		assertEquals(400, status(HttpMethod.POST, LIST, admin, medicine(other, Map.of("drugSchedule", "Z"))));
		assertEquals(400, status(HttpMethod.POST, LIST, admin, medicine(other, Map.of("gstRate", 41))));
		assertEquals(400, status(HttpMethod.POST, LIST, admin, medicine(other, Map.of("taxClassId", 999999))));
		assertEquals(400, status(HttpMethod.POST, LIST, admin, medicine(other, Map.of("packs",
				List.of(Map.of("unitCode", "STRIP", "factor", 1))))));
		assertEquals(0, getList(LIST + "?q=" + other, admin).size());
	}

	@Test
	void thePlatformReadsTheListOnePageAtATime() {
		String maker = unique("Maker");
		for (String n : List.of("C", "A", "B")) {
			post(LIST, admin, medicine(n + " " + maker, Map.of("genericName", maker)));
		}

		ResponseEntity<List<Map<String, Object>>> first = rest.exchange(LIST + "?count=2&q=" + maker, HttpMethod.GET,
				new HttpEntity<>(admin), new ParameterizedTypeReference<List<Map<String, Object>>>() {
				});
		assertEquals("3", first.getHeaders().getFirst("X-Total-Count"));
		assertEquals(List.of("A " + maker, "B " + maker), first.getBody().stream().map(m -> m.get("name")).toList());
		assertEquals(0, getList(LIST + "?status=RETIRED&q=" + maker, admin).size());
	}

	@Test
	void aLoadAddsTheGoodLinesAndReportsTheOthers() {
		String name = unique("Load");
		List<Map<String, Object>> lines = List.of(medicine(name + " 1", Map.of()),
				medicine(name + " 2", Map.of("taxClassId", 999999)), medicine(name + " 1", Map.of()),
				medicine(name + " 3", Map.of()));

		List<Map<String, Object>> checked = load(lines, true);
		assertEquals(List.of("ADDED", "REFUSED", "SKIPPED", "ADDED"), checked.stream().map(l -> l.get("outcome")).toList());
		assertEquals(0, getList(LIST + "?q=" + name, admin).size(), "a check saves nothing");

		assertEquals(checked, load(lines, false));
		assertEquals(2, getList(LIST + "?q=" + name, admin).size());
		assertEquals(List.of("SKIPPED", "REFUSED", "SKIPPED", "SKIPPED"),
				load(lines, false).stream().map(l -> l.get("outcome")).toList(), "nothing is overwritten");
		assertEquals(400, status(HttpMethod.POST, LIST + "/load", admin, Map.of("medicines", List.of())));
	}

	@Test
	void aPharmacyReadsTheActiveListAndSeesWhatItAlreadyHas() {
		Pharmacy p = activatedPharmacy("MEDL");
		Pharmacy other = activatedPharmacy("MEDO");
		String name = unique("Shared");
		Object id = post(LIST, admin, medicine(name, Map.of())).get("id");
		post(LIST, admin, medicine(name + " old", Map.of("status", "RETIRED")));

		assertEquals(404, status(HttpMethod.POST, LIST, p.owner(), medicine(unique("No"), Map.of())));
		assertEquals(404, status(HttpMethod.POST, LIST + "/load", p.owner(), Map.of("medicines", List.of())));

		List<Map<String, Object>> found = getList(ERP + "/catalog/global?q=" + name, p.owner());
		assertEquals(1, found.size(), "a retired medicine is not offered");
		assertNull(found.get(0).get("productId"));

		Long product = newProduct(p, unique("medl"), 0, null, null);
		assertEquals(200, status(HttpMethod.PUT, ERP + "/catalog/products/" + product + "/link", p.owner(),
				Map.of("globalProductId", id)));
		assertEquals(product.intValue(), ((Number) getList(ERP + "/catalog/global?q=" + name, p.owner()).get(0)
				.get("productId")).intValue());
		assertNull(getList(ERP + "/catalog/global?q=" + name, other.owner()).get(0).get("productId"),
				"another pharmacy's product is never shown");
	}

	private static Map<String, Object> medicine(String name, Map<String, Object> more) {
		Map<String, Object> m = new HashMap<>(Map.of("name", name, "strength", "650 mg", "manufacturer", "Test Maker",
				"hsnCode", "30049099", "drugSchedule", "H", "prescriptionRequired", true, "baseUnit", "TABLET",
				"gstRate", 5));
		m.put("packs", List.of(Map.of("unitCode", "BOX", "factor", 150, "sellable", false),
				Map.of("unitCode", "STRIP", "factor", 15)));
		m.putAll(more);
		return m;
	}

	private List<Map<String, Object>> load(List<Map<String, Object>> lines, boolean check) {
		ResponseEntity<List<Map<String, Object>>> r = rest.exchange(LIST + "/load", HttpMethod.POST,
				new HttpEntity<>(Map.of("medicines", lines, "check", check), admin),
				new ParameterizedTypeReference<List<Map<String, Object>>>() {
				});
		assertEquals(HttpStatus.OK, r.getStatusCode(), String.valueOf(r.getBody()));
		assertTrue(r.getBody().size() == lines.size());
		return r.getBody();
	}

	private Map<String, Object> put(String url, Object body) {
		ResponseEntity<Map<String, Object>> r = rest.exchange(url, HttpMethod.PUT, new HttpEntity<>(body, admin),
				new ParameterizedTypeReference<Map<String, Object>>() {
				});
		assertEquals(HttpStatus.OK, r.getStatusCode(), String.valueOf(r.getBody()));
		return r.getBody();
	}
}
