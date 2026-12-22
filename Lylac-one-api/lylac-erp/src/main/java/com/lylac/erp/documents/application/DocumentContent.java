package com.lylac.erp.documents.application;

import java.util.List;

/**
 * What a printed document shows (plan V9.4), independent of the PDF library: the seller block, a
 * title, labelled header fields, a table of lines, labelled totals and footer notes. A document's
 * content is frozen as JSON when it is issued and every reprint is made from that JSON.
 *
 * @param rightFrom table columns at this index and after are right-aligned (amounts)
 * @param compact the columns the narrow 80 mm layout keeps, in order
 */
public record DocumentContent(String seller, List<String> sellerLines, String title, List<Field> header,
		List<String> columns, List<Float> widths, int rightFrom, List<Integer> compact, List<List<String>> rows,
		List<Field> totals, List<String> footer) {

	public record Field(String label, String value, boolean strong) {

		public static Field of(String label, String value) {
			return new Field(label, value, false);
		}
	}
}
