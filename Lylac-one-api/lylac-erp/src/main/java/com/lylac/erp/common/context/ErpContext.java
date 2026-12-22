package com.lylac.erp.common.context;

import java.util.Set;

/**
 * Who is acting in the ERP and where (plan V1.3). Always derived from the authenticated admin user
 * and their branch assignments, never from ids sent by a client (baseline 4.4).
 *
 * @param businessId id of the business (top-level MerchantStore); {@link #PLATFORM_BUSINESS} for the platform
 * @param branchId id of the branch (MerchantStore) the request acts in; null for platform and system contexts
 * @param owner the business owner, who holds every permission on every branch
 * @param branchIds every branch of the business this user may act in
 */
public record ErpContext(Long userId, String userName, Integer businessId, Integer branchId, String branchCode,
		boolean owner, boolean platform, boolean system, Set<String> permissions, Set<Integer> branchIds) {

	/** Business id used by the platform book (phase 11); no MerchantStore has id 0. */
	public static final int PLATFORM_BUSINESS = 0;

	public boolean has(String permission) {
		return system || owner || permissions.contains(permission);
	}

	public boolean canActIn(Integer branch) {
		return system || branchIds.contains(branch);
	}

	/** Context used by background jobs and by v1 code paths (online orders) for one business and branch. */
	public static ErpContext system(Integer businessId, Integer branchId) {
		return new ErpContext(null, "system", businessId, branchId, null, false, false, true, Set.of(),
				branchId == null ? Set.of() : Set.of(branchId));
	}
}
