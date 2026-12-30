package com.lylac.erp.catalog.application;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.catalog.domain.GlobalProduct;
import com.lylac.erp.catalog.domain.ProductProfile;
import com.lylac.erp.catalog.domain.ProductUnit;
import com.lylac.erp.catalog.infrastructure.GlobalProductRepository;
import com.lylac.erp.catalog.infrastructure.ProductProfileRepository;
import com.lylac.erp.catalog.infrastructure.ProductUnitRepository;
import com.lylac.erp.catalog.infrastructure.StoreProductQuery;
import com.lylac.erp.catalog.infrastructure.StoreProductQuery.StoreProductRow;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.Branch;

/** Store products as the ERP sees them, the global master and units (plan V2.1 to V2.3). */
@Service
public class CatalogService {

	private final StoreProductQuery products;
	private final ProductProfileRepository profiles;
	private final ProductUnitRepository units;
	private final GlobalProductRepository globals;
	private final OrganisationService organisation;
	private final AuditService audit;
	private final ObjectProvider<ProductStock> stock;

	public CatalogService(StoreProductQuery products, ProductProfileRepository profiles, ProductUnitRepository units,
			GlobalProductRepository globals, OrganisationService organisation, AuditService audit,
			ObjectProvider<ProductStock> stock) {
		this.products = products;
		this.profiles = profiles;
		this.units = units;
		this.globals = globals;
		this.organisation = organisation;
		this.audit = audit;
		this.stock = stock;
	}

	/** The store ids (branches) of a business: product reads never leave them. */
	@Transactional(readOnly = true)
	public List<Integer> storesOf(Integer businessId) {
		return organisation.branches(businessId).stream().map(Branch::getStoreId).toList();
	}

	@Transactional(readOnly = true)
	public ProductInfo product(Integer businessId, Long productId) {
		StoreProductRow row = products.get(storesOf(businessId), productId)
				.orElseThrow(() -> ErpException.notFound("Product"));
		return info(businessId, row, profiles.findByBusinessIdAndProductId(businessId, productId).orElse(null));
	}

	@Transactional(readOnly = true)
	public Optional<ProductInfo> bySku(Integer businessId, Integer storeId, String sku) {
		return products.bySku(storeId, sku).filter(r -> storesOf(businessId).contains(r.storeId()))
				.map(r -> info(businessId, r, profiles.findByBusinessIdAndProductId(businessId, r.productId()).orElse(null)));
	}

	@Transactional(readOnly = true)
	public List<ProductInfo> search(Integer businessId, Collection<Integer> storeIds, String text, int limit) {
		List<Integer> allowed = storesOf(businessId).stream().filter(storeIds::contains).toList();
		if (allowed.isEmpty()) {
			return List.of();
		}
		List<StoreProductRow> rows = products.search(allowed, text, Math.min(200, Math.max(1, limit)));
		Map<Long, ProductProfile> byProduct = profiles
				.findByBusinessIdAndProductIdIn(businessId, rows.stream().map(StoreProductRow::productId).toList())
				.stream().collect(Collectors.toMap(ProductProfile::getProductId, Function.identity()));
		return rows.stream().map(r -> info(businessId, r, byProduct.get(r.productId()))).toList();
	}

	/** Sort keys of a product list (ADR 0050); the default is the product number. */
	public static final List<String> PRODUCT_SORTS = List.of("id", "sku", "name");

	/**
	 * One page of the products of {@code storeIds} (only the business's own) matching {@code text},
	 * sorted by {@link #PRODUCT_SORTS}; {@code defaultCount} rows when none is asked for.
	 */
	@Transactional(readOnly = true)
	public org.springframework.data.domain.Page<ProductInfo> page(Integer businessId, Collection<Integer> storeIds,
			String text, com.lylac.erp.common.web.ErpPaging.Request request, int defaultCount) {
		org.springframework.data.domain.Pageable pageable = com.lylac.erp.common.web.ErpPaging.pageable(request,
				defaultCount, null);
		String key = com.lylac.erp.common.web.ErpPaging.key(request, PRODUCT_SORTS, "id");
		boolean descending = com.lylac.erp.common.web.ErpPaging.descending(request, false);
		List<Integer> allowed = storesOf(businessId).stream().filter(storeIds::contains).toList();
		if (allowed.isEmpty()) {
			return new org.springframework.data.domain.PageImpl<>(List.of(), pageable, 0);
		}
		long total = products.count(allowed, text);
		List<StoreProductRow> rows = total == 0 ? List.of()
				: products.page(allowed, text, StoreProductQuery.ProductOrder.valueOf(key.toUpperCase(java.util.Locale.ROOT)),
						descending, pageable.getOffset(), pageable.getPageSize());
		Map<Long, ProductProfile> byProduct = rows.isEmpty() ? Map.of() : profiles
				.findByBusinessIdAndProductIdIn(businessId, rows.stream().map(StoreProductRow::productId).toList())
				.stream().collect(Collectors.toMap(ProductProfile::getProductId, Function.identity()));
		return new org.springframework.data.domain.PageImpl<>(
				rows.stream().map(r -> info(businessId, r, byProduct.get(r.productId()))).toList(), pageable, total);
	}

	/** Products of one branch for a search box, by name, with what tells nearly equal ones apart. */
	@Transactional(readOnly = true)
	public List<ProductChoice> choices(Integer businessId, Integer branchId, String text, int limit) {
		return storesOf(businessId).contains(branchId) ? choices(businessId, branchId, products.page(List.of(branchId),
				text, StoreProductQuery.ProductOrder.NAME, false, 0, limit)) : List.of();
	}

	List<ProductChoice> choices(Integer businessId, Integer branchId, List<StoreProductRow> rows) {
		if (rows.isEmpty()) {
			return List.of();
		}
		List<Long> ids = rows.stream().map(StoreProductRow::productId).toList();
		Map<Long, StoreProductQuery.LabelRow> labels = products.labels(branchId, ids).stream()
				.collect(Collectors.toMap(StoreProductQuery.LabelRow::productId, Function.identity()));
		Map<Long, ProductProfile> byProduct = profiles.findByBusinessIdAndProductIdIn(businessId, ids).stream()
				.collect(Collectors.toMap(ProductProfile::getProductId, Function.identity()));
		Map<Long, List<ProductUnit>> packs = packs(businessId, ids);
		return rows.stream().map(r -> {
			StoreProductQuery.LabelRow label = labels.get(r.productId());
			ProductProfile profile = byProduct.get(r.productId());
			return new ProductChoice(r.productId(), r.sku(), r.name(), profile == null ? "UNIT" : profile.getBaseUnit(),
					label == null ? null : label.strength(), label == null ? null : label.manufacturer(),
					packs.getOrDefault(r.productId(), List.of()).stream().filter(u -> u.getFactor() > 1)
							.map(u -> new ProductChoice.Pack(u.getUnitCode(), u.getFactor())).toList());
		}).toList();
	}

	/** Finds what the counter can sell in one branch: by barcode, SKU, name, generic name, brand or composition. */
	@Transactional(readOnly = true)
	public List<SaleMatch> searchForSale(Integer businessId, Integer branchId, String text, int limit) {
		if (!storesOf(businessId).contains(branchId)) {
			return List.of();
		}
		return products.searchForSale(businessId, branchId, text, limit).stream().map(r -> {
			StoreProductRow p = r.product();
			return new SaleMatch(new ProductInfo(p.productId(), p.storeId(), p.sku(), p.name(), p.price(), p.v1Quantity(),
					r.globalProductId(), p.hsnCode(), p.gstRate(), p.drugSchedule(),
					Boolean.TRUE.equals(p.prescriptionRequired()), p.composition(),
					r.baseUnit() == null ? "UNIT" : r.baseUnit(), Boolean.TRUE.equals(r.looseSaleAllowed()),
					r.reorderLevel() == null ? 0 : r.reorderLevel(), p.onlineFactor()), r.genericName(), r.brand(), r.skuMatch(), r.barcodeUnit());
		}).toList();
	}

	/** Every product of the business's stores, with no paging (for one-off setup such as seeding GST rates). */
	@Transactional(readOnly = true)
	public List<ProductInfo> all(Integer businessId) {
		List<Integer> stores = storesOf(businessId);
		if (stores.isEmpty()) {
			return List.of();
		}
		List<StoreProductRow> rows = products.search(stores, null, 100_000);
		Map<Long, ProductProfile> byProduct = profiles
				.findByBusinessIdAndProductIdIn(businessId, rows.stream().map(StoreProductRow::productId).toList())
				.stream().collect(Collectors.toMap(ProductProfile::getProductId, Function.identity()));
		return rows.stream().map(r -> info(businessId, r, byProduct.get(r.productId()))).toList();
	}

	@Transactional(readOnly = true)
	public List<StoreProductRow> v1Stock(Integer storeId) {
		return products.withV1Stock(storeId);
	}

	/** Shows the shop how many whole online units {@code availableBase} base units make (ADR 0051). */
	@Transactional
	public void writeV1Quantity(Integer businessId, Integer storeId, Long productId, long availableBase) {
		int factor = product(businessId, productId).onlineFactor();
		products.writeV1Quantity(storeId, productId, (int) Math.min(Integer.MAX_VALUE, availableBase / factor));
	}

	@Transactional
	public ProductProfile profile(Integer businessId, Long productId) {
		return profiles.findByBusinessIdAndProductId(businessId, productId).orElseGet(() -> {
			StoreProductRow row = products.get(storesOf(businessId), productId)
					.orElseThrow(() -> ErpException.notFound("Product"));
			ProductProfile p = new ProductProfile();
			p.setBusinessId(businessId);
			p.setProductId(productId);
			p.setStoreId(row.storeId());
			return profiles.save(p);
		});
	}

	@Transactional
	public ProductInfo updateProfile(Integer businessId, Long productId, String baseUnit, Boolean looseSaleAllowed,
			Integer reorderLevel, boolean stockCountUnchanged) {
		ProductProfile p = profile(businessId, productId);
		if (baseUnit != null && !baseUnit.isBlank()) {
			String unit = baseUnit.trim().toUpperCase();
			long held = unit.equals(p.getBaseUnit()) || stockCountUnchanged ? 0
					: stock.stream().mapToLong(s -> s.held(businessId, p.getStoreId(), productId)).sum();
			if (held != 0) {
				// a new name converts nothing: 20 strips would become 20 tablets (ADR 0051)
				throw ErpException.conflict("BASE_UNIT_HAS_STOCK", held + " " + p.getBaseUnit()
						+ " are in stock and would become " + held + " " + unit);
			}
			p.setBaseUnit(unit);
		}
		if (looseSaleAllowed != null) {
			p.setLooseSaleAllowed(looseSaleAllowed);
		}
		if (reorderLevel != null) {
			if (reorderLevel < 0) {
				throw ErpException.invalid("Reorder level cannot be negative");
			}
			p.setReorderLevel(reorderLevel);
		}
		audit.record("ProductProfile", productId, "UPDATE", null, Map.of("baseUnit", p.getBaseUnit(),
				"looseSale", p.isLooseSaleAllowed(), "reorderLevel", p.getReorderLevel()));
		return product(businessId, productId);
	}

	/** Links a store product to the global master (D6): the master's schedule and HSN apply from now on. */
	@Transactional
	public ProductInfo link(Integer businessId, Long productId, Long globalProductId) {
		ProductProfile p = profile(businessId, productId);
		if (globalProductId != null) {
			GlobalProduct g = globals.findById(globalProductId).filter(x -> "ACTIVE".equals(x.getStatus()))
					.orElseThrow(() -> ErpException.notFound("Global product"));
			globalProductId = g.getId();
		}
		Long before = p.getGlobalProductId();
		p.setGlobalProductId(globalProductId);
		audit.record("ProductProfile", productId, "LINK", before, globalProductId);
		return product(businessId, productId);
	}

	@Transactional(readOnly = true)
	public List<GlobalProduct> searchGlobal(String q) {
		return q == null || q.isBlank() ? globals.findByStatusOrderByNameAsc("ACTIVE", PageRequest.of(0, 50))
				: globals.search(q.trim(), PageRequest.of(0, 50));
	}

	// units (V2.3)

	@Transactional(readOnly = true)
	public List<ProductUnit> units(Integer businessId, Long productId) {
		product(businessId, productId);
		return units.findByBusinessIdAndProductIdOrderByFactorAsc(businessId, productId);
	}

	/** The pack units of several products at once, smallest first; a product with none is not in the map. */
	@Transactional(readOnly = true)
	public Map<Long, List<ProductUnit>> packs(Integer businessId, Collection<Long> productIds) {
		return productIds.isEmpty() ? Map.of()
				: units.findByBusinessIdAndProductIdInOrderByFactorAsc(businessId, productIds).stream()
						.collect(Collectors.groupingBy(ProductUnit::getProductId));
	}

	@Transactional
	public ProductUnit addUnit(Integer businessId, Long productId, String code, int factor, String barcode,
			boolean sellable) {
		ProductInfo info = product(businessId, productId);
		if (code == null || !code.trim().toUpperCase().matches("[A-Z0-9_]{1,20}")) {
			throw ErpException.invalid("Unit code must be 1 to 20 letters, digits or _");
		}
		if (factor < 1) {
			throw ErpException.invalid("A unit holds at least one base unit");
		}
		String unitCode = code.trim().toUpperCase();
		if (units.findByBusinessIdAndProductIdOrderByFactorAsc(businessId, productId).stream()
				.anyMatch(u -> u.getUnitCode().equals(unitCode))) {
			throw ErpException.conflict("DUPLICATE", "This unit exists for the product");
		}
		if (barcode != null && !barcode.isBlank() && units.findByBusinessIdAndBarcode(businessId, barcode.trim()).isPresent()) {
			throw ErpException.conflict("DUPLICATE", "Another pack already has this barcode");
		}
		ProductUnit u = new ProductUnit();
		u.setBusinessId(businessId);
		u.setProductId(productId);
		u.setUnitCode(unitCode);
		u.setFactor(factor);
		u.setBarcode(barcode == null || barcode.isBlank() ? null : barcode.trim());
		u.setSellable(sellable);
		u = units.save(u);
		units.flush();
		audit.record("ProductUnit", u.getId(), "CREATE", null, Map.of("unit", unitCode, "factor", factor));
		stock.forEach(s -> s.unitsChanged(businessId, info.storeId(), productId));
		return u;
	}

	@Transactional
	public void deleteUnit(Integer businessId, Long unitId) {
		ProductUnit u = units.findByBusinessIdAndId(businessId, unitId).orElseThrow(() -> ErpException.notFound("Unit"));
		ProductInfo info = product(businessId, u.getProductId());
		units.delete(u);
		units.flush();
		audit.record("ProductUnit", unitId, "DELETE", u.getUnitCode(), null);
		stock.forEach(s -> s.unitsChanged(businessId, info.storeId(), u.getProductId()));
	}

	/** Base units in {@code quantity} of the given pack unit, for stock coming in; see SaleQuantity for a sale. */
	@Transactional(readOnly = true)
	public int toBaseUnits(Integer businessId, Long productId, String unitCode, int quantity) {
		if (quantity <= 0) {
			throw ErpException.invalid("Quantity must be more than 0");
		}
		ProductInfo info = product(businessId, productId);
		if (unitCode == null || unitCode.isBlank() || unitCode.equalsIgnoreCase(info.baseUnit())) {
			return quantity;
		}
		ProductUnit unit = units.findByBusinessIdAndProductIdOrderByFactorAsc(businessId, productId).stream()
				.filter(u -> u.getUnitCode().equalsIgnoreCase(unitCode)).findFirst()
				.orElseThrow(() -> ErpException.invalid("Unknown unit " + unitCode));
		return Math.multiplyExact(quantity, unit.getFactor());
	}

	// platform master (V2.1, D5)

	@Transactional
	public GlobalProduct saveGlobal(Long id, GlobalProduct change) {
		GlobalProduct g = id == null ? new GlobalProduct()
				: globals.findById(id).orElseThrow(() -> ErpException.notFound("Global product"));
		if (change.getName() == null || change.getName().isBlank()) {
			throw ErpException.invalid("Name is required");
		}
		if (change.getHsnCode() != null && !change.getHsnCode().isBlank() && !change.getHsnCode().matches("\\d{4,8}")) {
			throw ErpException.invalid("HSN code must be 4 to 8 digits");
		}
		g.setName(change.getName().trim());
		g.setGenericName(change.getGenericName());
		g.setBrand(change.getBrand());
		g.setStrength(change.getStrength());
		g.setDosageForm(change.getDosageForm());
		g.setManufacturer(change.getManufacturer());
		g.setHsnCode(blankToNull(change.getHsnCode()));
		g.setDrugSchedule(blankToNull(change.getDrugSchedule()));
		g.setComposition(change.getComposition());
		g.setPrescriptionRequired(change.isPrescriptionRequired());
		g.setGtin(blankToNull(change.getGtin()));
		if (change.getStatus() != null) {
			g.setStatus(change.getStatus());
		}
		g = globals.save(g);
		audit.record("GlobalProduct", g.getId(), id == null ? "CREATE" : "UPDATE", null, Map.of("name", g.getName()));
		return g;
	}

	/**
	 * Seeds the master from one business's unlinked products (D5): a master entry per product, then
	 * links them. Existing entries with the same name are reused, never overwritten.
	 */
	@Transactional
	public int seedFrom(Integer businessId) {
		int linked = 0;
		for (Integer store : storesOf(businessId)) {
			for (StoreProductRow r : products.withV1Stock(store)) {
				ProductProfile p = profile(businessId, r.productId());
				if (p.getGlobalProductId() != null || r.name() == null) {
					continue;
				}
				GlobalProduct g = globals.findByNameIgnoreCaseAndStrengthIgnoreCase(r.name(), "").stream().findFirst()
						.orElse(null);
				if (g == null) {
					g = new GlobalProduct();
					g.setName(r.name());
					g.setStrength("");
					g.setHsnCode(r.hsnCode());
					g.setDrugSchedule(r.drugSchedule());
					g.setComposition(r.composition());
					g.setPrescriptionRequired(Boolean.TRUE.equals(r.prescriptionRequired()));
					g = globals.save(g);
				}
				p.setGlobalProductId(g.getId());
				linked++;
			}
		}
		return linked;
	}

	private ProductInfo info(Integer businessId, StoreProductRow r, ProductProfile profile) {
		GlobalProduct g = profile == null || profile.getGlobalProductId() == null ? null
				: globals.findById(profile.getGlobalProductId()).orElse(null);
		String hsn = g != null && g.getHsnCode() != null ? g.getHsnCode() : r.hsnCode();
		String schedule = g != null ? g.getDrugSchedule() : r.drugSchedule();
		boolean rx = g != null ? g.isPrescriptionRequired() : Boolean.TRUE.equals(r.prescriptionRequired());
		String composition = g != null && g.getComposition() != null ? g.getComposition() : r.composition();
		return new ProductInfo(r.productId(), r.storeId(), r.sku(), r.name(), r.price(), r.v1Quantity(),
				g == null ? null : g.getId(), hsn, r.gstRate(), schedule, rx, composition,
				profile == null ? "UNIT" : profile.getBaseUnit(), profile != null && profile.isLooseSaleAllowed(),
				profile == null ? 0 : profile.getReorderLevel(), r.onlineFactor());
	}

	private static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}
}
