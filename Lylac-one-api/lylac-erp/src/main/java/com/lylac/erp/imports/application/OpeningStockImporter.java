package com.lylac.erp.imports.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.lylac.erp.catalog.application.CatalogService;
import com.lylac.erp.catalog.application.PackAmounts;
import com.lylac.erp.catalog.domain.ProductUnit;
import com.lylac.erp.catalog.application.ProductInfo;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.inventory.application.InventoryService;
import com.lylac.erp.inventory.application.InventoryService.BatchSpec;
import com.lylac.erp.inventory.domain.MovementType;

/**
 * Stock on the shelf on the first day, batch by batch with expiry and cost (V9.5). Each row becomes
 * an OPENING movement, which values the stock and posts it against opening balances.
 */
@Component
public class OpeningStockImporter implements Importer {

	private final CatalogService catalog;
	private final InventoryService inventory;

	public OpeningStockImporter(CatalogService catalog, InventoryService inventory) {
		this.catalog = catalog;
		this.inventory = inventory;
	}

	@Override
	public String kind() {
		return "OPENING_STOCK";
	}

	@Override
	public List<String> required() {
		return List.of("sku", "batch_no", "expiry_date", "quantity", "purchase_cost");
	}

	@Override
	public List<String> columns() {
		return List.of("sku", "batch_no", "expiry_date", "mfg_date", "quantity", "unit", "purchase_cost", "mrp",
				"selling_price");
	}

	/** Strips of the sample tablet, bottles of the syrup and tins of the powder, priced for one of that unit. */
	@Override
	public List<List<String>> sampleRows() {
		return List.of(
				List.of("DOLO650-15", "B2401", "2027-12", "", "10", "STRIP", "21.50", "30.91", "30.91"),
				List.of("BENADRYL-100", "BN0915", "2027-06", "", "24", "BOTTLE", "98.00", "132.00", "132.00"),
				List.of("CERELAC-300", "CW1188", "2027-03", "", "6", "TIN", "210.00", "275.00", "275.00"));
	}

	private record Line(Long productId, BatchSpec spec, int quantity) {
	}

	@Override
	public List<RowError> check(List<Map<String, String>> rows) {
		List<RowError> errors = new ArrayList<>();
		Set<String> seen = new HashSet<>();
		for (int i = 0; i < rows.size(); i++) {
			Cells r = new Cells(rows.get(i), i + 2, errors);
			Line l = parse(r);
			if (l == null || l.productId() == null || l.spec().batchNo() == null) {
				continue;
			}
			if (!seen.add(l.productId() + "|" + l.spec().batchNo().toUpperCase())) {
				r.error("batch_no", "appears twice for the same product in the file");
			} else if (inventory.findBatch(l.productId(), l.spec().batchNo()).isPresent()) {
				r.error("batch_no", "is already in stock at this branch; correct it with a stock adjustment");
			}
		}
		return errors;
	}

	@Override
	public String commit(Long jobId, List<Map<String, String>> rows) {
		List<RowError> ignored = new ArrayList<>();
		int units = 0;
		BigDecimal value = BigDecimal.ZERO;
		for (int i = 0; i < rows.size(); i++) {
			Line l = parse(new Cells(rows.get(i), i + 2, ignored));
			inventory.receive(l.spec(), l.quantity(), MovementType.OPENING, "IMPORT", jobId,
					"import:" + jobId + ":" + (i + 2));
			units += l.quantity();
			value = value.add(l.spec().purchaseCost().multiply(BigDecimal.valueOf(l.quantity())));
		}
		return rows.size() + " batches, " + units + " base units, valued at cost "
				+ value.setScale(2, java.math.RoundingMode.HALF_UP);
	}

	private Line parse(Cells r) {
		ErpContext c = ErpContextHolder.current();
		String sku = r.required("sku", 64);
		Long productId = null;
		ProductInfo product = null;
		if (sku != null) {
			Optional<ProductInfo> p = catalog.bySku(c.businessId(), c.branchId(), sku);
			if (p.isEmpty()) {
				r.error("sku", "is not a product of this branch: " + sku);
			} else {
				product = p.get();
				productId = product.productId();
			}
		}
		String batch = r.required("batch_no", 40);
		LocalDate expiry = r.date("expiry_date", true, true);
		LocalDate mfg = r.date("mfg_date", false, true);
		if (expiry != null && !expiry.isAfter(LocalDate.now())) {
			r.error("expiry_date", "has passed; expired stock is not brought in as opening stock");
		}
		if (mfg != null && expiry != null && !mfg.isBefore(expiry)) {
			r.error("mfg_date", "must be before the expiry date");
		}
		Integer qty = r.whole("quantity", true, 1, 1_000_000);
		BigDecimal cost = r.money("purchase_cost", true);
		BigDecimal mrp = r.money("mrp", false);
		BigDecimal selling = r.money("selling_price", false);
		if (mrp != null && selling != null && selling.compareTo(mrp) > 0) {
			r.error("selling_price", "is more than the MRP");
		}
		if (mrp != null && cost != null && cost.compareTo(mrp) > 0) {
			r.error("purchase_cost", "is more than the MRP");
		}
		// the quantity and prices are for one of the unit; a blank unit is the base unit, and is allowed only for a
		// product with no packs, so strips are never read as tablets (units plan, phase 5)
		int factor = 1;
		String unit = r.text("unit");
		if (product != null) {
			List<ProductUnit> packs = catalog.units(c.businessId(), product.productId()).stream()
					.filter(u -> u.getFactor() > 1).toList();
			if (unit == null) {
				if (!packs.isEmpty()) {
					r.error("unit", "is needed: " + sku + " has packs (" + String.join(", ",
							packs.stream().map(ProductUnit::getUnitCode).toList()) + "); give " + product.baseUnit()
							+ " for loose units");
				}
			} else if (!unit.equalsIgnoreCase(product.baseUnit())) {
				ProductUnit pack = packs.stream().filter(u -> u.getUnitCode().equalsIgnoreCase(unit)).findFirst()
						.orElse(null);
				if (pack == null) {
					r.error("unit", "is not a unit of " + sku + ": " + unit);
				} else {
					factor = pack.getFactor();
				}
			}
		}
		int typed = qty == null ? 0 : qty;
		int base = typed;
		BigDecimal baseCost = cost, baseMrp = mrp, baseSelling = selling;
		try {
			PackAmounts a = PackAmounts.of(factor, typed, cost, mrp, selling);
			base = a.quantity();
			baseCost = a.cost();
			baseMrp = a.mrp();
			baseSelling = a.sellingPrice();
		} catch (ErpException e) {
			r.error("quantity", e.getMessage());
		}
		return new Line(productId, new BatchSpec(productId, batch, mfg, expiry, baseCost, baseSelling, baseMrp), base);
	}
}
