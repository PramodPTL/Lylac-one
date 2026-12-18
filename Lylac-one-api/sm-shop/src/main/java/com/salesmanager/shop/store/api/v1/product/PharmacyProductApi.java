package com.salesmanager.shop.store.api.v1.product;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.shop.constants.Constants;
import com.salesmanager.shop.model.catalog.product.pharmacy.PersistablePharmacyProduct;
import com.salesmanager.shop.model.catalog.product.pharmacy.ReadablePharmacyProduct;
import com.salesmanager.shop.store.controller.pharmacy.PharmacyProductFacade;
import com.salesmanager.shop.utils.AuthorizationUtils;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * A product's pharmacy details (ADR 0021): prescription needed, drug schedule, composition, HSN
 * code and GST rate. Admins of the product's store read and save them; product reads carry them
 * as {@code pharmacy}. Prescription upload and checking are not part of this.
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Pharmacy product details (ADR 0021)")
public class PharmacyProductApi {

	private static final List<String> GROUPS = Stream.of(Constants.GROUP_SUPERADMIN, Constants.GROUP_ADMIN,
			Constants.GROUP_ADMIN_CATALOGUE, Constants.GROUP_ADMIN_RETAILER).collect(Collectors.toList());

	private final PharmacyProductFacade pharmacyProductFacade;
	private final AuthorizationUtils authorizationUtils;

	public PharmacyProductApi(PharmacyProductFacade pharmacyProductFacade, AuthorizationUtils authorizationUtils) {
		this.pharmacyProductFacade = pharmacyProductFacade;
		this.authorizationUtils = authorizationUtils;
	}

	@GetMapping(value = "/private/product/{id}/pharmacy", produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "A product's pharmacy details; empty details when none are saved")
	@Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT"))
	public ReadablePharmacyProduct get(@PathVariable Long id, @Parameter(hidden = true) MerchantStore merchantStore) {
		authorize(merchantStore);
		return pharmacyProductFacade.get(merchantStore, id);
	}

	@PutMapping(value = "/private/product/{id}/pharmacy", consumes = MediaType.APPLICATION_JSON_VALUE,
			produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Save a product's pharmacy details, replacing any it had")
	@Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT"))
	public ReadablePharmacyProduct save(@PathVariable Long id, @RequestBody PersistablePharmacyProduct details,
			@Parameter(hidden = true) MerchantStore merchantStore) {
		authorize(merchantStore);
		return pharmacyProductFacade.save(merchantStore, id, details);
	}

	@GetMapping(value = "/private/pharmacy/schedules", produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "The drug schedule codes a product may carry (provisional)")
	@Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT"))
	public List<String> schedules(@Parameter(hidden = true) MerchantStore merchantStore) {
		authorize(merchantStore);
		return pharmacyProductFacade.schedules();
	}

	private void authorize(MerchantStore store) {
		String user = authorizationUtils.authenticatedUser();
		authorizationUtils.authorizeUser(user, GROUPS, store);
	}
}
