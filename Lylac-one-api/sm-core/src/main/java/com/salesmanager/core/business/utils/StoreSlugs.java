package com.salesmanager.core.business.utils;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Rules for a store's web address name, the slug in {@code /<store-slug>} (ADR 0006, ADR 0009).
 *
 * <p>A slug is lower case, 2 to 60 characters of letters, digits and single hyphens, and is
 * not one of the words the storefront keeps for its own pages.
 */
public final class StoreSlugs {

	public static final int MIN_LENGTH = 2;
	public static final int MAX_LENGTH = 60;

	/**
	 * Words the storefront uses for its own top-level pages (ADR 0009, ADR 0053). The storefront's
	 * RESERVED_STORE_SLUGS and docs/operations/reserved-store-slugs.sql hold the same words.
	 */
	public static final Set<String> RESERVED = Set.of("account", "api", "auth", "cart", "checkout", "health", "help",
			"login", "logout", "orders", "register", "search", "store", "stores", "_next", "static", "admin",
			// the storefront's password reset page is /customer/...
			"customer",
			// Lylac-One's own pages (brand site plan)
			"about", "categories", "contact", "for-pharmacies", "how-it-works", "legal", "medicines",
			"pharmacies", "stories", "trust", "updates",
			// kept free for later pages
			"app", "blog", "careers", "demo", "faq", "features", "health-concerns", "offers", "partners",
			"pharmacy", "press", "pricing", "privacy", "security", "status", "support", "terms");

	private static final Pattern FORMAT = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

	private StoreSlugs() {
	}

	/** Trims and lower-cases a slug as typed. Returns null for null or blank. */
	public static String normalize(String slug) {
		if (slug == null || slug.isBlank()) {
			return null;
		}
		return slug.trim().toLowerCase(Locale.ROOT);
	}

	/**
	 * Says what is wrong with a normalized slug, or returns null when it can be used.
	 */
	public static String problem(String slug) {
		if (slug == null) {
			return "The store web address name is empty";
		}
		if (slug.length() < MIN_LENGTH || slug.length() > MAX_LENGTH) {
			return "The store web address name must be " + MIN_LENGTH + " to " + MAX_LENGTH + " characters";
		}
		if (!FORMAT.matcher(slug).matches()) {
			return "The store web address name may use only lower-case letters, digits and single hyphens between them";
		}
		if (RESERVED.contains(slug)) {
			return "The store web address name '" + slug + "' is kept for the storefront's own pages";
		}
		return null;
	}

	public static boolean isValid(String slug) {
		return problem(slug) == null;
	}

	/**
	 * Builds a valid slug from a store code: lower case, every run of other characters
	 * turned into one hyphen. A reserved word gets "-store" added, and a result that is
	 * too short or empty gets "store-" in front.
	 */
	public static String fromCode(String code) {
		String base = code == null ? "" : code.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-")
				.replaceAll("^-+|-+$", "");
		if (base.length() > MAX_LENGTH) {
			base = base.substring(0, MAX_LENGTH).replaceAll("-+$", "");
		}
		if (base.length() < MIN_LENGTH) {
			base = base.isEmpty() ? "store" : "store-" + base;
		}
		if (RESERVED.contains(base)) {
			base = base + "-store";
		}
		return base;
	}
}
