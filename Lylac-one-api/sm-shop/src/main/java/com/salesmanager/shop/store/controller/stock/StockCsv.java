package com.salesmanager.shop.store.controller.stock;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.salesmanager.core.business.services.catalog.product.stock.StockCount;

/**
 * Reads a stock CSV (ADR 0022): one SKU and quantity a line, separated by a comma. A first line
 * that names its columns (sku, and quantity, qty or stock) is a header, and its column order is
 * used. Values may be in double quotes. Blank lines are skipped, and a quantity that is not a whole
 * number is kept as missing, so the import reports that line.
 */
public final class StockCsv {

    private StockCsv() {
    }

    public static List<StockCount> read(String csv) {
        List<StockCount> counts = new ArrayList<>();
        if (csv == null) {
            return counts;
        }
        String text = csv.startsWith("\uFEFF") ? csv.substring(1) : csv;
        String[] lines = text.split("\r\n|\n|\r", -1);
        int skuColumn = 0;
        int quantityColumn = 1;
        boolean first = true;
        for (String line : lines) {
            if (line.isBlank()) {
                continue;
            }
            List<String> fields = fields(line);
            if (first) {
                first = false;
                int sku = indexOf(fields, "sku");
                int quantity = indexOf(fields, "quantity", "qty", "stock");
                if (sku >= 0 && quantity >= 0) {
                    skuColumn = sku;
                    quantityColumn = quantity;
                    continue;
                }
            }
            String sku = skuColumn < fields.size() ? fields.get(skuColumn) : null;
            String quantity = quantityColumn < fields.size() ? fields.get(quantityColumn) : null;
            counts.add(new StockCount(sku, wholeNumber(quantity)));
        }
        return counts;
    }

    private static int indexOf(List<String> fields, String... names) {
        for (int i = 0; i < fields.size(); i++) {
            String field = fields.get(i).trim().toLowerCase(Locale.ROOT);
            for (String name : names) {
                if (field.equals(name)) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static Integer wholeNumber(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (!trimmed.matches("-?\\d{1,9}")) {
            return null;
        }
        return Integer.valueOf(trimmed);
    }

    /** The comma-separated fields of a line; "" inside quotes is one quote. */
    static List<String> fields(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quoted) {
                if (c == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    field.append('"');
                    i++;
                } else if (c == '"') {
                    quoted = false;
                } else {
                    field.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == ',') {
                fields.add(field.toString().trim());
                field.setLength(0);
            } else {
                field.append(c);
            }
        }
        fields.add(field.toString().trim());
        return fields;
    }
}
