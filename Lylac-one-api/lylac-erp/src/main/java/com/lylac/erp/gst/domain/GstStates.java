package com.lylac.erp.gst.domain;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The two-digit GST state codes (the first two digits of a GSTIN) and the names an address may give
 * for each state (GST fix plan phase 1, gap S1). An address names its state as a Shopizer zone code
 * ("Rajasthan", "TamilNadu"), a name typed by hand ("Tamil Nadu") or a short code ("RJ", "TN");
 * all of them map to the same GST code. Anything else is not a known state.
 */
public final class GstStates {

	private static final Map<String, String> NAMES = new HashMap<>();
	private static final Map<String, String> CODES = new HashMap<>();

	static {
		add("01", "Jammu and Kashmir", "JK");
		add("02", "Himachal Pradesh", "HP");
		add("03", "Punjab", "PB");
		add("04", "Chandigarh", "CH");
		add("05", "Uttarakhand", "UK", "UT", "Uttaranchal");
		add("06", "Haryana", "HR");
		add("07", "Delhi", "DL", "New Delhi", "NCT of Delhi");
		add("08", "Rajasthan", "RJ");
		add("09", "Uttar Pradesh", "UP");
		add("10", "Bihar", "BR");
		add("11", "Sikkim", "SK");
		add("12", "Arunachal Pradesh", "AR");
		add("13", "Nagaland", "NL");
		add("14", "Manipur", "MN");
		add("15", "Mizoram", "MZ");
		add("16", "Tripura", "TR");
		add("17", "Meghalaya", "ML");
		add("18", "Assam", "AS");
		add("19", "West Bengal", "WB");
		add("20", "Jharkhand", "JH");
		add("21", "Odisha", "OD", "OR", "Orissa");
		add("22", "Chhattisgarh", "CG", "CT");
		add("23", "Madhya Pradesh", "MP");
		add("24", "Gujarat", "GJ");
		add("26", "Dadra and Nagar Haveli and Daman and Diu", "DN", "DD", "Daman and Diu", "Dadra and Nagar Haveli");
		add("27", "Maharashtra", "MH");
		add("29", "Karnataka", "KA");
		add("30", "Goa", "GA");
		add("31", "Lakshadweep", "LD");
		add("32", "Kerala", "KL");
		add("33", "Tamil Nadu", "TN");
		add("34", "Puducherry", "PY", "Pondicherry");
		add("35", "Andaman and Nicobar Islands", "AN", "Andaman and Nicobar");
		add("36", "Telangana", "TG", "TS");
		add("37", "Andhra Pradesh", "AP");
		add("38", "Ladakh", "LA");
	}

	private GstStates() {
	}

	private static void add(String code, String name, String... aliases) {
		CODES.put(code, name);
		NAMES.put(key(name), code);
		for (String a : aliases) {
			NAMES.put(key(a), code);
		}
	}

	/** Letters only, lower case, "&amp;" read as "and": "Tamil Nadu", "TamilNadu" and "tamil-nadu" are one key. */
	private static String key(String s) {
		return s.toLowerCase(Locale.ROOT).replace("&", "and").replaceAll("[^a-z]", "");
	}

	/**
	 * The GST code of a state as an address names it: a zone code, a name, a short code or the two
	 * digits themselves. Empty when the text names no state this list knows.
	 */
	public static Optional<String> codeOf(String state) {
		if (state == null || state.isBlank()) {
			return Optional.empty();
		}
		String t = state.trim();
		if (t.matches("\\d{2}")) {
			return CODES.containsKey(t) ? Optional.of(t) : Optional.empty();
		}
		return Optional.ofNullable(NAMES.get(key(t)));
	}

	/** The state's name for a GST code, for invoices ("08" is Rajasthan); the code itself when unknown. */
	public static String nameOf(String code) {
		return code == null ? null : CODES.getOrDefault(code, code);
	}

	/** True for a two-digit code of a state or union territory in this list. */
	public static boolean isKnown(String code) {
		return code != null && CODES.containsKey(code);
	}
}
