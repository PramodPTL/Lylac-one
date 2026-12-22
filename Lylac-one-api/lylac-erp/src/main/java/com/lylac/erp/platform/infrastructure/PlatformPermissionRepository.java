package com.lylac.erp.platform.infrastructure;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.platform.domain.PlatformPermissionGrant;

public interface PlatformPermissionRepository extends JpaRepository<PlatformPermissionGrant, Long> {

	List<PlatformPermissionGrant> findByUserId(Long userId);

	List<PlatformPermissionGrant> findAllByOrderByUserIdAscPermissionAsc();

	Optional<PlatformPermissionGrant> findByUserIdAndPermission(Long userId, String permission);
}
