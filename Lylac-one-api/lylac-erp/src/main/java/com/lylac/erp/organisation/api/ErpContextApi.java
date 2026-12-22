package com.lylac.erp.organisation.api;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.lylac.erp.access.domain.ErpPermissions;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.common.security.AllowBeforeActivation;
import com.lylac.erp.common.web.ErpWebConfiguration;
import com.lylac.erp.entitlement.application.EntitlementService;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.Branch;
import com.lylac.erp.organisation.domain.BusinessSettings;

/** Who am I in the ERP, and ERP activation (plan V1.3, V1.11). */
@RestController
@RequestMapping(ErpWebConfiguration.BASE)
@AllowBeforeActivation
public class ErpContextApi {

	private final OrganisationService organisation;
	private final EntitlementService entitlements;

	public ErpContextApi(OrganisationService organisation, EntitlementService entitlements) {
		this.organisation = organisation;
		this.entitlements = entitlements;
	}

	public record BranchView(Integer id, String code, String name, boolean head, boolean active, String stateCode,
			int reservationTimeoutHours) {
		static BranchView of(Branch b) {
			return new BranchView(b.getStoreId(), b.getCode(), b.getName(), b.isHead(), b.isActive(), b.getStateCode(),
					b.getReservationTimeoutHours());
		}
	}

	public record ContextView(Integer businessId, String businessName, boolean activated, boolean owner,
			Integer branchId, String branchCode, List<BranchView> branches, Set<String> permissions,
			Set<String> features, boolean erpInventoryActive) {
	}

	@GetMapping("/context")
	public ContextView context() {
		ErpContext c = ErpContextHolder.current();
		BusinessSettings settings = organisation.settings(c.businessId()).orElse(null);
		List<BranchView> branches = settings == null ? List.of()
				: organisation.branches(c.businessId()).stream().filter(b -> c.branchIds().contains(b.getStoreId()))
						.map(BranchView::of).toList();
		Set<String> permissions = c.owner() ? new TreeSet<>(ErpPermissions.CATALOGUE.keySet())
				: new TreeSet<>(c.permissions());
		return new ContextView(c.businessId(), settings == null ? null : settings.getLegalName(), settings != null,
				c.owner(), c.branchId(), c.branchCode(), branches, permissions,
				settings == null ? Set.of() : new TreeSet<>(entitlements.features(c.businessId())),
				settings != null && settings.isErpInventoryActive());
	}

	@PostMapping("/activation")
	public Map<String, Object> activate() {
		ErpContext c = ErpContextHolder.current();
		if (!c.owner()) {
			throw ErpException.forbidden("Only the business owner can activate the ERP");
		}
		BusinessSettings s = organisation.activate(c.businessId());
		return Map.of("businessId", c.businessId(), "legalName", s.getLegalName(), "activated", true);
	}
}
