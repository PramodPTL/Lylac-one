package com.lylac.erp.common.domain;

import java.time.LocalDate;

/** A financial year, April to March by default in India (plan V3.4). Label "2026-27". */
public record FinancialYear(LocalDate start, LocalDate end) {

	public static FinancialYear of(LocalDate day, int startMonth) {
		int year = day.getMonthValue() >= startMonth ? day.getYear() : day.getYear() - 1;
		LocalDate start = LocalDate.of(year, startMonth, 1);
		return new FinancialYear(start, start.plusYears(1).minusDays(1));
	}

	public String label() {
		if (start.getYear() == end.getYear()) {
			return String.valueOf(start.getYear());
		}
		return start.getYear() + "-" + String.format("%02d", end.getYear() % 100);
	}

	public boolean contains(LocalDate day) {
		return !day.isBefore(start) && !day.isAfter(end);
	}
}
