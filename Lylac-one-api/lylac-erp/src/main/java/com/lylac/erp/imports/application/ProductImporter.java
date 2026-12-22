package com.lylac.erp.imports.application;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import com.lylac.erp.catalog.application.CatalogService;
import com.lylac.erp.catalog.application.ProductCreator;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.salesmanager.core.business.services.catalog.product.pharmacy.PharmacySchedules;

/** Products with their pharmacy details, made in the branch's shop catalogue (V9.5). Stock comes from opening stock. */
@Component
public class ProductImporter implements Importer {

	private static final Pattern HSN = Pattern.compile("\\d{4}|\\d{6}|\\d{8}");
	private static final Pattern SKU = Pattern.compile("[A-Za-z0-9._\\-/]{1,64}");

	private final CatalogService catalog;
	private final ObjectProvider<ProductCreator> creator;

	public ProductImporter(CatalogService catalog, ObjectProvider<ProductCreator> creator) {
		this.catalog = catalog;
		this.creator = creator;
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
				"composition");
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
		for (int i = 0; i < rows.size(); i++) {
			Cells r = new Cells(rows.get(i), i + 2, errors);
			parse(r);
			String sku = r.text("sku");
			if (sku != null) {
				if (!SKU.matcher(sku).matches()) {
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
		for (int i = 0; i < rows.size(); i++) {
			make.create(c.branchId(), parse(new Cells(rows.get(i), i + 2, ignored)));
		}
		return rows.size() + " products added";
	}

	private static ProductCreator.NewProduct parse(Cells r) {
		String sku = r.required("sku", 64);
		String name = r.required("name", 100);
		BigDecimal price = r.money("price", true);
		if (price != null && price.signum() == 0) {
			r.error("price", "must be more than 0");
		}
		String hsn = r.text("hsn_code");
		if (hsn != null && !HSN.matcher(hsn).matches()) {
			r.error("hsn_code", "must be 4, 6 or 8 digits");
		}
		BigDecimal rate = r.money("gst_rate", false);
		if (rate != null && rate.compareTo(BigDecimal.valueOf(100)) > 0) {
			r.error("gst_rate", "must be a percentage from 0 to 100");
		}
		String schedule = r.text("drug_schedule");
		try {
			schedule = PharmacySchedules.normalize(schedule);
		} catch (IllegalArgumentException e) {
			r.error("drug_schedule", "must be one of " + String.join(", ", PharmacySchedules.CODES));
		}
		return new ProductCreator.NewProduct(sku, name, price, hsn, rate, r.yesNo("prescription_required"), schedule,
				r.optional("composition", 500));
	}
}
