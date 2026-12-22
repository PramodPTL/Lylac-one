package com.lylac.erp.imports.application;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** A small CSV reader and writer (RFC 4180 quoting), so imports need no new library (decision D15). */
public final class Csv {

	private Csv() {
	}

	/** Rows of the file; the first is the header. Throws IllegalArgumentException for a broken quote. */
	public static List<List<String>> parse(String text) {
		List<List<String>> rows = new ArrayList<>();
		List<String> row = new ArrayList<>();
		StringBuilder cell = new StringBuilder();
		boolean quoted = false;
		String s = text.startsWith("\uFEFF") ? text.substring(1) : text;
		for (int i = 0; i < s.length(); i++) {
			char ch = s.charAt(i);
			if (quoted) {
				if (ch == '"') {
					if (i + 1 < s.length() && s.charAt(i + 1) == '"') {
						cell.append('"');
						i++;
					} else {
						quoted = false;
					}
				} else {
					cell.append(ch);
				}
			} else if (ch == '"' && cell.length() == 0) {
				quoted = true;
			} else if (ch == ',') {
				row.add(cell.toString().trim());
				cell.setLength(0);
			} else if (ch == '\n' || ch == '\r') {
				if (ch == '\r' && i + 1 < s.length() && s.charAt(i + 1) == '\n') {
					i++;
				}
				row.add(cell.toString().trim());
				cell.setLength(0);
				if (!(row.size() == 1 && row.get(0).isEmpty())) {
					rows.add(row);
				}
				row = new ArrayList<>();
			} else {
				cell.append(ch);
			}
		}
		if (quoted) {
			throw new IllegalArgumentException("A quoted value is not closed");
		}
		if (cell.length() > 0 || !row.isEmpty()) {
			row.add(cell.toString().trim());
			if (!(row.size() == 1 && row.get(0).isEmpty())) {
				rows.add(row);
			}
		}
		return rows;
	}

	/** The data rows as maps from lower-case header to value; row numbers start at 2 (after the header). */
	public static List<Map<String, String>> records(List<List<String>> rows) {
		List<Map<String, String>> out = new ArrayList<>();
		if (rows.isEmpty()) {
			return out;
		}
		List<String> header = rows.get(0).stream().map(h -> h.toLowerCase(Locale.ROOT).trim().replace(' ', '_')).toList();
		for (int r = 1; r < rows.size(); r++) {
			Map<String, String> m = new LinkedHashMap<>();
			for (int i = 0; i < header.size(); i++) {
				m.put(header.get(i), i < rows.get(r).size() ? rows.get(r).get(i) : "");
			}
			out.add(m);
		}
		return out;
	}

	/** One CSV line. Values that a spreadsheet would run as a formula get a leading quote mark. */
	public static String line(List<?> values) {
		StringBuilder b = new StringBuilder();
		for (Object o : values) {
			if (b.length() > 0) {
				b.append(',');
			}
			String v = o == null ? "" : o.toString();
			if (!v.isEmpty() && "=+-@\t\r".indexOf(v.charAt(0)) >= 0 && !v.matches("-?\\d+(\\.\\d+)?")) {
				v = "'" + v;
			}
			if (v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
				v = "\"" + v.replace("\"", "\"\"") + "\"";
			}
			b.append(v);
		}
		return b.append("\r\n").toString();
	}
}
