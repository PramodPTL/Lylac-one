package com.lylac.erp.reports.application;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * A finished report (plan V10.1): columns, rows, totals and, where the figures have a counterpart in
 * the books, the check against them.
 *
 * @param type of each column: text, number, money or date
 */
public record Report(String key, String title, Integer branchId, LocalDate from, LocalDate to, List<Column> columns,
		List<Map<String, Object>> rows, Map<String, Object> totals, List<Check> checks) {

	public record Column(String key, String label, String type) {
	}

	/** A report figure set against the same figure in the books or the stock ledger. */
	public record Check(String label, java.math.BigDecimal report, java.math.BigDecimal books, boolean matches) {
	}
}
