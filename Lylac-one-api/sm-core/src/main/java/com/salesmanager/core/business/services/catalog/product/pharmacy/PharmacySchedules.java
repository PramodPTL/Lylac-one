package com.salesmanager.core.business.services.catalog.product.pharmacy;

import java.util.List;

/**
 * Drug schedule codes a product may carry (ADR 0021).
 *
 * <p><b>Provisional.</b> ADR 0021 says the list comes from the owner's legal advice on selling
 * medicines online in India. Until then it holds the common schedules of the Drugs and Cosmetics
 * Rules: over the counter, G, H, H1 and X. Change it here once the advice is in.
 */
public final class PharmacySchedules {

	public static final List<String> CODES = List.of("OTC", "G", "H", "H1", "X");

	private PharmacySchedules() {
	}

	/** The code in its stored form, or null when blank. Throws when it is not on the list. */
	public static String normalize(String code) {
		if (code == null || code.isBlank()) {
			return null;
		}
		String value = code.trim().toUpperCase();
		if (!CODES.contains(value)) {
			throw new IllegalArgumentException("Unknown drug schedule " + code + "; use one of " + CODES);
		}
		return value;
	}
}
