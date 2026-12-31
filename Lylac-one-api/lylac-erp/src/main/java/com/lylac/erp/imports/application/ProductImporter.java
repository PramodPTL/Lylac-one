package com.lylac.erp.imports.application;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import com.lylac.erp.catalog.application.NewProductService;
import com.lylac.erp.catalog.application.ProductCreator;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.gst.application.TaxClassService;
import com.salesmanager.core.business.services.catalog.product.pharmacy.PharmacySchedules;

/**
 * Products with their pharmacy details and units, made in the branch's shop catalogue (V9.5). Each row goes through
 * {@link NewProductService}, so an import follows every rule of the add-product form (units plan, phase 5); unlike the
 * form, an imported product is on the online store at once. Stock comes from opening stock.
 */
@Component
public class ProductImporter implements Importer {

	private final ObjectProvider<ProductCreator> creator;
	private final NewProductService products;
	private final TaxClassService taxClasses;

	public ProductImporter(ObjectProvider<ProductCreator> creator, NewProductService products,
			TaxClassService taxClasses) {
		this.creator = creator;
		this.products = products;
		this.taxClasses = taxClasses;
	}

	@Override
	public String kind() {
		return "PRODUCTS";
	}

	@Override
	public List<String> required() {
		return List.of("sku", "name", "price");
	}

	@Override
	public List<String> columns() {
		return List.of("sku", "name", "price", "hsn_code", "gst_rate", "prescription_required", "drug_schedule",
				"composition", "base_unit", "pack_unit", "pack_size", "loose_sale", "content_quantity", "content_unit",
				"barcode", "tax_class");
	}

	/** A tablet sold by the strip, a syrup with its content, and a tin of powder. */
	@Override
	public List<List<String>> sampleRows() {
		return List.of(
				List.of("DOLO650-15", "Dolo 650 Tablet", "30.91", "30049099", "12", "no", "", "Paracetamol 650 mg",
						"TABLET", "STRIP", "15", "yes", "", "", "", ""),
				List.of("BENADRYL-100", "Benadryl Cough Syrup", "132.00", "30049099", "12", "no", "", "Diphenhydramine",
						"BOTTLE", "", "", "no", "100", "ML", "", ""),
				List.of("CERELAC-300", "Cerelac Wheat Apple", "275.00", "19011090", "18", "no", "", "",
						"TIN", "", "", "no", "300", "G", "", ""));
	}

	@Override
	public List<RowError> check(List<Map<String, String>> rows) {
		List<RowError> errors = new ArrayList<>();
		if (creator.getIfAvailable() == null) {
			errors.add(new RowError(1, "", "Products cannot be made from an import in this installation"));
			return errors;
		}
		Set<String> seen = new HashSet<>();
		Set<String> barcodes = new HashSet<>();
		Map<String, Long> classes = classCodes();
		for (int i = 0; i < rows.size(); i++) {
			int before = errors.size();
			Cells r = new Cells(rows.get(i), i + 2, errors);
			NewProductService.Request in = parse(r, classes);
			String sku = r.text("sku");
			if (sku != null && !seen.add(sku.toLowerCase())) {
				r.error("sku", "appears twice in the file");
			}
			String barcode = r.text("barcode");
			if (barcode != null && !barcodes.add(barcode)) {
				r.error("barcode", "appears twice in the file");
			}
			if (errors.size() == before) {
				// the form's rules, the SKU and barcode against the branch's products included
				try {
					products.validate(in);
				} catch (ErpException e) {
					r.error(column(e.getMessage()), e.getMessage());
				}
			}
		}
		return errors;
	}

	@Override
	public String commit(Long jobId, List<Map<String, String>> rows) {
		List<RowError> ignored = new ArrayList<>();
		Map<String, Long> classes = classCodes();
		for (int i = 0; i < rows.size(); i++) {
			products.create(parse(new Cells(rows.get(i), i + 2, ignored), classes), true);
		}
		return rows.size() + " products added";
	}

	/** The column a rule's message is about, for the report; empty when it is not one column's. */
	private static String column(String message) {
		String m = message == null ? "" : message.toLowerCase(Locale.ROOT);
		if (m.contains("sku")) {
			return "sku";
		}
		if (m.contains("hsn")) {
			return "hsn_code";
		}
		if (m.contains("tax class")) {
			return "tax_class";
		}
		if (m.contains("barcode")) {
			return "barcode";
		}
		if (m.contains("content")) {
			return "content_quantity";
		}
		if (m.contains("pack") || m.contains("holds")) {
			return "pack_unit";
		}
		if (m.contains("base unit") || m.contains("unit")) {
			return "base_unit";
		}
		if (m.contains("price")) {
			return "price";
		}
		return "";
	}

	/** Active tax classes by code (GST fix plan phase 2). */
	private Map<String, Long> classCodes() {
		Map<String, Long> out = new java.util.HashMap<>();
		taxClasses.list().stream().filter(v -> v.taxClass().isActive())
				.forEach(v -> out.put(v.taxClass().getCode(), v.taxClass().getId()));
		return out;
	}

	private static NewProductService.Request parse(Cells r, Map<String, Long> classes) {
		String sku = r.required("sku", 64);
		String name = r.required("name", 100);
		// the price of one online unit: the strip when the strip is sold, else the base unit (ADR 0051)
		BigDecimal price = r.money("price", true);
		if (price != null && price.signum() == 0) {
			r.error("price", "must be more than 0");
		}
		String hsn = r.text("hsn_code");
		if (hsn != null && !NewProductService.HSN.matcher(hsn).matches()) {
			r.error("hsn_code", "must be 4, 6 or 8 digits");
		}
		BigDecimal rate = r.money("gst_rate", false);
		if (rate != null && rate.compareTo(BigDecimal.valueOf(40)) > 0) {
			r.error("gst_rate", "must be a percentage from 0 to 40");
		}
		// GST fix plan phase 2: tax_class, when given, is the code of an active class; the HSN code a registered
		// business needs is checked with the form's rules
		String classCode = r.text("tax_class");
		Long taxClass = classCode == null ? null : classes.get(classCode.trim().toUpperCase(Locale.ROOT));
		if (classCode != null && taxClass == null) {
			r.error("tax_class", "is not a tax class: " + classCode);
		}
		String schedule = r.text("drug_schedule");
		try {
			schedule = PharmacySchedules.normalize(schedule);
		} catch (IllegalArgumentException e) {
			r.error("drug_schedule", "must be one of " + String.join(", ", PharmacySchedules.CODES));
		}
		String packUnit = r.text("pack_unit");
		Integer packSize = r.whole("pack_size", false, 2, 100_000);
		if ((packUnit == null) != (packSize == null)) {
			r.error(packUnit == null ? "pack_unit" : "pack_size", "pack_unit and pack_size are given together");
		}
		List<NewProductService.PackInput> packs = packUnit == null || packSize == null ? List.of()
				: List.of(new NewProductService.PackInput(packUnit, packSize, null, null, true));
		BigDecimal content = null;
		String contentText = r.text("content_quantity");
		if (contentText != null) {
			try {
				content = new BigDecimal(contentText);
				if (content.stripTrailingZeros().scale() > 3) {
					r.error("content_quantity", "has at most 3 decimals");
				}
			} catch (NumberFormatException e) {
				r.error("content_quantity", "must be a number, such as 100 or 0.5");
			}
		}
		return new NewProductService.Request(sku, name, price, hsn, rate, r.yesNo("prescription_required"),
				schedule, r.optional("composition", 500), r.text("base_unit"), packs, r.yesNo("loose_sale"), content,
				r.text("content_unit"), null, r.text("barcode"), taxClass);
	}
}
