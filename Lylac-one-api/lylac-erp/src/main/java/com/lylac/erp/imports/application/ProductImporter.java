package com.lylac.erp.imports.application;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import com.lylac.erp.catalog.application.CatalogService;
import com.lylac.erp.gst.application.TaxClassService;
import com.lylac.erp.catalog.application.NewProductService;
import com.lylac.erp.catalog.application.ProductCreator;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.salesmanager.core.business.services.catalog.product.pharmacy.PharmacySchedules;

/** Products with their pharmacy details, made in the branch's shop catalogue (V9.5). Stock comes from opening stock. */
@Component
public class ProductImporter implements Importer {

	private final CatalogService catalog;
	private final ObjectProvider<ProductCreator> creator;
	private final TaxClassService taxClasses;

	public ProductImporter(CatalogService catalog, ObjectProvider<ProductCreator> creator, TaxClassService taxClasses) {
		this.catalog = catalog;
		this.creator = creator;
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
		return List.of("sku", "name", "price", "hsn_code", "gst_rate", "tax_class", "prescription_required",
				"drug_schedule", "composition");
	}

	@Override
	public List<RowError> check(List<Map<String, String>> rows) {
		ErpContext c = ErpContextHolder.current();
		List<RowError> errors = new ArrayList<>();
		if (creator.getIfAvailable() == null) {
			errors.add(new RowError(1, "", "Products cannot be made from an import in this installation"));
			return errors;
		}
		Set<String> seen = new HashSet<>();
		Map<String, Long> classes = classCodes();
		boolean registered = taxClasses.registered(c.businessId());
		for (int i = 0; i < rows.size(); i++) {
			Cells r = new Cells(rows.get(i), i + 2, errors);
			parse(r);
			gst(r, classes, registered);
			String sku = r.text("sku");
			if (sku != null) {
				if (!NewProductService.SKU.matcher(sku).matches()) {
					r.error("sku", "may use letters, digits and . _ - / only, up to 64");
				} else if (!seen.add(sku.toLowerCase())) {
					r.error("sku", "appears twice in the file");
				} else if (catalog.bySku(c.businessId(), c.branchId(), sku).isPresent()) {
					r.error("sku", "is already a product of this branch: " + sku);
				}
			}
		}
		return errors;
	}

	@Override
	public String commit(Long jobId, List<Map<String, String>> rows) {
		ErpContext c = ErpContextHolder.current();
		ProductCreator make = creator.getObject();
		List<RowError> ignored = new ArrayList<>();
		Map<String, Long> classes = classCodes();
		for (int i = 0; i < rows.size(); i++) {
			Cells r = new Cells(rows.get(i), i + 2, ignored);
			Long id = make.create(c.branchId(), parse(r));
			Long taxClass = gst(r, classes, false);
			if (taxClass != null) {
				taxClasses.assign(c.businessId(), List.of(id), taxClass, r.text("hsn_code"), null);
			}
		}
		return rows.size() + " products added";
	}

	/** Active tax classes by code (GST fix plan phase 2). */
	private Map<String, Long> classCodes() {
		Map<String, Long> out = new java.util.HashMap<>();
		taxClasses.list().stream().filter(v -> v.taxClass().isActive())
				.forEach(v -> out.put(v.taxClass().getCode(), v.taxClass().getId()));
		return out;
	}

	/**
	 * The GST rules of a row (phase 2, P2): a GST-registered business needs the HSN code, and {@code tax_class},
	 * when given, is the code of an active class. Returns the class's id, or null.
	 */
	private static Long gst(Cells r, Map<String, Long> classes, boolean registered) {
		if (registered && r.text("hsn_code") == null) {
			r.error("hsn_code", "is required: the business is registered for GST");
		}
		String code = r.text("tax_class");
		if (code == null) {
			return null;
		}
		Long id = classes.get(code.trim().toUpperCase(java.util.Locale.ROOT));
		if (id == null) {
			r.error("tax_class", "is not a tax class: " + code);
		}
		return id;
	}

	private static ProductCreator.NewProduct parse(Cells r) {
		String sku = r.required("sku", 64);
		String name = r.required("name", 100);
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
		String schedule = r.text("drug_schedule");
		try {
			schedule = PharmacySchedules.normalize(schedule);
		} catch (IllegalArgumentException e) {
			r.error("drug_schedule", "must be one of " + String.join(", ", PharmacySchedules.CODES));
		}
		return new ProductCreator.NewProduct(sku, name, price, hsn, rate, r.yesNo("prescription_required"), schedule,
				r.optional("composition", 500), true);
	}
}
