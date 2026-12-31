package com.lylac.erp.catalog.application;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.LinkedHashMap;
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
import com.lylac.erp.catalog.domain.UnitCode;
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
	private final ObjectProvider<ProductDrafts> drafts;
	private final ObjectProvider<ProductCreator> creator;

	/** A barcode fits the column that holds it. */
	public static final int BARCODE_LENGTH = 40;

	public CatalogService(StoreProductQuery products, ProductProfileRepository profiles, ProductUnitRepository units,
			GlobalProductRepository globals, OrganisationService organisation, AuditService audit,
			ObjectProvider<ProductStock> stock, ObjectProvider<ProductDrafts> drafts,
			ObjectProvider<ProductCreator> creator) {
		this.products = products;
		this.profiles = profiles;
		this.units = units;
		this.globals = globals;
		this.organisation = organisation;
		this.audit = audit;
		this.stock = stock;
		this.drafts = drafts;
		this.creator = creator;
	}

	/** The store ids (branches) of a business: product reads never leave them. */
	@Transactional(readOnly = true)
	public List<Integer> storesOf(Integer businessId) {
		return organisation.branches(businessId).stream().map(Branch::getStoreId).toList();
	}

	/**
	 * What the shop sells these products as, by product id (units plan, phase 5). Products without ERP details are
	 * left out, so the shop shows what it showed before.
	 */
	@Transactional(readOnly = true)
	public Map<Long, SoldAs> soldAs(Collection<Long> productIds) {
		Map<Long, SoldAs> out = new LinkedHashMap<>();
		products.soldAs(productIds).forEach(r -> out.put(r.productId(), soldAs(r)));
		return out;
	}

	/** The same for SKUs of one store, as an order's lines name their products. */
	@Transactional(readOnly = true)
	public Map<String, SoldAs> soldAsBySku(Integer storeId, Collection<String> skus) {
		Map<String, SoldAs> out = new LinkedHashMap<>();
		products.soldAsBySku(storeId, skus).forEach(r -> out.put(r.sku(), soldAs(r)));
		return out;
	}

	private static SoldAs soldAs(StoreProductQuery.SoldAsRow r) {
		return new SoldAs(r.unit(), r.factor(), r.baseUnit(), r.contentQuantity(), r.contentUnit());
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
					r.reorderLevel() == null ? 0 : r.reorderLevel(), p.onlineFactor(), p.onlineUnit(), p.contentQuantity(),
					p.contentUnit()), r.genericName(), r.brand(), r.skuMatch(), r.barcodeUnit());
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
		return updateProfile(businessId, productId, baseUnit, looseSaleAllowed, reorderLevel, null, null,
				stockCountUnchanged);
	}

	/**
	 * Changes the base unit, loose sale, reorder level and content; a null leaves that field as it is, and a blank
	 * {@code contentUnit} clears the content. A new base unit comes from the fixed list (decision 5), and its
	 * factor-1 barcode row is renamed with it.
	 */
	@Transactional
	public ProductInfo updateProfile(Integer businessId, Long productId, String baseUnit, Boolean looseSaleAllowed,
			Integer reorderLevel, BigDecimal contentQuantity, String contentUnit, boolean stockCountUnchanged) {
		ProductProfile p = profile(businessId, productId);
		if (baseUnit != null && !baseUnit.isBlank()) {
			String unit = baseUnit.trim().toUpperCase();
			if (!unit.equals(p.getBaseUnit())) {
				List<ProductUnit> packs = units.findByBusinessIdAndProductIdOrderByFactorAsc(businessId, productId);
				// a pack is counted in the base unit: the base unit cannot be one of its own packs (rule 5)
				if (packs.stream().anyMatch(u -> u.getUnitCode().equals(unit) && u.getFactor() > 1)) {
					throw ErpException.conflict("UNIT_CLASH", unit + " is a pack of this product, so it cannot be the base unit");
				}
				requireBaseUnitCode(unit);
				if (!stockCountUnchanged) {
					requireRenameIsSafe(businessId, p, unit);
				}
				String old = p.getBaseUnit();
				p.setBaseUnit(unit);
				renameBarcodeRow(packs, old, unit);
			}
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
		if (contentUnit != null && contentUnit.isBlank()) {
			p.setContentQuantity(null);
			p.setContentUnit(null);
		} else if (contentUnit != null || contentQuantity != null) {
			Content content = requireContent(contentQuantity, contentUnit);
			p.setContentQuantity(content.quantity());
			p.setContentUnit(content.unit());
		}
		Map<String, Object> after = new java.util.LinkedHashMap<>();
		after.put("baseUnit", p.getBaseUnit());
		after.put("looseSale", p.isLooseSaleAllowed());
		after.put("reorderLevel", p.getReorderLevel());
		after.put("contentQuantity", p.getContentQuantity());
		after.put("contentUnit", p.getContentUnit());
		audit.record("ProductProfile", productId, "UPDATE", null, after);
		return product(businessId, productId);
	}

	/** The factor-1 row that holds the product's own barcode carries the base unit's name, so it moves with it. */
	private void renameBarcodeRow(List<ProductUnit> packs, String from, String to) {
		if (packs.stream().anyMatch(u -> u.getUnitCode().equals(to))) {
			return;
		}
		packs.stream().filter(u -> u.getFactor() == 1 && u.getUnitCode().equals(from)).findFirst().ifPresent(u -> {
			u.setUnitCode(to);
			audit.record("ProductUnit", u.getId(), "RENAME", from, to);
		});
	}

	/** What one base unit contains: a description such as 10 ML, never used in stock arithmetic (rule 7). */
	public record Content(BigDecimal quantity, String unit) {
	}

	/** Units a content may be given in. */
	public static final List<String> CONTENT_UNITS = List.of("ML", "L", "MG", "G", "KG");

	/** Both or neither; a quantity above 0 with at most 3 decimals, in ML, L, MG, G or KG. */
	public static Content requireContent(BigDecimal quantity, String unit) {
		String u = unit == null || unit.isBlank() ? null : unit.trim().toUpperCase(java.util.Locale.ROOT);
		if (quantity == null && u == null) {
			return new Content(null, null);
		}
		if (quantity == null || u == null || !CONTENT_UNITS.contains(u)) {
			throw ErpException.invalid("Content needs a quantity and one of " + String.join(", ", CONTENT_UNITS));
		}
		if (quantity.signum() <= 0 || quantity.stripTrailingZeros().scale() > 3
				|| quantity.compareTo(new BigDecimal("9999999.999")) > 0) {
			throw ErpException.invalid("Content must be more than 0, with at most 3 decimals");
		}
		return new Content(quantity, u);
	}

	/** A new base unit is one of the fixed list marked as a base unit (decision 5). */
	public static String requireBaseUnitCode(String code) {
		return UnitCode.of(code).filter(UnitCode::isBase).map(Enum::name)
				.orElseThrow(() -> ErpException.invalid("Choose the base unit from the list: " + listed(true)));
	}

	/** A new pack is one of the fixed list marked as a pack (decision 5). */
	public static String requirePackCode(String code) {
		return UnitCode.of(code).filter(UnitCode::isPack).map(Enum::name)
				.orElseThrow(() -> ErpException.invalid("Choose the pack from the list: " + listed(false)));
	}

	private static String listed(boolean base) {
		return java.util.Arrays.stream(UnitCode.values()).filter(u -> base ? u.isBase() && u != UnitCode.UNIT : u.isPack())
				.map(Enum::name).collect(Collectors.joining(", "));
	}

	/**
	 * A new name converts nothing: 20 strips would become 20 tablets (ADR 0051). Stock held now, any stock
	 * movement (a later return comes back in the old unit) and a draft bill (its quantities are in the old unit)
	 * all need the person to confirm that one old unit is one new unit.
	 */
	private void requireRenameIsSafe(Integer businessId, ProductProfile p, String unit) {
		long held = stock.stream().mapToLong(s -> s.held(businessId, p.getStoreId(), p.getProductId())).sum();
		if (held != 0) {
			throw ErpException.conflict("BASE_UNIT_HAS_STOCK", held + " " + p.getBaseUnit()
					+ " are in stock and would become " + held + " " + unit);
		}
		boolean moved = stock.stream().anyMatch(s -> s.moved(businessId, p.getStoreId(), p.getProductId()));
		boolean drafted = drafts.stream().anyMatch(d -> d.inOpenDraft(businessId, p.getProductId()));
		if (moved || drafted) {
			throw ErpException.conflict("BASE_UNIT_HAS_HISTORY", (moved ? "Stock of this product has already moved in "
					: "A draft purchase bill counts this product in ") + p.getBaseUnit() + ". Confirm only if one "
					+ p.getBaseUnit() + " is one " + unit + "; otherwise add the product again");
		}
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

	/**
	 * The base unit and packs of several products in two queries, for lists that show quantities with their unit
	 * (units plan, phase 3). Products of another business get {@link ProductUnits#NONE}.
	 */
	@Transactional(readOnly = true)
	public Map<Long, ProductUnits> unitsOf(Integer businessId, Collection<Long> productIds) {
		List<Long> ids = productIds.stream().filter(java.util.Objects::nonNull).distinct().toList();
		if (ids.isEmpty()) {
			return Map.of();
		}
		Map<Long, String> base = profiles.findByBusinessIdAndProductIdIn(businessId, ids).stream()
				.collect(Collectors.toMap(ProductProfile::getProductId, ProductProfile::getBaseUnit));
		Map<Long, List<ProductUnit>> packs = packs(businessId, ids);
		Map<Long, ProductUnits> out = new java.util.HashMap<>();
		for (Long id : ids) {
			out.put(id, new ProductUnits(base.getOrDefault(id, "UNIT"), packs.getOrDefault(id, List.of()).stream()
					.filter(u -> u.getFactor() > 1).map(u -> new ProductUnits.Pack(u.getUnitCode(), u.getFactor())).toList()));
		}
		return out;
	}

	/** The pack units of several products at once, smallest first; a product with none is not in the map. */
	@Transactional(readOnly = true)
	public Map<Long, List<ProductUnit>> packs(Integer businessId, Collection<Long> productIds) {
		return productIds.isEmpty() ? Map.of()
				: units.findByBusinessIdAndProductIdInOrderByFactorAsc(businessId, productIds).stream()
						.collect(Collectors.groupingBy(ProductUnit::getProductId));
	}

	/** Adds a pack with no shop price; refused when it changes what one online unit is. */
	@Transactional
	public ProductUnit addUnit(Integer businessId, Long productId, String code, int factor, String barcode,
			boolean sellable) {
		return addUnit(businessId, productId, code, factor, barcode, sellable, null);
	}

	/**
	 * Adds a pack. When it changes what one online unit is (ADR 0051), the shop price would silently be for
	 * another quantity, so the request must carry {@code shopPrice}, the price of one new online unit: otherwise
	 * 409 {@code ONLINE_UNIT_CHANGES} with the old and new unit.
	 */
	@Transactional
	public ProductUnit addUnit(Integer businessId, Long productId, String code, int factor, String barcode,
			boolean sellable, BigDecimal shopPrice) {
		ProductInfo info = product(businessId, productId);
		if (code == null || !code.trim().toUpperCase().matches("[A-Z0-9_]{1,20}")) {
			throw ErpException.invalid("Unit code must be 1 to 20 letters, digits or _");
		}
		if (factor < 1) {
			throw ErpException.invalid("A unit holds at least one base unit");
		}
		String unitCode = code.trim().toUpperCase();
		List<ProductUnit> existing = units.findByBusinessIdAndProductIdOrderByFactorAsc(businessId, productId);
		if (existing.stream().anyMatch(u -> u.getUnitCode().equals(unitCode))) {
			throw ErpException.conflict("DUPLICATE", "This unit exists for the product");
		}
		// only the factor-1 row that holds the product's own barcode may carry the base unit's name (rule 5)
		if (unitCode.equals(info.baseUnit()) && factor > 1) {
			throw ErpException.conflict("UNIT_CLASH", unitCode + " is the base unit, so a pack cannot have that name");
		}
		if (factor == 1 && !unitCode.equals(info.baseUnit())) {
			throw ErpException.invalid("A unit holding one " + info.baseUnit() + " is the base unit itself: name it "
					+ info.baseUnit());
		}
		if (factor > 1) {
			requirePackCode(unitCode);
		}
		String code40 = barcode == null || barcode.isBlank() ? null : barcode.trim();
		if (code40 != null && code40.length() > BARCODE_LENGTH) {
			throw ErpException.invalid("A barcode is up to " + BARCODE_LENGTH + " characters");
		}
		if (code40 != null && units.findByBusinessIdAndBarcode(businessId, code40).isPresent()) {
			throw ErpException.conflict("DUPLICATE", "Another pack already has this barcode");
		}
		ProductUnit u = new ProductUnit();
		u.setBusinessId(businessId);
		u.setProductId(productId);
		u.setUnitCode(unitCode);
		u.setFactor(factor);
		u.setBarcode(code40);
		u.setSellable(sellable);
		List<ProductUnit> after = new java.util.ArrayList<>(existing);
		after.add(u);
		BigDecimal price = requireShopPriceWhenOnlineUnitChanges(info, existing, after, shopPrice);
		u = units.save(u);
		units.flush();
		audit.record("ProductUnit", u.getId(), "CREATE", null, Map.of("unit", unitCode, "factor", factor));
		saveShopPrice(businessId, info, price);
		stock.forEach(s -> s.unitsChanged(businessId, info.storeId(), productId));
		return u;
	}

	/**
	 * Base units in a pack given as {@code quantity} of another unit of the product, such as a BOX that holds 10
	 * STRIP of 12: 120. {@code unit} is the base unit or one of the product's packs; any other is refused.
	 */
	@Transactional(readOnly = true)
	public int factorOfContents(Integer businessId, Long productId, String unit, Integer quantity) {
		if (quantity == null || quantity < 1) {
			throw ErpException.invalid("Say how many of " + unit + " the pack holds");
		}
		return PackAmounts.baseQuantity(factor(businessId, productId, unit), quantity);
	}

	/**
	 * Changes a pack's barcode (blank removes it) and, when given, whether it is sold. Its factor cannot change:
	 * the pack is removed and added again. A change of what is sold that changes the online unit needs
	 * {@code shopPrice}, as when adding a pack.
	 */
	@Transactional
	public ProductUnit updateUnit(Integer businessId, Long unitId, Integer factor, String barcode, Boolean sellable,
			BigDecimal shopPrice) {
		ProductUnit u = units.findByBusinessIdAndId(businessId, unitId).orElseThrow(() -> ErpException.notFound("Unit"));
		ProductInfo info = product(businessId, u.getProductId());
		if (factor != null && factor != u.getFactor()) {
			throw ErpException.invalid("A pack's size cannot change: remove the pack and add it again");
		}
		String code40 = barcode == null || barcode.isBlank() ? null : barcode.trim();
		if (code40 != null && code40.length() > BARCODE_LENGTH) {
			throw ErpException.invalid("A barcode is up to " + BARCODE_LENGTH + " characters");
		}
		if (code40 != null && units.findByBusinessIdAndBarcode(businessId, code40).filter(x -> !x.getId().equals(unitId))
				.isPresent()) {
			throw ErpException.conflict("DUPLICATE", "Another pack already has this barcode");
		}
		BigDecimal price = null;
		if (sellable != null && sellable != u.isSellable()) {
			List<ProductUnit> existing = units.findByBusinessIdAndProductIdOrderByFactorAsc(businessId, u.getProductId());
			List<ProductUnit> after = existing.stream().map(x -> x.getId().equals(unitId) ? copy(x, sellable) : x).toList();
			price = requireShopPriceWhenOnlineUnitChanges(info, existing, after, shopPrice);
			u.setSellable(sellable);
		}
		String before = u.getBarcode();
		u.setBarcode(code40);
		units.flush();
		Map<String, Object> change = new java.util.LinkedHashMap<>();
		change.put("barcode", code40);
		change.put("sellable", u.isSellable());
		audit.record("ProductUnit", unitId, "UPDATE", before, change);
		saveShopPrice(businessId, info, price);
		stock.forEach(s -> s.unitsChanged(businessId, info.storeId(), u.getProductId()));
		return u;
	}

	private static ProductUnit copy(ProductUnit u, boolean sellable) {
		ProductUnit c = new ProductUnit();
		c.setUnitCode(u.getUnitCode());
		c.setFactor(u.getFactor());
		c.setSellable(sellable);
		return c;
	}

	/** Removes a pack with no shop price; refused when it changes what one online unit is. */
	@Transactional
	public void deleteUnit(Integer businessId, Long unitId) {
		deleteUnit(businessId, unitId, null);
	}

	/** Removes a pack; {@code shopPrice} as for {@link #addUnit(Integer, Long, String, int, String, boolean, BigDecimal)}. */
	@Transactional
	public void deleteUnit(Integer businessId, Long unitId, BigDecimal shopPrice) {
		ProductUnit u = units.findByBusinessIdAndId(businessId, unitId).orElseThrow(() -> ErpException.notFound("Unit"));
		ProductInfo info = product(businessId, u.getProductId());
		List<ProductUnit> existing = units.findByBusinessIdAndProductIdOrderByFactorAsc(businessId, u.getProductId());
		List<ProductUnit> after = existing.stream().filter(x -> !x.getId().equals(unitId)).toList();
		BigDecimal price = requireShopPriceWhenOnlineUnitChanges(info, existing, after, shopPrice);
		units.delete(u);
		units.flush();
		audit.record("ProductUnit", unitId, "DELETE", u.getUnitCode(), null);
		saveShopPrice(businessId, info, price);
		stock.forEach(s -> s.unitsChanged(businessId, info.storeId(), u.getProductId()));
	}

	/** The shop price to save with a change of packs, or null when the online unit stays the same. */
	private static BigDecimal requireShopPriceWhenOnlineUnitChanges(ProductInfo info, List<ProductUnit> before,
			List<ProductUnit> after, BigDecimal shopPrice) {
		OnlineUnit was = OnlineUnit.of(info.baseUnit(), before);
		OnlineUnit becomes = OnlineUnit.of(info.baseUnit(), after);
		if (was.equals(becomes)) {
			return null;
		}
		if (shopPrice == null) {
			Map<String, Object> details = new java.util.LinkedHashMap<>();
			details.put("oldUnit", was.code());
			details.put("oldFactor", was.factor());
			details.put("newUnit", becomes.code());
			details.put("newFactor", becomes.factor());
			details.put("shopPrice", info.price());
			throw ErpException.conflict("ONLINE_UNIT_CHANGES", "The shop sells this product by " + was.label()
					+ " and would sell it by " + becomes.label() + ". Give the shop price of one " + becomes.code(),
					details);
		}
		return requireShopPrice(shopPrice);
	}

	/** A shop price is more than 0, in rupees and paise. */
	public static BigDecimal requireShopPrice(BigDecimal shopPrice) {
		if (shopPrice == null || shopPrice.signum() <= 0 || shopPrice.stripTrailingZeros().scale() > 2) {
			throw ErpException.invalid("Shop price must be more than 0, with at most 2 decimals");
		}
		return shopPrice;
	}

	private void saveShopPrice(Integer businessId, ProductInfo info, BigDecimal price) {
		if (price == null) {
			return;
		}
		ProductCreator make = creator.getIfAvailable();
		if (make == null) {
			throw ErpException.invalid("Shop prices cannot be changed in this installation");
		}
		make.setShopPrice(info.storeId(), info.productId(), price);
		audit.record("Product", info.productId(), "SHOP_PRICE", info.price(), price);
	}

	/** Base units in one {@code unitCode} of the product: 1 for the base unit or no unit; 400 for an unknown one. */
	@Transactional(readOnly = true)
	public int factor(Integer businessId, Long productId, String unitCode) {
		ProductInfo info = product(businessId, productId);
		if (unitCode == null || unitCode.isBlank() || unitCode.trim().equalsIgnoreCase(info.baseUnit())) {
			return 1;
		}
		return units.findByBusinessIdAndProductIdOrderByFactorAsc(businessId, productId).stream()
				.filter(u -> u.getUnitCode().equalsIgnoreCase(unitCode.trim())).findFirst()
				.orElseThrow(() -> ErpException.invalid("Unknown unit " + unitCode)).getFactor();
	}

	/** Base units in {@code quantity} of the given pack unit, for stock coming in; see SaleQuantity for a sale. */
	@Transactional(readOnly = true)
	public int toBaseUnits(Integer businessId, Long productId, String unitCode, int quantity) {
		if (quantity <= 0) {
			throw ErpException.invalid("Quantity must be more than 0");
		}
		return PackAmounts.baseQuantity(factor(businessId, productId, unitCode), quantity);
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
				profile == null ? 0 : profile.getReorderLevel(), r.onlineFactor(), r.onlineUnit(),
				profile == null ? null : profile.getContentQuantity(), profile == null ? null : profile.getContentUnit());
	}

	private static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}
}
