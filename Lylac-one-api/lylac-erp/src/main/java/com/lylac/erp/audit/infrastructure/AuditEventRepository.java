package com.lylac.erp.audit.infrastructure;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.audit.domain.AuditEvent;

public interface AuditEventRepository extends JpaRepository<AuditEvent, Long> {

	Page<AuditEvent> findByBusinessIdOrderByIdDesc(Integer businessId, Pageable page);

	Page<AuditEvent> findByBusinessIdAndEntityTypeOrderByIdDesc(Integer businessId, String entityType, Pageable page);
}
