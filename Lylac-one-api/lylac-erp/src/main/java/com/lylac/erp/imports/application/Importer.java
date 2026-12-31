package com.lylac.erp.imports.application;

import java.util.List;
import java.util.Map;

/**
 * One kind of import (plan V9.5). {@link #check} reads every row and reports every problem without
 * changing anything; {@link #commit} is only called when the check found none, inside one
 * transaction, so a failure part-way leaves nothing behind.
 */
public interface Importer {

	record RowError(int row, String column, String message) {
	}

	String kind();

	/** The columns the file must have; others are allowed and ignored. */
	List<String> required();

	/** The columns the importer reads, for the template file. */
	List<String> columns();

	/** Example rows in the order of {@link #columns()}, for the sample file (units plan, phase 5); none by default. */
	default List<List<String>> sampleRows() {
		return List.of();
	}

	/** @param rows data rows; row number i is rows.get(i - 2) (row 1 is the header) */
	List<RowError> check(List<Map<String, String>> rows);

	/** Brings the rows in and returns a one-line summary. */
	String commit(Long jobId, List<Map<String, String>> rows);
}
