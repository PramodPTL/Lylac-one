package com.lylac.erp.platform.infrastructure;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.lylac.erp.common.tenant.PlatformQuery;
import com.lylac.erp.platform.domain.SupportGrant;

public interface SupportGrantRepository extends JpaRepository<SupportGrant, Long> {

	Optional<SupportGrant> findByBusinessIdAndId(Integer businessId, Long id);

	List<SupportGrant> findByBusinessIdOrderByIdDesc(Integer businessId);

	@Query("select g from SupportGrant g where g.businessId = :businessId and g.revokedAt is null and g.expiresAt > :now "
			+ "order by g.expiresAt desc")
	List<SupportGrant> active(Integer businessId, Instant now);

	@PlatformQuery("platform support sees which businesses have granted it access, and nothing else")
	@Query("select g from SupportGrant g where g.revokedAt is null and g.expiresAt > :now order by g.expiresAt")
	List<SupportGrant> allActive(Instant now);
}
