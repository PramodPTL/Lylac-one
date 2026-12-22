package com.lylac.erp.reports.application;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import com.lylac.erp.documents.application.DocumentContent;
import com.lylac.erp.documents.application.DocumentPdf;
import com.lylac.erp.imports.application.Csv;

/** Writes a report as CSV, Excel (Apache POI) or PDF (OpenPDF), per decision D15 (plan V10.2). */
public final class ReportExporter {

	public record File(String name, String contentType, byte[] data) {
	}

	private ReportExporter() {
	}

	public static File write(Report r, String format, String seller, String branch) {
		String base = r.key().toLowerCase().replace('_', '-') + (r.from() == null ? "-" + LocalDate.now()
				: "-" + r.from() + "-to-" + r.to());
		return switch (format == null ? "" : format.toLowerCase()) {
		case "csv" -> new File(base + ".csv", "text/csv;charset=UTF-8", csv(r).getBytes(java.nio.charset.StandardCharsets.UTF_8));
		case "xlsx" -> new File(base + ".xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", xlsx(r));
		case "pdf" -> new File(base + ".pdf", "application/pdf", pdf(r, seller, branch));
		default -> throw com.lylac.erp.common.error.ErpException.invalid("Format must be csv, xlsx or pdf");
		};
	}

	static String csv(Report r) {
		StringBuilder b = new StringBuilder();
		b.append(Csv.line(r.columns().stream().map(Report.Column::label).toList()));
		for (Map<String, Object> row : r.rows()) {
			b.append(Csv.line(r.columns().stream().map(c -> text(row.get(c.key()), c.type())).toList()));
		}
		if (!r.totals().isEmpty()) {
			List<String> t = new ArrayList<>();
			for (int i = 0; i < r.columns().size(); i++) {
				Report.Column c = r.columns().get(i);
				t.add(i == 0 ? "Total" : r.totals().containsKey(c.key()) ? text(r.totals().get(c.key()), c.type()) : "");
			}
			b.append(Csv.line(t));
		}
		return b.toString();
	}

	static byte[] xlsx(Report r) {
		try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			Sheet sheet = wb.createSheet(r.title().length() > 31 ? r.title().substring(0, 31) : r.title());
			Font boldFont = wb.createFont();
			boldFont.setBold(true);
			CellStyle bold = wb.createCellStyle();
			bold.setFont(boldFont);
			CellStyle money = wb.createCellStyle();
			money.setDataFormat(wb.createDataFormat().getFormat("#,##0.00"));
			CellStyle date = wb.createCellStyle();
			date.setDataFormat(wb.createDataFormat().getFormat("dd-mm-yyyy"));
			int n = 0;
			Row title = sheet.createRow(n++);
			title.createCell(0).setCellValue(r.title());
			title.getCell(0).setCellStyle(bold);
			sheet.createRow(n++).createCell(0).setCellValue(r.from() == null ? "As of " + LocalDate.now()
					: "From " + r.from() + " to " + r.to());
			n++;
			Row head = sheet.createRow(n++);
			for (int i = 0; i < r.columns().size(); i++) {
				Cell c = head.createCell(i);
				c.setCellValue(r.columns().get(i).label());
				c.setCellStyle(bold);
			}
			for (Map<String, Object> row : r.rows()) {
				Row x = sheet.createRow(n++);
				for (int i = 0; i < r.columns().size(); i++) {
					cell(x.createCell(i), row.get(r.columns().get(i).key()), r.columns().get(i).type(), money, date);
				}
			}
			if (!r.totals().isEmpty()) {
				Row x = sheet.createRow(n++);
				x.createCell(0).setCellValue("Total");
				x.getCell(0).setCellStyle(bold);
				for (int i = 1; i < r.columns().size(); i++) {
					Report.Column c = r.columns().get(i);
					if (r.totals().containsKey(c.key())) {
						cell(x.createCell(i), r.totals().get(c.key()), c.type(), money, date);
					}
				}
			}
			if (!r.checks().isEmpty()) {
				n++;
				for (Report.Check ch : r.checks()) {
					Row x = sheet.createRow(n++);
					x.createCell(0).setCellValue(ch.label());
					x.createCell(1).setCellValue(ch.report().doubleValue());
					x.createCell(2).setCellValue(ch.books().doubleValue());
					x.createCell(3).setCellValue(ch.matches() ? "matches" : "DOES NOT MATCH");
				}
			}
			for (int i = 0; i < r.columns().size(); i++) {
				sheet.autoSizeColumn(i);
			}
			wb.write(out);
			return out.toByteArray();
		} catch (IOException e) {
			throw new IllegalStateException("Cannot write the Excel file", e);
		}
	}

	private static void cell(Cell cell, Object v, String type, CellStyle money, CellStyle date) {
		if (v == null) {
			return;
		}
		switch (type) {
		case "money", "number" -> {
			cell.setCellValue(new BigDecimal(v.toString()).doubleValue());
			if ("money".equals(type)) {
				cell.setCellStyle(money);
			}
		}
		case "date" -> {
			LocalDate d = v instanceof LocalDate ld ? ld : v instanceof Date sd ? sd.toLocalDate() : LocalDate.parse(v.toString());
			cell.setCellValue(d);
			cell.setCellStyle(date);
		}
		default -> cell.setCellValue(v.toString());
		}
	}

	static byte[] pdf(Report r, String seller, String branch) {
		int rightFrom = 0;
		while (rightFrom < r.columns().size() && "text".equals(r.columns().get(rightFrom).type())) {
			rightFrom++;
		}
		List<List<String>> rows = new ArrayList<>();
		for (Map<String, Object> row : r.rows()) {
			rows.add(r.columns().stream().map(c -> text(row.get(c.key()), c.type())).toList());
		}
		List<DocumentContent.Field> totals = new ArrayList<>();
		for (Report.Column c : r.columns()) {
			if (r.totals().containsKey(c.key())) {
				totals.add(DocumentContent.Field.of(c.label(), text(r.totals().get(c.key()), c.type())));
			}
		}
		List<String> footer = new ArrayList<>();
		for (Report.Check ch : r.checks()) {
			footer.add(ch.label() + ": report " + ch.report() + ", books " + ch.books() + (ch.matches() ? " (matches)" : " (DOES NOT MATCH)"));
		}
		footer.add("Made " + LocalDate.now() + " by Lylac-One.");
		List<Float> widths = r.columns().stream().map(c -> "text".equals(c.type()) ? 2.5f : 1.2f).toList();
		return DocumentPdf.render(new DocumentContent(seller, branch == null ? List.of() : List.of(branch), r.title().toUpperCase(),
				List.of(DocumentContent.Field.of("Period", r.from() == null ? "As of " + LocalDate.now() : r.from() + " to " + r.to())),
				r.columns().stream().map(Report.Column::label).toList(), widths, rightFrom, List.of(), rows, totals, footer),
				false, null);
	}

	static String text(Object v, String type) {
		if (v == null) {
			return "";
		}
		if ("money".equals(type)) {
			return new BigDecimal(v.toString()).setScale(2, RoundingMode.HALF_UP).toPlainString();
		}
		if ("date".equals(type) && v instanceof Date d) {
			return d.toLocalDate().toString();
		}
		return v.toString();
	}
}
