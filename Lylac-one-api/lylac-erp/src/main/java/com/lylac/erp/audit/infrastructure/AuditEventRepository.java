package com.lylac.erp.audit.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.audit.domain.AuditEvent;

public interface AuditEventRepository extends JpaRepository<AuditEvent, Long> {
}
