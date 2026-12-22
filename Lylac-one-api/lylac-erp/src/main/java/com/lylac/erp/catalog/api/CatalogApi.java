package com.lylac.erp.catalog.api;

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
import com.lylac.erp.catalog.application.ProductInfo;
import com.lylac.erp.catalog.domain.GlobalProduct;
import com.lylac.erp.catalog.domain.ProductUnit;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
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

	private final CatalogService catalog;

	public CatalogApi(CatalogService catalog) {
		this.catalog = catalog;
	}

	public record ProfileChange(String baseUnit, Boolean looseSaleAllowed, Integer reorderLevel) {
	}

	public record UnitRequest(String unitCode, int factor, String barcode, Boolean sellable) {
	}

	public record UnitView(Long id, String unitCode, int factor, String barcode, boolean sellable) {
		static UnitView of(ProductUnit u) {
			return new UnitView(u.getId(), u.getUnitCode(), u.getFactor(), u.getBarcode(), u.isSellable());
		}
	}

	@GetMapping("/products")
	public List<ProductInfo> products(@RequestParam(required = false) String q) {
		ErpContext c = ErpContextHolder.current();
		return catalog.search(c.businessId(), List.of(c.branchId()), q, 100);
	}

	@GetMapping("/products/{id}")
	public ProductInfo product(@PathVariable Long id) {
		return catalog.product(ErpContextHolder.current().businessId(), id);
	}

	@PutMapping("/products/{id}/profile")
	@RequiresErpPermission(ErpPermissions.PRODUCTS_MANAGE)
	public ProductInfo profile(@PathVariable Long id, @RequestBody ProfileChange change) {
		return catalog.updateProfile(ErpContextHolder.current().businessId(), id, change.baseUnit(),
				change.looseSaleAllowed(), change.reorderLevel());
	}

	@PutMapping("/products/{id}/link")
	@RequiresErpPermission(ErpPermissions.PRODUCTS_MANAGE)
	public ProductInfo link(@PathVariable Long id, @RequestBody Map<String, Long> body) {
		return catalog.link(ErpContextHolder.current().businessId(), id, body.get("globalProductId"));
	}

	@GetMapping("/global")
	public List<GlobalProduct> global(@RequestParam(required = false) String q) {
		return catalog.searchGlobal(q);
	}

	@GetMapping("/products/{id}/units")
	public List<UnitView> units(@PathVariable Long id) {
		return catalog.units(ErpContextHolder.current().businessId(), id).stream().map(UnitView::of).toList();
	}

	@PostMapping("/products/{id}/units")
	@RequiresErpPermission(ErpPermissions.PRODUCTS_MANAGE)
	public UnitView addUnit(@PathVariable Long id, @RequestBody UnitRequest r) {
		return UnitView.of(catalog.addUnit(ErpContextHolder.current().businessId(), id, r.unitCode(), r.factor(),
				r.barcode(), r.sellable() == null || r.sellable()));
	}

	@DeleteMapping("/units/{unitId}")
	@RequiresErpPermission(ErpPermissions.PRODUCTS_MANAGE)
	public void deleteUnit(@PathVariable Long unitId) {
		catalog.deleteUnit(ErpContextHolder.current().businessId(), unitId);
	}
}
