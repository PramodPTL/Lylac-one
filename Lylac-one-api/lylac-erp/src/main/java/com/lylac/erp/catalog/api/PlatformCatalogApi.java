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
import com.lylac.erp.catalog.domain.GlobalProduct;
import com.lylac.erp.common.security.PlatformEndpoint;
import com.lylac.erp.common.web.ErpWebConfiguration;

/** Platform admins curate the global product master (D5). Pharmacy users get 404 here. */
@RestController
@RequestMapping(ErpWebConfiguration.BASE + "/platform/products")
@PlatformEndpoint
public class PlatformCatalogApi {

	private final CatalogService catalog;

	public PlatformCatalogApi(CatalogService catalog) {
		this.catalog = catalog;
	}

	@GetMapping
	public List<GlobalProduct> list(@RequestParam(required = false) String q) {
		return catalog.searchGlobal(q);
	}

	@PostMapping
	public GlobalProduct create(@RequestBody GlobalProduct product) {
		return catalog.saveGlobal(null, product);
	}

	@PutMapping("/{id}")
	public GlobalProduct update(@PathVariable Long id, @RequestBody GlobalProduct product) {
		return catalog.saveGlobal(id, product);
	}

	/** Seeds the master from one business's unlinked products and links them (D5). */
	@PostMapping("/seed/{businessId}")
	public Map<String, Integer> seed(@PathVariable Integer businessId) {
		return Map.of("linked", catalog.seedFrom(businessId));
	}
}
