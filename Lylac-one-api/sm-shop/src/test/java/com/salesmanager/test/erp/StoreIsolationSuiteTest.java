package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import jakarta.persistence.EntityManagerFactory;

import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.engine.spi.SharedSessionContractImplementor;
import org.hibernate.generator.BeforeExecutionGenerator;
import org.hibernate.generator.EventType;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.salesmanager.core.business.utils.CoreConfiguration;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Store isolation of the v1 admin API with real records of two stores (audit LYL-BE-002), the
 * counterpart of {@link ErpIsolationSuiteTest}. The routes come from the application's own mappings, so
 * a new admin route is covered without editing this test.
 * <ul>
 * <li>The owner of store B calls every {@code /private} route with every id and code of store A, naming
 * store B and then store A. No answer may hold A's marker.</li>
 * <li>After each write, every database row store A had must still be there unchanged.</li>
 * <li>At the end no row of B may point to a row of A, through any foreign key, also after B has sent A's
 * ids inside request bodies.</li>
 * <li>The same calls with B's own records are the positive control: a route where none succeeds is listed
 * in {@link #NOT_PROVEN}, so a refusal for a bad body is never mistaken for isolation.</li>
 * </ul>
 */
class StoreIsolationSuiteTest extends ErpPostgresTestSupport {

	private static final ObjectMapper JSON = new ObjectMapper();
	private static final Pattern VAR = Pattern.compile("\\{([^}]+)}");
	private static final List<String> SCHEMAS = List.of("salesmanager", "lylac_storefront");
	private static final List<String> SWITCHES = List.of("lylac.storefront.features.offers",
			"lylac.storefront.features.reviews");
	private static final String PNG = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==";

	/**
	 * Routes with an id where store B could not make a successful call on its own record either, so their
	 * refusal of A's record is weaker evidence. That A's rows stay unchanged and unseen is still checked.
	 */
	private static final Set<String> NOT_PROVEN = new TreeSet<>(List.of(
			// the platform administrator's: the role is refused before any record is read
			"PATCH /api/v1/private/customer/{id}/address",
			"PUT /api/v1/private/customer/{id}",
			"POST /api/v1/private/platform/articles/{id}/approve",
			"POST /api/v1/private/platform/articles/{id}/archive",
			"POST /api/v1/private/platform/articles/{id}/reject",
			"POST /api/v1/private/platform/articles/{id}/reopen",
			"POST /api/v1/private/platform/articles/{id}/submit",
			"GET /api/v1/private/platform/articles/{id}",
			"PUT /api/v1/private/platform/articles/{id}",
			"PATCH /api/v1/private/platform/leads/{id}",
			"GET /api/v1/private/platform/support/tickets/{id}",
			"PATCH /api/v1/private/platform/support/tickets/{id}",
			"PUT /api/v1/private/platform/reviewers/{id}",
			"PUT /api/v1/private/platform/reviews/{kind}/{id}/status",
			"DELETE /api/v1/private/cache/store/{storeId}/clear",
			"DELETE /api/v1/private/customer/{id}",
			"DELETE /api/v1/private/store/{code}",
			// closed to a pharmacy: product reviews belong to customers, a password to its user
			"PUT /api/v1/private/products/{id}/reviews/{reviewId}",
			"POST /api/v1/private/products/{id}/reviews",
			"PATCH /api/v1/private/user/{id}/password",
			"DELETE /api/v1/private/products/{id}/reviews/{reviewId}",
			// no record of this kind, or no record at all: retailers, module names, customer reviews, group images
			"GET /api/v1/private/content/boxes/{code}",
			"PUT /api/v1/private/customers/{id}/reviews/{reviewId}",
			"GET /api/v1/private/merchant/{code}/children",
			"GET /api/v1/private/merchant/{code}/stores",
			"GET /api/v1/private/modules/payment/{code}",
			"GET /api/v1/private/modules/shipping/{code}",
			"DELETE /api/v2/private/product/productVariantGroup/{id}/image/{imageId}",
			"DELETE /api/v1/private/customers/{id}/reviews/{reviewId}",
			// B's own record is found, but it is in use, or was already added or removed by an earlier step
			"POST /api/v1/private/catalog/{id}",
			"DELETE /api/v2/private/product/variation/{variationId}",
			"DELETE /api/v1/private/product/{sku}/price/{priceId}",
			"DELETE /api/v1/private/product/option/value/{id}",
			"DELETE /api/v1/private/product/option/{optionId}",
			"DELETE /api/v1/private/product/image/{id}",
			"DELETE /api/v1/private/content/box/{id}",
			"DELETE /api/v1/private/tax/class/{id}",
			"DELETE /api/v1/private/content/{id}",
			"DELETE /api/v2/private/product/{id}",
			// fails for B's own record too (LYL-BE-002 follow-ups in docs/audit/codex-backend-audit.md)
			"POST /api/v1/private/product/{id}/attributes",
			"PUT /api/v1/private/product/{productId}/inventory/{id}",
			"POST /api/v1/private/product/{productId}/inventory",
			"GET /api/v1/private/tax/rate/{id}",
			"PUT /api/v2/private/product/productVariantGroup/{id}"));

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private EntityManagerFactory entityManagerFactory;

	@Autowired
	private CoreConfiguration configuration;

	@Autowired
	@Qualifier("requestMappingHandlerMapping")
	private RequestMappingHandlerMapping mappings;

	private record Endpoint(HttpMethod method, String pattern) {
	}

	/** The records of one store: ids and codes by kind, and the marker in each of its names. */
	private record Shop(Pharmacy pharmacy, String marker, Map<String, String> records) {
		String get(String kind) {
			String value = records.get(kind);
			assertTrue(value != null && !value.isBlank() && !value.equals("null"), "store " + marker + " has no " + kind);
			return value;
		}
	}

	@BeforeAll
	static void switchFeaturesOn() {
		SWITCHES.forEach(s -> System.setProperty(s, "true"));
	}

	@AfterAll
	static void switchFeaturesOff() {
		SWITCHES.forEach(System::clearProperty);
	}

	@Test
	void everyAdminRouteKeepsStoresApart() {
		configuration.getProperties().setProperty("ORDER_EMAIL_API", "false");
		List<Endpoint> endpoints = endpoints();
		assertTrue(endpoints.size() > 150, "found " + endpoints.size() + " admin routes");

		skipIds();
		Shop b = shop("VB");
		Map<String, Set<String>> before = rows();
		skipIds();
		Shop a = shop("VA");
		Map<String, Set<String>> ofA = rows();
		ofA.forEach((table, rows) -> rows.removeAll(before.getOrDefault(table, Set.of())));
		// a refusal or a success must be about the record meant, not about another one with the same number
		List<String> ids = Stream.of(a, b).flatMap(shop -> shop.records().values().stream()).filter(v -> v.matches("\\d+")).toList();
		assertEquals(ids.size(), new LinkedHashSet<>(ids).size(), "two records share an id: " + ids);

		List<String> problems = new ArrayList<>();
		int calls = 0;

		// 1. A's ids and codes in the path, as B, naming B and then A
		for (Endpoint e : endpoints) {
			Set<String> urls = new LinkedHashSet<>();
			for (Shop named : List.of(b, a)) {
				attackPaths(e.pattern(), a, b).forEach(path -> urls.add(path + query(named, a)));
			}
			for (String url : urls) {
				ResponseEntity<String> r = call(e, url, b);
				calls++;
				if (shows(r, url, a)) {
					problems.add("saw A's data: " + e.method() + " " + url + " -> " + r.getStatusCode().value() + " " + brief(r));
				}
			}
			if (e.method() != HttpMethod.GET) {
				changed(ofA).forEach(row -> problems.add("changed A's row: " + e.method() + " " + e.pattern() + ": " + row));
			}
			signedIn(b, e.method() + " " + e.pattern());
		}

		// 2. A's ids and codes in request bodies
		for (Map.Entry<String, Object> nested : nested(a, b).entrySet()) {
			String[] route = nested.getKey().split(" ");
			ResponseEntity<String> r = send(HttpMethod.valueOf(route[0]), route[1] + "?store=" + b.pharmacy().code(),
					nested.getValue(), b.pharmacy().owner());
			calls++;
			if (withoutEcho(r.getBody(), JSON.writeValueAsString(nested.getValue()), a).contains(a.marker())) {
				problems.add("body: saw A's data: " + nested.getKey() + " -> " + r.getStatusCode().value() + " " + brief(r));
			}
			changed(ofA).forEach(row -> problems.add("body changed A's row: " + nested.getKey() + ": " + row));
			linked(ofA).forEach(row -> problems.add("body linked to A's row: " + nested.getKey() + " -> "
					+ r.getStatusCode().value() + ": " + row));
			signedIn(b, nested.getKey());
		}
		linked(ofA).forEach(row -> problems.add("row of B points to A: " + row));

		// 3. the positive control: B with its own records, deletes last
		Set<String> notProven = new TreeSet<>();
		List<Endpoint> ordered = new ArrayList<>(endpoints.stream().filter(e -> e.method() != HttpMethod.DELETE).toList());
		ordered.addAll(endpoints.stream().filter(e -> e.method() == HttpMethod.DELETE)
				.sorted(Comparator.comparingInt((Endpoint e) -> -e.pattern().length())).toList()); // parts before the whole
		for (Endpoint e : ordered) {
			if (!e.pattern().contains("{")) {
				continue;
			}
			boolean proven = false;
			for (String path : attackPaths(e.pattern(), b, b)) {
				ResponseEntity<String> r = call(e, path + query(b, b), b);
				proven |= r.getStatusCode().is2xxSuccessful() || r.getStatusCode().value() == 409; // 409 names its state
			}
			if (!proven) {
				notProven.add(e.method() + " " + e.pattern());
			}
		}
		System.out.println("STORE ISOLATION " + endpoints.size() + " routes, " + calls + " calls, "
				+ ofA.values().stream().mapToInt(Set::size).sum() + " rows of A in "
				+ ofA.values().stream().filter(s -> !s.isEmpty()).count() + " tables");
		assertEquals("", String.join("\n", problems), calls + " calls across " + endpoints.size() + " routes");
		assertEquals(NOT_PROVEN, notProven, "routes whose refusal proves nothing");
	}

	/** True when the answer holds a name of A that is more than an error repeating the code it was asked for. */
	private static boolean shows(ResponseEntity<String> r, String url, Shop a) {
		String body = r.getBody() == null ? "" : r.getBody();
		if (!r.getStatusCode().is2xxSuccessful()) {
			String path = url.substring(0, url.indexOf('?'));
			body = body.replace(path, "").replace(path.substring(path.lastIndexOf('/') + 1), "");
			for (String part : path.split("/")) {
				body = part.contains(a.marker()) ? body.replace(part, "") : body;
			}
		}
		return body.contains(a.marker());
	}

	/** The answer without one repeat of each of A's codes the request sent; a record of A holds its code more often. */
	private static String withoutEcho(String answer, String sent, Shop a) {
		String body = answer == null ? "" : answer;
		for (String code : new TreeSet<>(a.records().values())) {
			body = code.contains(a.marker()) && sent.contains('"' + code + '"') ? body.replaceFirst('"' + Pattern.quote(code) + '"', "") : body;
		}
		return body;
	}

	/** A refusal proves nothing once B is signed out, so every step ends with B still signed in. */
	private void signedIn(Shop b, String after) {
		assertEquals(200, send(HttpMethod.GET, "/api/v1/private/user/profile", null, b.pharmacy().owner()).getStatusCode().value(),
				"B is signed out after " + after);
	}

	// ---------------------------------------------------------------- requests

	private List<Endpoint> endpoints() {
		Set<Endpoint> out = new LinkedHashSet<>();
		for (RequestMappingInfo info : mappings.getHandlerMethods().keySet()) {
			for (String value : info.getPatternValues()) {
				String pattern = value.startsWith("/") ? value : "/" + value;
				if (!pattern.matches("/api/v\\d/(sec/)?private/.*") || pattern.startsWith("/api/v1/private/erp")
						|| pattern.equals("/api/v1/private/login")) {
					continue;
				}
				Set<RequestMethod> methods = info.getMethodsCondition().getMethods();
				for (RequestMethod m : methods.isEmpty() ? Set.of(RequestMethod.GET) : methods) {
					out.add(new Endpoint(m.asHttpMethod(), pattern));
				}
			}
		}
		return out.stream().sorted((x, y) -> (x.pattern() + x.method()).compareTo(y.pattern() + y.method())).toList();
	}

	/** The route with the target's ids and codes in it; the first of two variables is also tried as the caller's own. */
	private static Set<String> attackPaths(String pattern, Shop target, Shop caller) {
		List<String> names = new ArrayList<>();
		Matcher m = VAR.matcher(pattern);
		while (m.find()) {
			names.add(m.group(1));
		}
		Set<String> paths = new LinkedHashSet<>(Set.of(pattern));
		for (int i = 0; i < names.size(); i++) {
			String name = names.get(i);
			String token = "{" + name + "}";
			String prefix = pattern.substring(0, pattern.indexOf(token));
			Set<String> values = new LinkedHashSet<>();
			if (name.matches("store|storeCode|merchant|storeId") || prefix.endsWith("/store/") || prefix.endsWith("/merchant/")) {
				values.add(name.equals("storeId") ? String.valueOf(target.pharmacy().businessId()) : target.pharmacy().code());
			} else if (name.equals("kind")) {
				values.addAll(List.of("store", "product"));
			} else if (name.equals("group")) {
				values.add("ADMIN");
			} else if (i < names.size() - 1) {
				String owner = prefix.contains("/catalog/") ? "catalog" : prefix.contains("/customers/") ? "customer"
						: prefix.contains("/category/") ? "category" : name.equals("sku") ? "sku" : "product";
				values.add(target.get(owner));
				values.add(caller.get(owner));
				if (name.equals("inventoryId")) {
					values.clear();
					values.add(target.get("inventory"));
				}
			} else {
				boolean number = name.matches("(?i).*id|parent");
				target.records().values().stream().filter(v -> number == v.matches("\\d+")).forEach(values::add);
			}
			Set<String> next = new LinkedHashSet<>();
			paths.forEach(path -> values.forEach(value -> next.add(path.replace(token, value))));
			paths = next;
		}
		return paths;
	}

	/** The store asked for, and the query parameters any route may need, naming the target's records. */
	private static String query(Shop named, Shop target) {
		return "?store=" + named.pharmacy().code() + "&code=" + target.get("category") + "Code&productId=" + target.get("product")
				+ "&slug=free-slug&name=x&count=100&order=1";
	}

	private ResponseEntity<String> call(Endpoint e, String url, Shop as) {
		if (e.pattern().endsWith("/image") || e.pattern().endsWith("/marketing/logo") || e.pattern().endsWith("/images/add")
				|| e.pattern().endsWith("/private/file") || e.pattern().endsWith("/private/files")) {
			if (e.method() == HttpMethod.POST) {
				return upload(url, as.pharmacy().owner());
			}
		}
		if (e.pattern().endsWith("/stock/csv")) {
			HttpHeaders csv = new HttpHeaders();
			csv.putAll(as.pharmacy().owner());
			csv.setContentType(MediaType.TEXT_PLAIN);
			return rest.exchange(url, e.method(), new HttpEntity<>("sku,quantity\n" + as.get("sku") + ",6\n", csv), String.class);
		}
		Object body = e.method() == HttpMethod.GET || e.method() == HttpMethod.DELETE ? null : body(e, as);
		String record = url.substring(0, url.indexOf('?')).replaceFirst("^.*/(\\d+)(/\\D[^/]*)?$", "$1");
		if (e.method() == HttpMethod.PUT && body instanceof Map<?, ?> fields && record.matches("\\d+")) {
			Map<String, Object> named = new LinkedHashMap<>();
			fields.forEach((k, v) -> named.put((String) k, v));
			named.put("id", Long.valueOf(record)); // the body names the same record as the path, as a client would
			body = named;
		}
		return send(e.method(), url, body, as.pharmacy().owner());
	}

	/** A body the route accepts for the caller's own record. */
	private Object body(Endpoint e, Shop as) {
		String p = e.pattern().replaceFirst("/api/v\\d/private", "");
		String code = "W" + unique("X").replaceAll("[^A-Za-z0-9]", "").toUpperCase();
		if (e.method() == HttpMethod.PUT) { // an update keeps the record's own code, which later calls use
			code = p.startsWith("/category") ? as.get("categoryCode") : p.startsWith("/tax/class") ? as.get("taxClassCode")
					: p.startsWith("/product/{id}") && !p.contains("variant") ? as.get("sku") : code;
		}
		if (p.matches("/(category|manufacturer)(/\\{id})?")) {
			return coded(code);
		}
		if (p.endsWith("/visible")) {
			return Map.of("visible", true);
		}
		if (p.startsWith("/content/page") || p.startsWith("/content/box") || p.equals("/content/{id}")) {
			return coded(code);
		}
		if (p.matches("/product/type(/\\{id})?") || p.matches("/product/option(/\\{optionId})?")
				|| p.matches("/product/option/value(/\\{id})?")) {
			Map<String, Object> body = coded(code);
			body.put("type", "select");
			return body;
		}
		if (p.startsWith("/product/property/set")) {
			return Map.of("code", code, "option", num(as, "option"), "optionValues", List.of(num(as, "optionValue")));
		}
		if (p.matches("/product(/\\{id})?") && e.method() != HttpMethod.PATCH) {
			return product(code, as.get("categoryCode"));
		}
		if (p.matches("/product/\\{(id|sku)}")) {
			return Map.of("available", true, "price", 30, "quantity", 9, "productShipeable", true);
		}
		if (p.contains("/attribute")) {
			return p.endsWith("/attributes") ? List.of(attribute(as)) : attribute(as);
		}
		if (p.contains("/pharmacy")) {
			return Map.of("prescriptionRequired", false, "hsnCode", "30049099", "gstRate", 12);
		}
		if (p.contains("/price")) {
			return Map.of("price", 31, "defaultPrice", true, "code", "base", "sku", as.get("sku"));
		}
		if (p.contains("/inventory")) {
			return Map.of("sku", as.get("sku"), "productId", num(as, "product"), "quantity", 8, "store", as.pharmacy().code(),
					"region", "*", "prices", List.of(Map.of("price", 31, "defaultPrice", true)));
		}
		if (p.contains("productVariantGroup")) {
			return Map.of("productVariants", List.of(num(as, "variant")));
		}
		if (p.contains("/variation")) {
			return Map.of("code", code, "option", num(as, "option"), "optionValue", num(as, "optionValue"));
		}
		if (p.contains("/variant")) {
			return variant(as, code);
		}
		if (p.startsWith("/products/group")) {
			return Map.of("code", code, "active", true);
		}
		if (p.equals("/catalog/{id}") && e.method() == HttpMethod.POST) {
			return Map.of("catalog", as.get("catalogCode"), "productCode", as.get("sku"), "categoryCode", as.get("categoryCode"), "visible", true);
		}
		if (p.startsWith("/catalog")) {
			return Map.of("code", code, "visible", true);
		}
		if (p.startsWith("/tax/class")) {
			return Map.of("code", code.substring(0, Math.min(10, code.length())), "name", code);
		}
		if (p.startsWith("/tax/rate")) {
			return taxRate(as, code);
		}
		if (p.contains("/shipping/package")) {
			return pack(as.get("package"));
		}
		if (p.startsWith("/offers")) {
			return offer(code);
		}
		if (p.endsWith("/history")) {
			return Map.of("status", "PROCESSED", "comments", "sweep", "date", "2026-12-26");
		}
		if (p.endsWith("/status")) {
			return "\"PROCESSED\"";
		}
		if (p.matches("/orders/\\{id}/customer")) {
			return Map.of("emailAddress", code.toLowerCase() + "@sweep.test", "billing", ADDRESS, "delivery", ADDRESS);
		}
		if (p.matches("/user/\\{id}")) {
			String email = code.toLowerCase() + "@sweep.test";
			return Map.of("userName", email, "emailAddress", email, "firstName", "Sweep", "lastName", "User", "defaultLanguage", "en",
					"active", true, "store", as.pharmacy().code(), "groups", List.of(Map.of("name", "ADMIN_ORDER")));
		}
		if (p.endsWith("/password")) {
			return Map.of("password", PASSWORD, "changePassword", PASSWORD + "x");
		}
		if (p.equals("/store/{code}")) {
			return Map.of("code", as.pharmacy().code(), "name", "Pharmacy " + as.pharmacy().code(), "email", as.pharmacy().ownerEmail(),
					"phone", "9876543210", "currency", "INR", "defaultLanguage", "en", "supportedLanguages", List.of("en"), "weight", "KG",
					"dimension", "CM", "address", Map.of("address", "1 MG Road", "city", "Jodhpur", "postalCode", "342001", "stateProvince",
							"Rajasthan", "country", "IN"));
		}
		if (p.endsWith("/enabled")) {
			return Map.of("active", true);
		}
		if (p.equals("/store/{code}/directory")) {
			return Map.of("listed", true);
		}
		if (p.startsWith("/store/{code}/stock/settings")) {
			return Map.of("bufferQuantity", 0);
		}
		if (p.equals("/store/{code}/stock")) {
			return Map.of("items", List.of(Map.of("sku", as.get("sku"), "quantity", 7)));
		}
		if (p.equals("/store/{code}/delivery")) {
			return Map.of("deliveryConfig", Map.of("deliveryEnabled", true, "pickupEnabled", true), "deliveryZones", List.of());
		}
		if (p.equals("/store/{code}/storefront")) {
			return Map.of("themeConfig", Map.of("primaryColor", "#112233", "secondaryColor", "#445566"), "businessHours", List.of(),
					"homepageSections", List.of());
		}
		if (p.startsWith("/reviews") && p.endsWith("/report")) {
			return Map.of("reason", "Not about our pharmacy");
		}
		if (p.endsWith("/reply")) {
			return Map.of("reply", "Thank you");
		}
		if (p.contains("/reviews")) {
			return Map.of("description", "good", "rating", 5, "language", "en", "date", "2026-12-26",
					"customerId", num(as, "customer"), "reviewedCustomer", num(as, "customer"));
		}
		return Map.of();
	}

	/** Creates and updates by B on B's own records whose body names a record of A. */
	private Map<String, Object> nested(Shop a, Shop b) {
		Map<String, Object> out = new LinkedHashMap<>();
		String v1 = "/api/v1/private/";
		String v2 = "/api/v2/private/";
		out.put("POST " + v1 + "category", with(coded("NC1" + b.marker()), "parent", Map.of("id", num(a, "category"))));
		out.put("PUT " + v1 + "category/" + b.get("category"),
				with(coded(b.get("categoryCode")), "parent", Map.of("id", num(a, "category"), "code", a.get("categoryCode"))));
		out.put("PUT " + v1 + "category/" + b.get("category") + "/move/" + a.get("category"), Map.of());
		out.put("POST " + v1 + "product", with(product("NP1" + b.marker(), b.get("categoryCode")), "categories",
				List.of(Map.of("id", num(a, "category"), "code", a.get("categoryCode")))));
		out.put("POST " + v2 + "product", with(product("NP2" + b.marker(), b.get("categoryCode")), "categories",
				List.of(Map.of("id", num(a, "category"), "code", a.get("categoryCode")))));
		out.put("PUT " + v1 + "product/" + b.get("product"), with(product(b.get("sku"), b.get("categoryCode")),
				"productSpecifications", Map.of("manufacturer", a.get("manufacturerCode")), "id", num(b, "product")));
		out.put("PUT " + v2 + "product/" + b.get("product"), with(product(b.get("sku"), b.get("categoryCode")), "type",
				a.get("typeCode"), "manufacturer", a.get("manufacturerCode"), "id", num(a, "product")));
		out.put("POST " + v1 + "product/" + b.get("product") + "/category/" + a.get("category"), Map.of());
		out.put("POST " + v1 + "product/" + b.get("product") + "/related/" + a.get("product"), Map.of());
		out.put("POST " + v1 + "products/" + a.get("product") + "/group/" + b.get("groupCode"), Map.of());
		out.put("POST " + v1 + "product/" + b.get("product") + "/attribute", attribute(a));
		out.put("PUT " + v1 + "product/" + b.get("product") + "/attribute/" + b.get("attribute"), attribute(a));
		out.put("POST " + v1 + "product/property/set", Map.of("code", "NS" + b.marker(), "option", num(a, "option"),
				"optionValues", List.of(num(a, "optionValue")), "productTypes", List.of(num(a, "type"))));
		out.put("PUT " + v1 + "product/property/set/" + b.get("optionSet"), Map.of("code", b.get("optionSetCode"), "option",
				num(b, "option"), "optionValues", List.of(num(a, "optionValue")), "productTypes", List.of(num(a, "type"))));
		out.put("POST " + v2 + "product/variation", Map.of("code", "NV" + b.marker(), "option", num(a, "option"), "optionValue",
				num(a, "optionValue")));
		out.put("PUT " + v2 + "product/variation/" + b.get("variation"), Map.of("code", b.get("variationCode"), "option",
				num(b, "option"), "optionValue", num(a, "optionValue")));
		out.put("POST " + v2 + "product/" + b.get("product") + "/variant", with(variant(a, "NVA" + b.marker()), "productId", num(a, "product")));
		out.put("PUT " + v2 + "product/" + b.get("product") + "/variant/" + b.get("variant"), variant(a, b.get("variantSku")));
		out.put("POST " + v2 + "product/productVariantGroup", Map.of("productVariants", List.of(num(a, "variant"))));
		out.put("PUT " + v2 + "product/productVariantGroup/" + b.get("variantGroup"), Map.of("productVariants", List.of(num(a, "variant"))));
		out.put("POST " + v1 + "product/" + b.get("product") + "/inventory", Map.of("sku", a.get("sku"), "productId", num(a, "product"),
				"variant", num(a, "variant"), "store", a.pharmacy().code(), "quantity", 1, "prices", List.of(Map.of("price", 1, "defaultPrice", true))));
		out.put("PUT " + v1 + "product/" + b.get("product") + "/inventory/" + b.get("inventory"), Map.of("id", num(a, "inventory"), "sku",
				a.get("sku"), "productId", num(a, "product"), "store", a.pharmacy().code(), "quantity", 1));
		out.put("POST " + v1 + "product/" + b.get("sku") + "/inventory/" + a.get("inventory") + "/price",
				Map.of("price", 1, "defaultPrice", true, "productAvailabilityId", num(a, "inventory")));
		out.put("POST " + v1 + "product/" + b.get("sku") + "/price", Map.of("price", 2, "defaultPrice", false, "code", "nst", "sku",
				a.get("sku"), "productAvailabilityId", num(a, "inventory"), "id", num(a, "price")));
		out.put("POST " + v1 + "catalog/" + b.get("catalog"), Map.of("catalog", a.get("catalogCode"), "productCode", a.get("sku"),
				"categoryCode", a.get("categoryCode"), "visible", true));
		out.put("POST " + v1 + "tax/rate", with(taxRate(a, "NT" + b.marker()), "store", a.pharmacy().code()));
		out.put("PUT " + v1 + "tax/rate/" + b.get("taxRate"), with(taxRate(a, b.get("taxRateCode")), "id", num(a, "taxRate"), "store",
				a.pharmacy().code()));
		out.put("PUT " + v1 + "content/page/" + b.get("page"), with(coded(b.get("pageCode")), "id", num(a, "page")));
		out.put("PUT " + v1 + "content/box/" + b.get("box"), with(coded(b.get("boxCode")), "id", num(a, "box")));
		out.put("POST " + v1 + "offers", with(offer("NO" + b.marker()), "categoryIds", List.of(num(a, "category"))));
		out.put("PUT " + v1 + "store/" + b.pharmacy().code() + "/stock", Map.of("items",
				List.of(Map.of("sku", a.get("sku"), "quantity", 1))));
		out.put("PATCH " + v1 + "user/" + a.get("user") + "/password", Map.of("password", PASSWORD, "changePassword", "Changed12pass"));
		out.put("PUT " + v1 + "user/" + b.get("user"), Map.of("id", num(a, "user"), "userName", b.get("userName"), "emailAddress",
				b.get("userName"), "firstName", "X", "lastName", "Y", "defaultLanguage", "en", "active", true, "store", a.pharmacy().code(),
				"groups", List.of(Map.of("name", "ADMIN_ORDER"))));
		out.put("PUT " + v1 + "store/" + b.pharmacy().code() + "/storefront", Map.of("themeConfig", Map.of(), "businessHours", List.of(),
				"homepageSections", List.of(Map.of("type", "CATEGORY_PRODUCTS", "enabled", true, "sortOrder", 1, "categoryId",
						num(a, "category"), "settings", Map.of("categoryId", num(a, "category"), "productIds", List.of(num(a, "product")))))));
		return out;
	}

	// ---------------------------------------------------------------- the database

	/** Every row of the v1 tables as JSON, by table. */
	private Map<String, Set<String>> rows() {
		Map<String, Set<String>> out = new TreeMap<>();
		for (String table : tables()) {
			out.put(table, new LinkedHashSet<>(jdbc.queryForList("select row_to_json(t)::text from " + table + " t", String.class)));
		}
		return out;
	}

	private List<String> tables() {
		return jdbc.queryForList("select table_schema || '.' || table_name from information_schema.tables where table_type = 'BASE TABLE' "
				+ "and table_schema in ('" + String.join("','", SCHEMAS) + "') and table_name not in ('flyway_schema_history', "
				+ "'sm_sequencer') order by 1", String.class);
	}

	/** Rows of A that are gone or different now. They are dropped from {@code ofA}, so each is reported once. */
	private List<String> changed(Map<String, Set<String>> ofA) {
		List<String> out = new ArrayList<>();
		for (Map.Entry<String, Set<String>> e : ofA.entrySet()) {
			if (e.getValue().isEmpty()) {
				continue;
			}
			Set<String> now = new LinkedHashSet<>(jdbc.queryForList("select row_to_json(t)::text from " + e.getKey() + " t", String.class));
			for (String row : List.copyOf(e.getValue())) {
				if (!now.contains(row)) {
					e.getValue().remove(row);
					out.add(e.getKey() + " " + (row.length() > 200 ? row.substring(0, 200) : row));
				}
			}
		}
		return out;
	}

	/** Rows that are not A's but point to one of A's rows through a foreign key. */
	private List<String> linked(Map<String, Set<String>> ofA) {
		List<String> out = new ArrayList<>();
		List<Map<String, Object>> keys = jdbc.queryForList("select cn.nspname || '.' || c.relname as child, ca.attname as child_column, "
				+ "pn.nspname || '.' || p.relname as parent, pa.attname as parent_column from pg_constraint k "
				+ "join pg_class c on c.oid = k.conrelid join pg_namespace cn on cn.oid = c.relnamespace "
				+ "join pg_class p on p.oid = k.confrelid join pg_namespace pn on pn.oid = p.relnamespace "
				+ "join pg_attribute ca on ca.attrelid = c.oid and ca.attnum = k.conkey[1] "
				+ "join pg_attribute pa on pa.attrelid = p.oid and pa.attnum = k.confkey[1] "
				+ "where k.contype = 'f' and array_length(k.conkey, 1) = 1 and cn.nspname in ('" + String.join("','", SCHEMAS) + "')");
		assertTrue(keys.size() > 50, "found " + keys.size() + " foreign keys");
		for (Map<String, Object> k : keys) {
			Set<String> parents = new TreeSet<>();
			for (String row : ofA.getOrDefault((String) k.get("parent"), Set.of())) {
				parents.add(JSON.readTree(row).path((String) k.get("parent_column")).asText());
			}
			if (parents.isEmpty()) {
				continue;
			}
			Set<String> own = ofA.getOrDefault((String) k.get("child"), Set.of());
			for (String row : jdbc.queryForList("select row_to_json(t)::text from " + k.get("child") + " t where t." + k.get("child_column")
					+ "::text in ('" + String.join("','", parents) + "')", String.class)) {
				if (!own.contains(row)) {
					out.add(k.get("child") + "." + k.get("child_column") + " " + (row.length() > 200 ? row.substring(0, 200) : row));
				}
			}
		}
		return out;
	}

	/**
	 * Moves every id far on, by a different step for each table, so no two records of the test share a number.
	 * Hibernate hands out ids in blocks, so the block it already holds is used up too.
	 */
	private void skipIds() {
		int step = 1_000_000;
		for (String seq : jdbc.queryForList("select schemaname || '.\"' || sequencename || '\"' from pg_sequences where schemaname in ('"
				+ String.join("','", SCHEMAS) + "')", String.class)) {
			step += 1000;
			jdbc.queryForObject("select setval('" + seq + "', nextval('" + seq + "') + " + step + ")", Long.class);
		}
		SessionFactoryImplementor factory = entityManagerFactory.unwrap(SessionFactoryImplementor.class);
		factory.inStatelessSession(session -> factory.getMappingMetamodel().forEachEntityDescriptor(entity -> {
			if (entity.getGenerator() instanceof BeforeExecutionGenerator generator && !entity.isInherited()
					&& Number.class.isAssignableFrom(entity.getIdentifierType().getReturnedClass())) {
				long first = -1;
				for (int i = 0; i < 1000; i++) {
					Object id = generator.generate((SharedSessionContractImplementor) session, null, null, EventType.INSERT);
					if (!(id instanceof Number n) || first >= 0 && n.longValue() > first + 500_000) {
						return;
					}
					first = first < 0 ? n.longValue() : first;
				}
			}
		}));
	}


	// ---------------------------------------------------------------- one store with a record of every kind

	private static final Map<String, Object> ADDRESS = Map.of("firstName", "Iso", "lastName", "Test", "address", "2 Lake Road", "city",
			"Jodhpur", "postalCode", "342001", "country", "IN", "phone", "9812345678");

	private Shop shop(String prefix) {
		Pharmacy p = signupPharmacy(prefix);
		// letters only: a review refuses a digit run as a phone number, and an error may name the store code asked for
		String marker = p.code().replaceAll("[^A-Za-z0-9]", "").chars()
				.mapToObj(c -> String.valueOf((char) (Character.isDigit(c) ? 'A' + c - '0' : c))).collect(Collectors.joining());
		Map<String, String> r = new LinkedHashMap<>();
		Shop s = new Shop(p, marker, r);
		HttpHeaders owner = p.owner();
		String store = "?store=" + p.code();
		String v1 = "/api/v1/private/";
		String v2 = "/api/v2/private/";

		r.put("manufacturerCode", "M" + marker);
		ok("manufacturer", HttpMethod.POST, v1 + "manufacturer" + store, coded("M" + marker), owner);
		r.put("manufacturer", db("select manufacturer_id from salesmanager.manufacturer where code = ?", "M" + marker));
		r.put("categoryCode", "C" + marker);
		r.put("category", id(ok("category", HttpMethod.POST, v1 + "category" + store, coded("C" + marker), owner)));
		r.put("secondCategory", id(ok("second category", HttpMethod.POST, v1 + "category" + store, coded("C2" + marker), owner)));
		r.put("typeCode", "T" + marker);
		r.put("type", id(ok("type", HttpMethod.POST, v1 + "product/type" + store, coded("T" + marker), owner)));
		r.put("option", id(ok("option", HttpMethod.POST, v1 + "product/option" + store, with(coded("O" + marker), "type", "select"), owner)));
		r.put("optionValue", id(ok("option value", HttpMethod.POST, v1 + "product/option/value" + store, coded("OV" + marker), owner)));
		r.put("optionSetCode", "OS" + marker);
		ok("option set", HttpMethod.POST, v1 + "product/property/set" + store, Map.of("code", "OS" + marker, "option", num(s, "option"),
				"optionValues", List.of(num(s, "optionValue"))), owner);
		r.put("optionSet", db("select product_option_set_id from salesmanager.product_option_set where product_option_set_code = ?", "OS" + marker));
		r.put("sku", "P" + marker);
		r.put("product", id(ok("product", HttpMethod.POST, v1 + "product" + store, product("P" + marker, r.get("categoryCode")), owner)));
		r.put("related", id(ok("related product", HttpMethod.POST, v1 + "product" + store, product("R" + marker, r.get("categoryCode")), owner)));
		ok("relation", HttpMethod.POST, v1 + "product/" + r.get("product") + "/related/" + r.get("related") + store, Map.of(), owner);
		ok("attribute", HttpMethod.POST, v1 + "product/" + r.get("product") + "/attribute" + store, attribute(s), owner);
		r.put("attribute", db("select product_attribute_id from salesmanager.product_attribute where product_id = ?::bigint", r.get("product")));
		r.put("variationCode", "V" + marker);
		r.put("variation", id(ok("variation", HttpMethod.POST, v2 + "product/variation" + store, Map.of("code", "V" + marker, "option",
				num(s, "option"), "optionValue", num(s, "optionValue")), owner)));
		r.put("variantSku", "VS" + marker);
		r.put("variant", id(ok("variant", HttpMethod.POST, v2 + "product/" + r.get("product") + "/variant" + store, variant(s, "VS" + marker), owner)));
		// written directly: the group's API body never binds its productVariants (its accessor is getproductVariants)
		r.put("variantGroup", db("insert into salesmanager.product_variant_group (product_variant_group_id, merchant_id) "
				+ "values (nextval('salesmanager.product_variant_group_seq'), ?) returning product_variant_group_id", p.businessId()));
		jdbc.update("update salesmanager.product_variant set product_variant_group_id = ?::bigint where product_variant_id = ?::bigint",
				r.get("variantGroup"), r.get("variant"));
		ok("image", upload(v1 + "product/" + r.get("product") + "/image" + store, owner));
		r.put("image", db("select max(product_image_id) from salesmanager.product_image where product_id = ?::bigint", r.get("product")));
		r.put("inventory", db("select min(product_avail_id) from salesmanager.product_availability where product_id = ?::bigint", r.get("product")));
		r.put("price", db("select min(product_price_id) from salesmanager.product_price where product_avail_id = ?::bigint", r.get("inventory")));
		r.put("groupCode", "G" + marker);
		ok("product group", HttpMethod.POST, v1 + "products/group" + store, Map.of("code", "G" + marker, "active", true), owner);
		ok("product in group", HttpMethod.POST, v1 + "products/" + r.get("product") + "/group/G" + marker + store, Map.of(), owner);
		r.put("catalogCode", "CT" + marker);
		r.put("catalog", id(ok("catalog", HttpMethod.POST, v1 + "catalog" + store, Map.of("code", "CT" + marker, "visible", true), owner)));
		ok("catalog entry", HttpMethod.POST, v1 + "catalog/" + r.get("catalog") + store, Map.of("catalog", "CT" + marker, "productCode",
				r.get("sku"), "categoryCode", r.get("categoryCode"), "visible", true), owner);
		r.put("catalogEntry", db("select id from salesmanager.catalog_entry where catalog_id = ?::bigint", r.get("catalog")));
		r.put("taxClassCode", ("X" + marker).substring(0, Math.min(10, marker.length() + 1)));
		ok("tax class", HttpMethod.POST, v1 + "tax/class" + store, Map.of("code", r.get("taxClassCode"), "name", "X" + marker), owner);
		r.put("taxClass", db("select tax_class_id from salesmanager.tax_class where tax_class_title = ?", "X" + marker));
		r.put("taxRateCode", "XR" + marker);
		ok("tax rate", HttpMethod.POST, v1 + "tax/rate" + store, taxRate(s, "XR" + marker), owner);
		r.put("taxRate", db("select tax_rate_id from salesmanager.tax_rate where tax_code = ?", "XR" + marker));
		r.put("boxCode", "B" + marker);
		r.put("box", id(ok("box", HttpMethod.POST, v1 + "content/box" + store, coded("B" + marker), owner)));
		r.put("pageCode", "PG" + marker);
		r.put("page", id(ok("page", HttpMethod.POST, v1 + "content/page" + store, coded("PG" + marker), owner)));
		r.put("package", "PK" + marker);
		ok("package", HttpMethod.POST, v1 + "shipping/package" + store, pack("PK" + marker), owner);
		Employee staff = addEmployee(p.businessId(), p.code());
		r.put("user", String.valueOf(staff.userId()));
		r.put("userName", staff.userName());
		r.put("offer", id(ok("offer", HttpMethod.POST, v1 + "offers" + store, offer("F" + marker), owner)));

		// a customer with a delivered order and both reviews
		ok("payment", HttpMethod.POST, v1 + "modules/payment" + store,
				Map.of("code", "cod", "active", true, "defaultSelected", true, "integrationKeys", Map.of()), owner);
		String email = marker.toLowerCase() + "@buyer.test";
		JsonNode registered = json(ok("customer", HttpMethod.POST, "/api/v1/customer/register" + store,
				Map.of("emailAddress", email, "password", "Storefront1pass", "gender", "F", "language", "en", "storeCode", p.code(),
						"billing", with(new LinkedHashMap<>(ADDRESS), "lastName", "L" + marker)), json()));
		HttpHeaders buyer = json();
		buyer.setBearerAuth(registered.path("token").asText());
		r.put("customer", id(ok("profile", HttpMethod.GET, "/api/v1/auth/customer/profile" + store, null, buyer)));
		String cart = json(ok("cart", HttpMethod.POST, "/api/v1/auth/cart" + store, Map.of("product", "R" + marker, "quantity", 1), buyer))
				.path("code").asText();
		String total = json(ok("cart total", HttpMethod.GET, "/api/v1/auth/cart/" + cart + store, null, buyer)).path("total").asText();
		r.put("order", id(ok("order", HttpMethod.POST, "/api/v1/auth/cart/" + cart + "/checkout" + store, Map.of("currency", "INR", "payment",
				Map.of("paymentModule", "cod", "paymentType", "COD", "transactionType", "AUTHORIZECAPTURE", "amount", total)), buyer)));
		for (String status : List.of("PROCESSED", "READY_FOR_PICKUP", "DELIVERED")) {
			ok("order " + status, HttpMethod.PUT, v1 + "orders/" + r.get("order") + "/status" + store, "\"" + status + "\"", owner);
		}
		ok("store review", HttpMethod.POST, "/api/v1/auth/orders/" + r.get("order") + "/review" + store,
				Map.of("rating", 4, "body", "Store review " + marker), buyer);
		r.put("storeReview", db("select max(id) from lylac_storefront.store_review where order_id = ?::bigint", r.get("order")));
		return s;
	}

	private static Map<String, Object> coded(String code) {
		return new LinkedHashMap<>(Map.of("code", code, "visible", true, "sortOrder", 1, "order", 1, "descriptions",
				List.of(Map.of("language", "en", "name", code, "title", code, "friendlyUrl", code.toLowerCase(), "description", code))));
	}

	private static Map<String, Object> product(String sku, String categoryCode) {
		Map<String, Object> body = coded(sku);
		body.putAll(Map.of("sku", sku, "available", true, "price", 25, "quantity", 50, "manufacturer", "DEFAULT",
				"productSpecifications", Map.of("manufacturer", "DEFAULT"), "categories", List.of(Map.of("code", categoryCode)),
				"inventory", Map.of("sku", sku, "quantity", 50, "price", Map.of("defaultPrice", true, "price", 25))));
		return body;
	}

	private static Map<String, Object> attribute(Shop s) {
		return new LinkedHashMap<>(Map.of("option", Map.of("id", num(s, "option")), "optionValue", Map.of("id", num(s, "optionValue")),
				"productAttributePrice", 0, "productAttributeWeight", 0, "sortOrder", 1));
	}

	private static Map<String, Object> variant(Shop s, String sku) {
		return new LinkedHashMap<>(Map.of("sku", sku, "productId", num(s, "product"), "variation", num(s, "variation"), "available", true,
				"dateAvailable", "2026-01-01", "store", s.pharmacy().code()));
	}

	private static Map<String, Object> taxRate(Shop s, String code) {
		return new LinkedHashMap<>(Map.of("code", code, "rate", 5, "country", "IN", "zone", "RJ", "taxClass", s.get("taxClassCode"),
				"store", s.pharmacy().code(), "priority", 1, "descriptions", List.of(Map.of("language", "en", "name", code))));
	}

	private static Map<String, Object> pack(String code) {
		return Map.of("code", code, "type", "BOX", "shippingWeight", 1, "shippingMaxWeight", 5, "shippingLength", 10, "shippingHeight", 10,
				"shippingWidth", 10, "shippingQuantity", 1, "treshold", 1);
	}

	private static Map<String, Object> offer(String code) {
		DateTimeFormatter minute = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
		LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Kolkata"));
		String shortCode = code.length() > 20 ? code.substring(0, 20) : code;
		return new LinkedHashMap<>(Map.of("code", shortCode, "title", "Offer " + code, "kind", "PERCENT", "value", 10, "startsAt",
				now.minusDays(1).format(minute), "endsAt", now.plusDays(5).format(minute)));
	}

	private static Map<String, Object> with(Map<String, Object> body, Object... changes) {
		for (int i = 0; i < changes.length; i += 2) {
			body.put((String) changes[i], changes[i + 1]);
		}
		return body;
	}

	private static Long num(Shop s, String kind) {
		return Long.valueOf(s.get(kind));
	}

	// ---------------------------------------------------------------- http

	private String ok(String what, HttpMethod method, String url, Object body, HttpHeaders headers) {
		return ok(what, send(method, url, body, headers));
	}

	private static String ok(String what, ResponseEntity<String> r) {
		assertTrue(r.getStatusCode().is2xxSuccessful(), "seeding " + what + " -> " + r.getStatusCode().value() + " " + r.getBody());
		return r.getBody();
	}

	private ResponseEntity<String> send(HttpMethod method, String url, Object body, HttpHeaders headers) {
		HttpHeaders h = new HttpHeaders();
		h.putAll(headers);
		h.setContentType(MediaType.APPLICATION_JSON);
		h.setAccept(List.of(MediaType.APPLICATION_JSON));
		return rest.exchange(url, method, new HttpEntity<>(body, h), String.class);
	}

	private ResponseEntity<String> upload(String url, HttpHeaders headers) {
		MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
		for (String field : List.of("file", "file[]")) {
			form.add(field, new ByteArrayResource(Base64.getDecoder().decode(PNG)) {
				@Override
				public String getFilename() {
					return "sweep.png";
				}
			});
		}
		HttpHeaders h = new HttpHeaders();
		h.putAll(headers);
		h.setContentType(MediaType.MULTIPART_FORM_DATA);
		return rest.exchange(url, HttpMethod.POST, new HttpEntity<>(form, h), String.class);
	}

	private static HttpHeaders json() {
		HttpHeaders h = new HttpHeaders();
		h.setContentType(MediaType.APPLICATION_JSON);
		return h;
	}

	private String db(String sql, Object value) {
		return String.valueOf(jdbc.queryForObject(sql, Object.class, value));
	}

	private static JsonNode json(String body) {
		return JSON.readTree(body);
	}

	private static String id(String body) {
		return json(body).path("id").asText();
	}

	private static String brief(ResponseEntity<String> r) {
		String s = String.valueOf(r.getBody()).replaceAll("\\s+", " ");
		return s.length() > 220 ? s.substring(0, 220) : s;
	}
}
