package com.lylac.erp.catalog.api;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.lylac.erp.catalog.application.CatalogService;
import com.lylac.erp.catalog.application.MedicineListService;
import com.lylac.erp.common.security.PlatformEndpoint;
import com.lylac.erp.common.web.ErpPaging;
import com.lylac.erp.common.web.ErpWebConfiguration;
import com.lylac.erp.platform.application.PlatformAccess;
import com.lylac.erp.platform.application.PlatformPermissions;

import jakarta.servlet.http.HttpServletResponse;

/**
 * Lylac-One's shared medicine list (D5, docs/v2/medicine-list-plan.md). Every platform user reads it; writing takes
 * {@code platform.products.manage}. Pharmacy users get 404 here and read the list under {@code /catalog/global}.
 */
@RestController
@RequestMapping(ErpWebConfiguration.BASE + "/platform/products")
@PlatformEndpoint
public class PlatformCatalogApi {

	private final CatalogService catalog;
	private final MedicineListService medicines;
	private final PlatformAccess access;

	public PlatformCatalogApi(CatalogService catalog, MedicineListService medicines, PlatformAccess access) {
		this.catalog = catalog;
		this.medicines = medicines;
		this.access = access;
	}

	/** Many medicines at once; with {@code check} nothing is saved and the answer says what would happen. */
	public record Load(List<MedicineListService.Change> medicines, Boolean check) {
	}

	/** One page (50 by default), by name; the total is in X-Total-Count (ADR 0050). */
	@GetMapping
	public List<MedicineListService.View> list(@RequestParam(required = false) String q,
			@RequestParam(required = false) String status, @RequestParam(required = false) Integer page,
			@RequestParam(required = false) Integer count, @RequestParam(required = false) Integer size,
			@RequestParam(required = false) String sort, @RequestParam(required = false) String direction,
			HttpServletResponse response) {
		return ErpPaging.respond(medicines.page(q, status, ErpPaging.Request.of(page, count, size, sort, direction)),
				response);
	}

	@PostMapping
	public MedicineListService.View create(@RequestBody MedicineListService.Change medicine) {
		access.require(PlatformPermissions.PRODUCTS_MANAGE);
		return medicines.save(null, medicine);
	}

	@PutMapping("/{id}")
	public MedicineListService.View update(@PathVariable Long id, @RequestBody MedicineListService.Change medicine) {
		access.require(PlatformPermissions.PRODUCTS_MANAGE);
		return medicines.save(id, medicine);
	}

	@PostMapping("/load")
	public List<MedicineListService.Loaded> load(@RequestBody Load load) {
		access.require(PlatformPermissions.PRODUCTS_MANAGE);
		return medicines.load(load.medicines(), Boolean.TRUE.equals(load.check()));
	}

	/** Seeds the master from one business's unlinked products and links them (D5). */
	@PostMapping("/seed/{businessId}")
	public Map<String, Integer> seed(@PathVariable Integer businessId) {
		access.require(PlatformPermissions.PRODUCTS_MANAGE);
		return Map.of("linked", catalog.seedFrom(businessId));
	}
}
