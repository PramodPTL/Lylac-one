package com.lylac.erp.organisation.api;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.lylac.erp.access.domain.ErpPermissions;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.common.security.RequiresErpPermission;
import com.lylac.erp.common.web.ErpWebConfiguration;
import com.lylac.erp.organisation.api.ErpContextApi.BranchView;
import com.lylac.erp.organisation.application.OrganisationService;

/** Branches of the business (plan V1.2). New branches are child stores created in store management. */
@RestController
@RequestMapping(ErpWebConfiguration.BASE + "/branches")
public class BranchApi {

	private final OrganisationService organisation;

	public BranchApi(OrganisationService organisation) {
		this.organisation = organisation;
	}

	public record BranchChange(String name, String stateCode, Integer reservationTimeoutHours, Boolean active) {
	}

	@GetMapping
	public List<BranchView> list() {
		ErpContext c = ErpContextHolder.current();
		return organisation.branches(c.businessId()).stream()
				.filter(b -> c.owner() || c.branchIds().contains(b.getStoreId())).map(BranchView::of).toList();
	}

	@PostMapping("/sync")
	@RequiresErpPermission(ErpPermissions.BRANCHES_MANAGE)
	public List<BranchView> sync() {
		return organisation.syncBranches(ErpContextHolder.current().businessId()).stream().map(BranchView::of).toList();
	}

	@PutMapping("/{branchId}")
	@RequiresErpPermission(ErpPermissions.BRANCHES_MANAGE)
	public BranchView update(@PathVariable Integer branchId, @RequestBody BranchChange change) {
		ErpContext c = ErpContextHolder.current();
		if (!c.canActIn(branchId)) {
			throw ErpException.notFound("Branch");
		}
		return BranchView.of(organisation.updateBranch(c.businessId(), branchId, change.name(), change.stateCode(),
				change.reservationTimeoutHours(), change.active()));
	}
}
