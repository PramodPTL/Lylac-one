package com.lylac.erp.gst.application;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import com.lylac.erp.gst.application.GstReportService.Amounts;
import com.lylac.erp.gst.application.GstReportService.Check;
import com.lylac.erp.gst.application.GstReportService.DocumentsIssued;
import com.lylac.erp.gst.application.GstReportService.GstReturnData;
import com.lylac.erp.gst.application.GstReportService.HsnRow;
import com.lylac.erp.gst.application.GstReportService.NilRow;
import com.lylac.erp.gst.application.GstReportService.SummaryRow;
import com.lylac.erp.gst.application.GstReportService.Utilisation;

/**
 * GST fix plan phase 7: the whole return data of one GSTIN and period as one Excel workbook for the chartered
 * accountant, a sheet per section after a summary. Text is written as text, so nothing in it runs as a formula.
 */
public final class GstWorkbook {

	private GstWorkbook() {
	}

	public static byte[] of(GstReturnData d) {
		try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			Styles st = new Styles(wb);
			summary(wb.createSheet("Summary"), d, st);
			for (String section : List.of("b2b", "b2cl")) {
				documents(wb.createSheet(section.toUpperCase()), d, section, st);
			}
			Sheet b2cs = header(wb.createSheet("B2CS"), GstReportService.B2CS_HEADERS, st);
			for (SummaryRow r : d.b2cs()) {
				row(b2cs, st, GstReportService.b2csCells(r));
			}
			for (String section : List.of("cdnr", "cdnur")) {
				documents(wb.createSheet(section.toUpperCase()), d, section, st);
			}
			for (String type : List.of(GstReportService.B2B, GstReportService.B2C)) {
				Sheet hsn = header(wb.createSheet("HSN " + type), GstReportService.HSN_HEADERS, st);
				for (HsnRow r : d.hsn()) {
					if (r.supplyType().equals(type)) {
						row(hsn, st, GstReportService.hsnCells(r));
					}
				}
			}
			Sheet nil = header(wb.createSheet("Nil exempt non-GST"), GstReportService.NIL_HEADERS, st);
			for (NilRow r : d.nilTable()) {
				row(nil, st, r.supplyType(), r.nil(), r.exempt(), r.nonGst());
			}
			Sheet docs = header(wb.createSheet("Documents issued"), GstReportService.DOCS_HEADERS, st);
			for (DocumentsIssued r : d.documentsIssued()) {
				row(docs, st, GstReportService.docsCells(r));
			}
			documents(wb.createSheet("Purchases"), d, "inward", st);
			documents(wb.createSheet("Debit notes"), d, "debit-notes", st);
			documents(wb.createSheet("Expenses"), d, "expenses", st);
			documents(wb.createSheet("Supplier credits"), d, "supplier-credits", st);
			documents(wb.createSheet("ITC reversed"), d, "itc-reversals", st);
			wb.write(out);
			return out.toByteArray();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static void summary(Sheet s, GstReturnData d, Styles st) {
		row(s, st, "GSTIN", d.gstin());
		row(s, st, "State", d.stateCode());
		row(s, st, "Scheme", d.scheme());
		row(s, st, "Period", d.from() + " to " + d.to() + " (" + d.periodKind().toLowerCase() + ")");
		if (d.unassignedDocuments() > 0) {
			row(s, st, "Documents with no GSTIN in this period, left out", d.unassignedDocuments());
		}
		s.createRow(s.getLastRowNum() + 1);
		header(s, new String[] { "", "taxable", "cgst", "sgst", "igst", "cess" }, st);
		amounts(s, st, "Outward supplies", d.outward());
		amounts(s, st, "Input tax in the books", d.inputTax());
		amounts(s, st, "ITC reversed (in the books figure)", d.itcReversed());
		amounts(s, st, "ITC pending the supplier's return", d.itcPending());
		amounts(s, st, "ITC blocked", d.itcBlocked());
		amounts(s, st, "ITC usable now", d.itcUsable());
		amounts(s, st, "Tax to pay in cash", d.netPayable());
		amounts(s, st, "Credit carried forward", d.creditCarriedForward());
		if (d.compositionTax() != null) {
			row(s, st, "Composition turnover", d.compositionTurnover());
			amounts(s, st, "Composition tax (estimate)", d.compositionTax());
		}
		s.createRow(s.getLastRowNum() + 1);
		header(s, new String[] { "head", "liability", "from IGST credit", "from CGST credit", "from SGST credit",
				"from cess credit", "cash" }, st);
		for (Utilisation u : d.utilisation()) {
			row(s, st, u.head(), u.liability(), u.fromIgst(), u.fromCgst(), u.fromSgst(), u.fromCess(), u.cash());
		}
		s.createRow(s.getLastRowNum() + 1);
		header(s, new String[] { "books check", "report", "books", "" }, st);
		for (Check c : d.booksCheck()) {
			row(s, st, c.head(), c.report(), c.books(), c.matches() ? "matches" : "DOES NOT MATCH");
		}
		s.setColumnWidth(0, 48 * 256);
	}

	private static void amounts(Sheet s, Styles st, String label, Amounts a) {
		row(s, st, label, a.taxable(), a.cgst(), a.sgst(), a.igst(), a.cess());
	}

	private static void documents(Sheet s, GstReturnData d, String section, Styles st) {
		header(s, GstReportService.DOCUMENT_HEADERS, st);
		for (GstReportService.DocumentRow r : GstReportService.documents(d, section)) {
			row(s, st, GstReportService.documentCells(r));
		}
	}

	private static Sheet header(Sheet s, String[] names, Styles st) {
		Row r = s.createRow(s.getPhysicalNumberOfRows() == 0 ? 0 : s.getLastRowNum() + 1);
		for (int i = 0; i < names.length; i++) {
			Cell c = r.createCell(i);
			c.setCellValue(names[i]);
			c.setCellStyle(st.bold);
		}
		return s;
	}

	private static void row(Sheet s, Styles st, Object... values) {
		Row r = s.createRow(s.getPhysicalNumberOfRows() == 0 ? 0 : s.getLastRowNum() + 1);
		for (int i = 0; i < values.length; i++) {
			Cell c = r.createCell(i);
			Object v = values[i];
			if (v == null) {
				continue;
			}
			if (v instanceof BigDecimal b) {
				c.setCellValue(b.doubleValue());
				c.setCellStyle(st.money);
			} else if (v instanceof Number n) {
				c.setCellValue(n.doubleValue());
			} else if (v instanceof LocalDate day) {
				c.setCellValue(day);
				c.setCellStyle(st.date);
			} else {
				c.setCellValue(String.valueOf(v));
			}
		}
	}

	private static final class Styles {
		final CellStyle bold;
		final CellStyle money;
		final CellStyle date;

		Styles(XSSFWorkbook wb) {
			Font f = wb.createFont();
			f.setBold(true);
			bold = wb.createCellStyle();
			bold.setFont(f);
			money = wb.createCellStyle();
			money.setDataFormat(wb.createDataFormat().getFormat("#,##0.00"));
			date = wb.createCellStyle();
			date.setDataFormat(wb.createDataFormat().getFormat("dd-mm-yyyy"));
		}
	}
}
