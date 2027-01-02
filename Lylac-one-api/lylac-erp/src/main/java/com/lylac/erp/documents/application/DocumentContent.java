package com.lylac.erp.documents.application;

import java.util.List;

/**
 * What a printed document shows (plan V9.4), independent of the PDF library: the seller block, a
 * title, labelled header fields, a table of lines, labelled totals and footer notes. A document's
 * content is frozen as JSON when it is issued and every reprint is made from that JSON.
 *
 * @param rightFrom table columns at this index and after are right-aligned (amounts)
 * @param compact the columns the narrow 80 mm layout keeps, in order
 * @param bill what the customer's bill says; null for other documents, and for bills issued before it existed
 */
public record DocumentContent(String seller, List<String> sellerLines, String title, List<Field> header,
		List<String> columns, List<Float> widths, int rightFrom, List<Integer> compact, List<List<String>> rows,
		List<Field> totals, List<String> footer, Bill bill) {

	/** A document without the bill layout. */
	public DocumentContent(String seller, List<String> sellerLines, String title, List<Field> header,
			List<String> columns, List<Float> widths, int rightFrom, List<Integer> compact, List<List<String>> rows,
			List<Field> totals, List<String> footer) {
		this(seller, sellerLines, title, header, columns, widths, rightFrom, compact, rows, totals, footer, null);
	}

	/**
	 * The customer's bill, on A4 ({@link BillPdf}) and on the 80 mm roll ({@link RollPdf}). Its words are ready to print, so a reprint shows what the customer got.
	 *
	 * @param logo the store's logo as {@code STORE_CODE/file name}; null when it has none
	 * @param ids the licence and tax numbers under the address
	 * @param facts number, payment, date and time, beside the store's name
	 * @param parties the patient, and the doctor, GSTIN or place of supply when they are known
	 * @param rows one list per line, in the order of {@link BillPdf#COLUMNS}
	 * @param net what stands under the amount to pay
	 * @param reorderUrl the store's page, printed as a QR code; null prints none
	 */
	public record Bill(String store, List<String> address, String logo, List<Field> ids, List<Field> facts,
			List<Field> parties, List<List<String>> rows, String note, List<String> terms, List<Field> taxes,
			List<Field> counts, String netPayable, List<Field> net, String closing, String reorderUrl) {
	}

	public record Field(String label, String value, boolean strong) {

		public static Field of(String label, String value) {
			return new Field(label, value, false);
		}
	}
}
