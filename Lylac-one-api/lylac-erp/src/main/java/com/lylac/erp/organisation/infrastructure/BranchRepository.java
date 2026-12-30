package com.lylac.erp.organisation.infrastructure;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.common.tenant.PlatformQuery;
import com.lylac.erp.organisation.domain.Branch;

public interface BranchRepository extends JpaRepository<Branch, Long> {

	List<Branch> findByBusinessIdOrderByHeadDescCodeAsc(Integer businessId);

	Optional<Branch> findByBusinessIdAndStoreId(Integer businessId, Integer storeId);

	/** Platform-level lookup used to route an online order to its branch's business. */
	@PlatformQuery("route an online order or a user's store to its business")
	Optional<Branch> findByStoreId(Integer storeId);

	boolean existsByBusinessIdAndCode(Integer businessId, String code);

	boolean existsByBusinessIdAndShortCode(Integer businessId, String shortCode);
}
