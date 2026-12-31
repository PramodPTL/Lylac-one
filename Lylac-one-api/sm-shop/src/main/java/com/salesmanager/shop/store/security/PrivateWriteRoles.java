package com.salesmanager.shop.store.security;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import com.salesmanager.shop.constants.Constants;

/**
 * Who may write on {@code /api/v*}{@code /private/**}, and who may read the payment and shipping settings
 * (ADR 0040) and the customers' personal data (ADR 0057) there. Platform, store admin and
 * retailer admins may do everything listed, on their own store; the other roles only their own job.
 * A handler may be stricter. A route with no rule is open to the three admin roles only, and
 * {@code PrivateWriteRolesIntegrationTest} fails until it gets one. The ERP routes have
 * their own permissions ({@code @RequiresErpPermission}).
 */
public final class PrivateWriteRoles {

	private static final List<String> ADMINS = List.of(Constants.GROUP_SUPERADMIN, Constants.GROUP_ADMIN,
			Constants.GROUP_ADMIN_RETAILER);
	private static final List<String> PLATFORM = List.of(Constants.GROUP_SUPERADMIN);
	private static final List<String> CATALOGUE = with("ADMIN_CATALOGUE");
	private static final List<String> CONTENT = with("ADMIN_CONTENT");
	private static final List<String> STORE = with("ADMIN_STORE");
	private static final List<String> ORDER = with("ADMIN_ORDER");
	/** Own profile and password; the handlers decide whose account may be changed. */
	private static final List<String> ANY_ADMIN = with("ADMIN_CATALOGUE", "ADMIN_CONTENT", "ADMIN_STORE",
			"ADMIN_ORDER");

	/**
	 * Reads under these paths return module settings and integration keys (ADR 0040), or customers' personal
	 * data (ADR 0057), so the rules cover them too.
	 */
	private static final List<String> GUARDED_READS = List.of("/private/offers", "/private/reviews", "/private/activity", "/private/platform", "/private/modules", "/private/shipping",
			"/private/configurations", "/private/customers", "/private/customer/{id}", "/private/orders/customers",
			"/private/orders/payment/capturable");

	private record Rule(String path, List<String> roles) {
	}

	/** The first match wins, so a longer path comes before the one that contains it. */
	private static final List<Rule> RULES = List.of(
			new Rule("/private/cache", PLATFORM),
			// Lylac-One's review moderation (storefront plan R4)
			new Rule("/private/platform", PLATFORM),
			new Rule("/private/reviews", STORE),
			// a pharmacy's storefront activity (storefront plan R6)
			new Rule("/private/activity", STORE),
			new Rule("/private/store/{code}/stock", CATALOGUE),
			new Rule("/private/offers", STORE),
			new Rule("/private/store", STORE),
			new Rule("/private/tax", STORE),
			new Rule("/private/modules", STORE),
			new Rule("/private/shipping", STORE),
			new Rule("/private/configurations", STORE),
			new Rule("/private/catalog", CATALOGUE),
			new Rule("/private/category", CATALOGUE),
			new Rule("/private/product", CATALOGUE),
			new Rule("/private/products", CATALOGUE),
			new Rule("/private/manufacturer", CATALOGUE),
			// store pictures for the home page editor: content and store roles (storefront plan R1)
			new Rule("/private/content/images", with("ADMIN_CONTENT", "ADMIN_STORE")),
			new Rule("/private/content", CONTENT),
			new Rule("/private/file", CONTENT),
			new Rule("/private/files", CONTENT),
			new Rule("/private/orders", ORDER),
			new Rule("/private/customer", ORDER),
			new Rule("/private/customers", ORDER),
			new Rule("/private/user", ANY_ADMIN),
			new Rule("/private/optin", ADMINS),
			new Rule("/private/system", ADMINS));

	private PrivateWriteRoles() {
	}

	/** The roles of the rule for a mapped route such as {@code /api/v1/private/tax/rate/{id}}. */
	public static Optional<List<String>> ruleFor(String route) {
		String path = privatePath(route);
		return RULES.stream()
				.filter(rule -> covers(rule.path(), path))
				.map(Rule::roles).findFirst();
	}

	/** Whether reading this route needs a role, as writing it does. */
	public static boolean guardsRead(String route) {
		String path = privatePath(route);
		return GUARDED_READS.stream().anyMatch(prefix -> covers(prefix, path));
	}

	private static String privatePath(String route) {
		return route.substring(Math.max(0, route.indexOf("/private/")));
	}

	private static boolean covers(String prefix, String path) {
		return path.equals(prefix) || path.startsWith(prefix + "/");
	}

	public static List<String> rolesFor(String route) {
		return ruleFor(route).orElse(ADMINS);
	}

	private static List<String> with(String... roles) {
		return Stream.concat(Stream.of(Constants.GROUP_SUPERADMIN, Constants.GROUP_ADMIN,
				Constants.GROUP_ADMIN_RETAILER), Stream.of(roles)).toList();
	}
}
