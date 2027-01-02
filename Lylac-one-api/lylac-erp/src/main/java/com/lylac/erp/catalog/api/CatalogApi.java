package com.lylac.erp.catalog.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.lylac.erp.access.domain.ErpPermissions;
import com.lylac.erp.catalog.application.CatalogService;
import com.lylac.erp.catalog.application.MedicineListService;
import com.lylac.erp.catalog.application.NewProductService;
import com.lylac.erp.catalog.application.ProductChoice;
import com.lylac.erp.catalog.application.ProductInfo;
import com.lylac.erp.catalog.domain.ProductUnit;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.common.security.RequiresErpPermission;
import com.lylac.erp.common.security.RequiresFeature;
import com.lylac.erp.common.web.ErpWebConfiguration;
import com.lylac.erp.entitlement.domain.ErpFeatures;

/** Store products as the ERP sees them, global master search and pack units (plan V2.1 to V2.3). */
@RestController
@RequestMapping(ErpWebConfiguration.BASE + "/catalog")
@RequiresFeature(ErpFeatures.INVENTORY)
@RequiresErpPermission(ErpPermissions.INVENTORY_VIEW)
public class CatalogApi {

	private static final int CHOICES = 20;

	private final CatalogService catalog;
	private final NewProductService newProducts;
	private final MedicineListService medicines;

	public CatalogApi(CatalogService catalog, NewProductService newProducts, MedicineListService medicines) {
		this.medicines = medicines;
		this.catalog = catalog;
		this.newProducts = newProducts;
	}

	/**
	 * {@code stockCountUnchanged} confirms that the stock was already counted in the new base unit. A blank
	 * {@code contentUnit} clears the content.
	 */
	public record ProfileChange(String baseUnit, Boolean looseSaleAllowed, Integer reorderLevel,
			Boolean stockCountUnchanged, BigDecimal contentQuantity, String contentUnit) {
	}

	/**
	 * A pack is given by {@code factor} (base units in it) or by {@code contains}, such as 10 STRIP for a box.
	 * {@code shopPrice}: the price of one online unit, needed when the new pack changes it (ADR 0051).
	 */
	public record UnitRequest(String unitCode, Integer factor, Contains contains, String barcode, Boolean sellable,
			BigDecimal shopPrice) {
	}

	/** What a pack holds: {@code quantity} of {@code unit}, the base unit or another pack. */
	public record Contains(String unit, Integer quantity) {
	}

	/** A pack's size cannot change; {@code barcode} replaces the old one (blank removes it). */
	public record UnitChange(Integer factor, String barcode, Boolean sellable, BigDecimal shopPrice) {
	}

	/** One name of the fixed unit list, what it may be, and its GST unit code (to be confirmed by a CA). */
	public record UnitCodeView(String code, boolean base, boolean pack, String gstCode, boolean gstCodeConfirmed) {
	}

	public record UnitView(Long id, String unitCode, int factor, String barcode, boolean sellable) {
		static UnitView of(ProductUnit u) {
			return new UnitView(u.getId(), u.getUnitCode(), u.getFactor(), u.getBarcode(), u.isSellable());
		}
	}

	@GetMapping("/products")
	public List<ProductInfo> products(@RequestParam(required = false) String q,
			@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer count,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) String sort,
			@RequestParam(required = false) String direction, jakarta.servlet.http.HttpServletResponse response) {
		ErpContext c = ErpContextHolder.current();
		// Lylac-One (ADR 0050): pages of 100 by default (the first 100 were all there was), total in X-Total-Count
		return com.lylac.erp.common.web.ErpPaging.respond(catalog.page(c.businessId(), List.of(c.branchId()), q,
				com.lylac.erp.common.web.ErpPaging.Request.of(page, count, size, sort, direction), 100), response);
	}

	/** The best matches for a search box, with pack, strength and maker where known. */
	@GetMapping("/products/choices")
	public List<ProductChoice> choices(@RequestParam(required = false) String q) {
		ErpContext c = ErpContextHolder.current();
		return catalog.choices(c.businessId(), c.branchId(), q, CHOICES);
	}

	/** Products a new one may repeat, so the form can warn before it is added. */
	@GetMapping("/products/similar")
	@RequiresErpPermission(ErpPermissions.PRODUCTS_MANAGE)
	public List<ProductChoice> similar(@RequestParam(required = false) String name,
			@RequestParam(required = false) String barcode) {
		return newProducts.similar(name, barcode);
	}

	/** Adds a product to the branch. It is not on the online store until the pharmacy publishes it. */
	@PostMapping("/products")
	@RequiresErpPermission(ErpPermissions.PRODUCTS_MANAGE)
	public ProductInfo add(@RequestBody NewProductService.Request product) {
		return newProducts.create(product);
	}

	/** Medicines of the shared list, each with the branch's price. */
	public record FromList(List<NewProductService.Pick> medicines) {
	}

	/** Adds products made from Lylac-One's medicine list, already linked to it. Not on the online store until published. */
	@PostMapping("/products/from-list")
	@RequiresErpPermission(ErpPermissions.PRODUCTS_MANAGE)
	public List<ProductInfo> addFromList(@RequestBody FromList chosen) {
		return newProducts.addFromList(chosen.medicines());
	}

	@GetMapping("/products/{id}")
	public ProductInfo product(@PathVariable Long id) {
		return catalog.product(ErpContextHolder.current().businessId(), id);
	}

	@PutMapping("/products/{id}/profile")
	@RequiresErpPermission(ErpPermissions.PRODUCTS_MANAGE)
	public ProductInfo profile(@PathVariable Long id, @RequestBody ProfileChange change) {
		return catalog.updateProfile(ErpContextHolder.current().businessId(), id, change.baseUnit(),
				change.looseSaleAllowed(), change.reorderLevel(), change.contentQuantity(), change.contentUnit(),
				Boolean.TRUE.equals(change.stockCountUnchanged()));
	}

	@PutMapping("/products/{id}/link")
	@RequiresErpPermission(ErpPermissions.PRODUCTS_MANAGE)
	public ProductInfo link(@PathVariable Long id, @RequestBody Map<String, Long> body) {
		return catalog.link(ErpContextHolder.current().businessId(), id, body.get("globalProductId"));
	}

	/** Lylac-One's medicine list, with the branch's own product beside each medicine it already has. */
	@GetMapping("/global")
	public List<MedicineListService.View> global(@RequestParam(required = false) String q) {
		ErpContext c = ErpContextHolder.current();
		return medicines.search(c.businessId(), c.branchId(), q);
	}

	@GetMapping("/products/{id}/units")
	public List<UnitView> units(@PathVariable Long id) {
		return catalog.units(ErpContextHolder.current().businessId(), id).stream().map(UnitView::of).toList();
	}

	@PostMapping("/products/{id}/units")
	@RequiresErpPermission(ErpPermissions.PRODUCTS_MANAGE)
	public UnitView addUnit(@PathVariable Long id, @RequestBody UnitRequest r) {
		Integer business = ErpContextHolder.current().businessId();
		if (r.contains() != null && r.factor() != null) {
			throw ErpException.invalid("Give the pack's size or what it holds, not both");
		}
		int factor = r.contains() != null
				? catalog.factorOfContents(business, id, r.contains().unit(), r.contains().quantity())
				: r.factor() == null ? 0 : r.factor();
		return UnitView.of(catalog.addUnit(business, id, r.unitCode(), factor, r.barcode(),
				r.sellable() == null || r.sellable(), r.shopPrice()));
	}

	@PutMapping("/units/{unitId}")
	@RequiresErpPermission(ErpPermissions.PRODUCTS_MANAGE)
	public UnitView updateUnit(@PathVariable Long unitId, @RequestBody UnitChange r) {
		return UnitView.of(catalog.updateUnit(ErpContextHolder.current().businessId(), unitId, r.factor(), r.barcode(),
				r.sellable(), r.shopPrice()));
	}

	/** The fixed list of unit names (units plan, decision 5). */
	@GetMapping("/unit-codes")
	public List<UnitCodeView> unitCodes() {
		return java.util.Arrays.stream(com.lylac.erp.catalog.domain.UnitCode.values())
				.map(u -> new UnitCodeView(u.name(), u.isBase(), u.isPack(), u.getGstCode(),
						com.lylac.erp.catalog.domain.UnitCode.GST_CODES_CONFIRMED))
				.toList();
	}

	@DeleteMapping("/units/{unitId}")
	@RequiresErpPermission(ErpPermissions.PRODUCTS_MANAGE)
	public void deleteUnit(@PathVariable Long unitId,
			@org.springframework.web.bind.annotation.RequestParam(required = false) BigDecimal shopPrice) {
		catalog.deleteUnit(ErpContextHolder.current().businessId(), unitId, shopPrice);
	}
}
