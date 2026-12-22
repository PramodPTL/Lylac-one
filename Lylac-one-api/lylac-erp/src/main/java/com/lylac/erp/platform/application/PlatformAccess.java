package com.lylac.erp.platform.application;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.platform.domain.PlatformPermissionGrant;
import com.lylac.erp.platform.infrastructure.PlatformPermissionRepository;
import com.lylac.erp.platform.infrastructure.PlatformQueries;

/**
 * Who may do what on the platform side (plan V11.3). Platform users are SUPERADMIN users. The first
 * of them, the installation's own admin, holds every platform permission so the platform can be run
 * from day one; every other platform user holds only what is given to them. Giving and taking is audited.
 */
@Service
public class PlatformAccess {

	public record PlatformUser(Long userId, String userName, boolean active, boolean firstAdmin, Set<String> permissions) {
	}

	private final PlatformPermissionRepository grants;
	private final PlatformQueries queries;
	private final AuditService audit;

	public PlatformAccess(PlatformPermissionRepository grants, PlatformQueries queries, AuditService audit) {
		this.grants = grants;
		this.queries = queries;
		this.audit = audit;
	}

	@Transactional(readOnly = true)
	public Set<String> permissions(ErpContext c) {
		if (!c.platform() || c.userId() == null) {
			return Set.of();
		}
		if (c.userId().equals(queries.firstPlatformUser())) {
			return new TreeSet<>(PlatformPermissions.CATALOGUE.keySet());
		}
		Set<String> held = new TreeSet<>();
		grants.findByUserId(c.userId()).forEach(g -> held.add(g.getPermission()));
		return held;
	}

	public void require(String permission) {
		if (!permissions(ErpContextHolder.current()).contains(permission)) {
			throw ErpException.forbidden("Missing platform permission " + permission);
		}
	}

	@Transactional(readOnly = true)
	public List<PlatformUser> users() {
		require(PlatformPermissions.PERMISSIONS_MANAGE);
		Long first = queries.firstPlatformUser();
		Map<Long, Set<String>> held = new LinkedHashMap<>();
		grants.findAllByOrderByUserIdAscPermissionAsc().forEach(g ->
				held.computeIfAbsent(g.getUserId(), k -> new TreeSet<>()).add(g.getPermission()));
		List<PlatformUser> out = new ArrayList<>();
		for (Map<String, Object> r : queries.platformUsers()) {
			Long id = ((Number) r.get("user_id")).longValue();
			boolean isFirst = id.equals(first);
			out.add(new PlatformUser(id, (String) r.get("admin_name"), Boolean.TRUE.equals(r.get("active")), isFirst,
					isFirst ? new TreeSet<>(PlatformPermissions.CATALOGUE.keySet()) : held.getOrDefault(id, Set.of())));
		}
		return out;
	}

	@Transactional
	public void grant(Long userId, String permission, boolean give) {
		ErpContext c = ErpContextHolder.current();
		require(PlatformPermissions.PERMISSIONS_MANAGE);
		if (!PlatformPermissions.CATALOGUE.containsKey(permission)) {
			throw ErpException.invalid("Unknown platform permission " + permission);
		}
		if (!queries.isPlatformUser(userId)) {
			throw ErpException.notFound("Platform user");
		}
		if (userId.equals(queries.firstPlatformUser())) {
			throw ErpException.conflict("FIRST_ADMIN", "The first platform admin always holds every platform permission");
		}
		if (give) {
			if (grants.findByUserIdAndPermission(userId, permission).isEmpty()) {
				PlatformPermissionGrant g = new PlatformPermissionGrant();
				g.setUserId(userId);
				g.setPermission(permission);
				g.setGrantedById(c.userId());
				grants.save(g);
				audit.recordFor(ErpContext.PLATFORM_BUSINESS, c.userId(), c.userName(), "PlatformPermission", userId,
						"GRANT", Map.of("permission", permission));
			}
		} else {
			grants.findByUserIdAndPermission(userId, permission).ifPresent(g -> {
				grants.delete(g);
				audit.recordFor(ErpContext.PLATFORM_BUSINESS, c.userId(), c.userName(), "PlatformPermission", userId,
						"REVOKE", Map.of("permission", permission));
			});
		}
	}
}
