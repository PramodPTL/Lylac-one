package com.lylac.erp.organisation.application;

/**
 * Format and check-digit validation of a GSTIN (plan V4.1): 2-digit state code, 10-character PAN,
 * entity number, 'Z', check character (base-36 Luhn mod 36). It does not ask any government portal.
 */
public final class GstinValidator {

	private static final String CHARS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ";

	private GstinValidator() {
	}

	public static boolean isValid(String gstin) {
		if (gstin == null || !gstin.matches("\\d{2}[A-Z]{5}\\d{4}[A-Z][1-9A-Z]Z[0-9A-Z]")) {
			return false;
		}
		int state = Integer.parseInt(gstin.substring(0, 2));
		if (state < 1 || state > 38 && state != 97 && state != 99) {
			return false;
		}
		return checkChar(gstin.substring(0, 14)) == gstin.charAt(14);
	}

	public static char checkChar(String first14) {
		int sum = 0;
		for (int i = 0; i < first14.length(); i++) {
			int value = CHARS.indexOf(first14.charAt(i));
			int product = value * (i % 2 == 0 ? 1 : 2);
			sum += product / 36 + product % 36;
		}
		int check = (36 - sum % 36) % 36;
		return CHARS.charAt(check);
	}
}
