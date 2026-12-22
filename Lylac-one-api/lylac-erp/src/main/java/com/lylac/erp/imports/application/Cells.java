package com.lylac.erp.imports.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Reads typed values out of a CSV row and records what is wrong with them. */
final class Cells {

	private final Map<String, String> row;
	private final int rowNo;
	private final List<Importer.RowError> errors;

	Cells(Map<String, String> row, int rowNo, List<Importer.RowError> errors) {
		this.row = row;
		this.rowNo = rowNo;
		this.errors = errors;
	}

	String text(String column) {
		String v = row.get(column);
		return v == null || v.isBlank() ? null : v.trim();
	}

	String required(String column, int max) {
		String v = text(column);
		if (v == null) {
			error(column, "is required");
		} else if (v.length() > max) {
			error(column, "is longer than " + max + " characters");
		}
		return v;
	}

	String optional(String column, int max) {
		String v = text(column);
		if (v != null && v.length() > max) {
			error(column, "is longer than " + max + " characters");
		}
		return v;
	}

	BigDecimal money(String column, boolean required) {
		String v = text(column);
		if (v == null) {
			if (required) {
				error(column, "is required");
			}
			return null;
		}
		try {
			BigDecimal d = new BigDecimal(v.replace(",", ""));
			if (d.signum() < 0) {
				error(column, "cannot be negative");
			} else if (d.stripTrailingZeros().scale() > 2) {
				error(column, "has more than two decimals");
			}
			return d;
		} catch (NumberFormatException e) {
			error(column, "is not a number: " + v);
			return null;
		}
	}

	Integer whole(String column, boolean required, int min, int max) {
		String v = text(column);
		if (v == null) {
			if (required) {
				error(column, "is required");
			}
			return null;
		}
		try {
			int n = Integer.parseInt(v);
			if (n < min || n > max) {
				error(column, "must be from " + min + " to " + max);
			}
			return n;
		} catch (NumberFormatException e) {
			error(column, "is not a whole number: " + v);
			return null;
		}
	}

	boolean yesNo(String column) {
		String v = text(column);
		if (v == null) {
			return false;
		}
		switch (v.toLowerCase(Locale.ROOT)) {
		case "yes", "y", "true", "1":
			return true;
		case "no", "n", "false", "0":
			return false;
		default:
			error(column, "must be yes or no");
			return false;
		}
	}

	/** A date as 2027-03-31 or 31/03/2027; an expiry may also be 03/2027, meaning the month's last day. */
	LocalDate date(String column, boolean required, boolean monthAllowed) {
		String v = text(column);
		if (v == null) {
			if (required) {
				error(column, "is required");
			}
			return null;
		}
		for (String p : List.of("yyyy-MM-dd", "dd/MM/yyyy", "dd-MM-yyyy")) {
			try {
				return LocalDate.parse(v, DateTimeFormatter.ofPattern(p));
			} catch (DateTimeParseException e) {
				// try the next form
			}
		}
		if (monthAllowed) {
			for (String p : List.of("MM/yyyy", "MM-yyyy", "yyyy-MM")) {
				try {
					return YearMonth.parse(v, DateTimeFormatter.ofPattern(p)).atEndOfMonth();
				} catch (DateTimeParseException e) {
					// try the next form
				}
			}
		}
		error(column, "is not a date (use 2027-03-31" + (monthAllowed ? " or 03/2027" : "") + "): " + v);
		return null;
	}

	void error(String column, String message) {
		errors.add(new Importer.RowError(rowNo, column, column.replace('_', ' ') + " " + message));
	}

	int rowNo() {
		return rowNo;
	}
}
