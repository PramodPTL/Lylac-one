package com.lylac.erp.sales.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.catalog.application.CatalogService;
import com.lylac.erp.catalog.application.ProductInfo;
import com.lylac.erp.catalog.application.SaleMatch;
import com.lylac.erp.catalog.application.SaleQuantity;
import com.lylac.erp.catalog.domain.ProductUnit;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.inventory.application.InventoryService;
import com.lylac.erp.organisation.application.OrganisationService;

/** What the counter's search shows, best match first. It takes the same few queries for one result or thirty. */
@Service
public class CounterProducts {

	private static final int LIMIT = 30;

	/** A unit the medicine can be billed in, and how many base units it holds. */
	public record SaleUnit(String code, int factor) {
	}

	/**
	 * {@code price} is per base unit, from the batch that is sold next. {@code match} is BARCODE, SKU or TEXT;
	 * {@code saleUnit} is the scanned pack, else the unit a new line starts in. {@code available} is in base units.
	 * {@code nextExpiry} is that batch's, or null when it is not known; {@code nearExpiry} follows the business's alert days.
	 */
	public record CounterProduct(Long productId, String name, String sku, BigDecimal price, long available,
			String drugSchedule, boolean prescriptionRequired, String hsnCode, String genericName, String brand,
			String composition, String baseUnit, boolean looseSaleAllowed, List<SaleUnit> units, String saleUnit,
			String match, LocalDate nextExpiry, boolean nearExpiry, boolean lowStock) {
	}

	private final CatalogService catalog;
	private final InventoryService inventory;
	private final OrganisationService organisation;

	public CounterProducts(CatalogService catalog, InventoryService inventory, OrganisationService organisation) {
		this.catalog = catalog;
		this.inventory = inventory;
		this.organisation = organisation;
	}

	@Transactional(readOnly = true)
	public List<CounterProduct> search(String text) {
		ErpContext c = ErpContextHolder.current();
		List<SaleMatch> found = catalog.searchForSale(c.businessId(), c.branchId(), text, LIMIT);
		List<Long> ids = found.stream().map(m -> m.product().productId()).toList();
		Map<Long, List<ProductUnit>> packs = catalog.packs(c.businessId(), ids);
		Map<Long, InventoryService.SaleStock> stock = inventory.saleStock(c.businessId(), c.branchId(), ids);
		LocalDate alertFrom = LocalDate.now()
				.plusDays(organisation.requireSettings(c.businessId()).getExpiryAlertDays());
		return found.stream().map(m -> view(m, packs.getOrDefault(m.product().productId(), List.of()),
				stock.get(m.product().productId()), alertFrom)).toList();
	}

	private static CounterProduct view(SaleMatch m, List<ProductUnit> packs, InventoryService.SaleStock stock,
			LocalDate alertFrom) {
		ProductInfo p = m.product();
		List<SaleUnit> units = new ArrayList<>();
		units.add(new SaleUnit(p.baseUnit(), 1));
		packs.stream().filter(u -> u.isSellable() && !u.getUnitCode().equalsIgnoreCase(p.baseUnit()))
				.sorted(Comparator.comparingInt(ProductUnit::getFactor))
				.forEach(u -> units.add(new SaleUnit(u.getUnitCode(), u.getFactor())));
		long available = stock == null ? 0 : stock.available();
		LocalDate expiry = stock == null ? null : stock.next().getExpiryDate();
		return new CounterProduct(p.productId(), p.name(), p.sku(),
				stock == null ? p.basePrice() : SalesService.priceOf(stock.next(), p), available,
				p.drugSchedule(), p.prescriptionRequired(), p.hsnCode(), m.genericName(), m.brand(), p.composition(),
				p.baseUnit(), p.looseSaleAllowed(), units,
				m.barcodeUnit() != null ? m.barcodeUnit() : SaleQuantity.defaultUnit(p, packs),
				m.barcodeUnit() != null ? "BARCODE" : m.skuMatch() ? "SKU" : "TEXT", expiry,
				expiry != null && expiry.isBefore(alertFrom), available > 0 && available <= p.reorderLevel());
	}
}
