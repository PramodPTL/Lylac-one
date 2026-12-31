package com.salesmanager.shop.store.api.v1.storefront;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.salesmanager.shop.model.storefront.lead.PersistablePharmacyLead;
import com.salesmanager.shop.model.storefront.lead.PharmacyLeadUpdate;
import com.salesmanager.shop.model.storefront.lead.ReadablePharmacyLead;
import com.salesmanager.shop.model.storefront.lead.ReadablePharmacyLeadList;
import com.salesmanager.shop.store.facade.storefront.PharmacyLeadFacade;

import io.swagger.v3.oas.annotations.Operation;

/**
 * Demo requests from pharmacies (brand site plan, module 3.1). Sending one is public and limited per
 * address (PublicWriteThrottle); reading and changing them is SUPERADMIN only, because
 * PrivateWriteRoles guards reads and writes under /private/platform.
 */
@RestController
@RequestMapping("/api/v1")
public class PharmacyLeadApi {

	private final PharmacyLeadFacade leads;

	public PharmacyLeadApi(PharmacyLeadFacade leads) {
		this.leads = leads;
	}

	@PostMapping("/leads")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Ask for a demo; the answer never says more than that it was received")
	public Map<String, Boolean> create(@RequestBody PersistablePharmacyLead body) {
		leads.create(body);
		return Map.of("received", true);
	}

	@GetMapping("/private/platform/leads")
	@Operation(summary = "Demo requests, newest first, optionally of one status")
	public ReadablePharmacyLeadList list(@RequestParam(required = false) String status,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int count) {
		return leads.list(status, page, count);
	}

	@PatchMapping("/private/platform/leads/{id}")
	@Operation(summary = "Change a demo request's status or note")
	public ReadablePharmacyLead update(@PathVariable Long id, @RequestBody PharmacyLeadUpdate body) {
		return leads.update(id, body);
	}
}
