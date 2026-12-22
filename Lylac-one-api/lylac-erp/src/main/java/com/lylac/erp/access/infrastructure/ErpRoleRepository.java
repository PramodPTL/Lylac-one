package com.lylac.erp.access.infrastructure;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.access.domain.ErpRole;

public interface ErpRoleRepository extends JpaRepository<ErpRole, Long> {

	List<ErpRole> findByBusinessIdOrderByIdAsc(Integer businessId);

	Optional<ErpRole> findByBusinessIdAndId(Integer businessId, Long id);

	Optional<ErpRole> findByBusinessIdAndCode(Integer businessId, String code);

	List<ErpRole> findByBusinessIdAndIdIn(Integer businessId, Collection<Long> ids);
}
