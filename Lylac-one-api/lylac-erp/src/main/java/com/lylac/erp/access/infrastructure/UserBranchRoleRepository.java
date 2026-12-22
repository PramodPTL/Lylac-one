package com.lylac.erp.access.infrastructure;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.access.domain.UserBranchRole;

public interface UserBranchRoleRepository extends JpaRepository<UserBranchRole, Long> {

	List<UserBranchRole> findByBusinessIdAndUserIdAndActiveTrue(Integer businessId, Long userId);

	List<UserBranchRole> findByBusinessIdOrderByUserIdAscBranchIdAsc(Integer businessId);

	Optional<UserBranchRole> findByBusinessIdAndId(Integer businessId, Long id);

	Optional<UserBranchRole> findByBusinessIdAndUserIdAndBranchIdAndRoleId(Integer businessId, Long userId,
			Integer branchId, Long roleId);

	long countByBusinessIdAndRoleIdAndActiveTrue(Integer businessId, Long roleId);
}
