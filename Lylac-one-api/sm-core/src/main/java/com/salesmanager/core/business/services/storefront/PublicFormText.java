package com.salesmanager.core.business.services.storefront;

import java.util.Locale;

import com.salesmanager.core.business.exception.StorefrontRuleException;
import com.salesmanager.core.business.exception.StorefrontRuleException.Reason;

/**
 * Checks what a visitor types into Lylac-One's public forms (demo requests and support tickets).
 * The refusals name the field and never repeat the value: they are written to the log.
 */
public final class PublicFormText {

	private PublicFormText() {
	}

	public static StorefrontRuleException refused(String errorCode, String message) {
		return new StorefrontRuleException(Reason.INVALID, errorCode, message);
	}

	/** The trimmed text; refused when it is empty or longer than {@code max}. */
	public static String required(String value, int max, String errorCode, String field) {
		String clean = optional(value, max, errorCode, field);
		if (clean == null) {
			throw refused(errorCode, "Fill in the " + field + ".");
		}
		return clean;
	}

	/** The trimmed text, or null when there is none; refused when it is longer than {@code max}. */
	public static String optional(String value, int max, String errorCode, String field) {
		// control characters, except new lines and tabs, are typed by no person and PostgreSQL refuses some
		String clean = value == null ? "" : value.replaceAll("[\\p{Cntrl}&&[^\\n\\r\\t]]", "").trim();
		if (clean.length() > max) {
			throw refused(errorCode, "The " + field + " can be up to " + max + " characters.");
		}
		return clean.isEmpty() ? null : clean;
	}

	/** An Indian phone number as ten digits: "+91 98765 43210" and "098765 43210" are the same number. */
	public static String phone(String value, String errorCode) {
		String digits = value == null ? "" : value.replaceAll("[\\s()+.-]", "");
		if (digits.matches("91\\d{10}")) {
			digits = digits.substring(2);
		} else if (digits.matches("0\\d{10}")) {
			digits = digits.substring(1);
		}
		if (!digits.matches("[1-9][0-9]{9}")) {
			throw refused(errorCode, "Enter a 10-digit phone number.");
		}
		return digits;
	}

	/** One of an enum's names in any case; {@code fallback} for none, or refused when that is null. */
	public static <E extends Enum<E>> E choice(Class<E> type, String value, E fallback, String errorCode, String field) {
		if (value == null || value.isBlank()) {
			if (fallback != null) {
				return fallback;
			}
			throw refused(errorCode, "Choose the " + field + ".");
		}
		try {
			return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			throw refused(errorCode, "Unknown " + field + ".");
		}
	}
}
