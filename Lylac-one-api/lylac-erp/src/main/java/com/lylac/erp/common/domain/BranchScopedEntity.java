package com.lylac.erp.common.domain;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;

/**
 * An ERP record that belongs to one branch of a business (baseline 4.2). The branch id is the id
 * of the branch's MerchantStore (decision D2), so it is also a store id.
 */
@MappedSuperclass
public abstract class BranchScopedEntity extends BusinessScopedEntity {

	@Column(name = "branch_id", nullable = false, updatable = false)
	private Integer branchId;

	public Integer getBranchId() {
		return branchId;
	}

	public void setBranchId(Integer branchId) {
		if (this.branchId != null && !this.branchId.equals(branchId)) {
			throw new IllegalStateException("The branch of an ERP record never changes");
		}
		this.branchId = branchId;
	}
}
