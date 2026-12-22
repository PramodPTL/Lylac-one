package com.lylac.erp.audit.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.lylac.erp.audit.domain.AuditEvent;
import com.lylac.erp.audit.infrastructure.AuditEventRepository;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;

import jakarta.servlet.http.HttpServletRequest;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/** Writes audit records (plan V1.7). Called inside the business transaction, so a rollback drops the record too. */
@Service
public class AuditService {

	private static final ObjectMapper JSON = JsonMapper.builder().build();

	private final AuditEventRepository events;

	public AuditService(AuditEventRepository events) {
		this.events = events;
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public void record(String entityType, Object entityId, String action, Object before, Object after) {
		ErpContext context = ErpContextHolder.currentOrNull();
		AuditEvent e = new AuditEvent();
		if (context != null) {
			e.setBusinessId(context.businessId());
			e.setBranchId(context.branchId());
			e.setActorUserId(context.userId());
			e.setActorName(context.userName());
		}
		fill(e, entityType, entityId, action, before, after);
		events.save(e);
	}

	/**
	 * A record in another business's audit trail, written by someone outside it: a platform user reading
	 * a pharmacy's books under its support grant (plan V11.3), so the pharmacy sees who looked and when.
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public void recordFor(Integer businessId, Long actorUserId, String actorName, String entityType, Object entityId,
			String action, Object after) {
		AuditEvent e = new AuditEvent();
		e.setBusinessId(businessId);
		e.setActorUserId(actorUserId);
		e.setActorName(actorName == null ? null : truncate(actorName, 120));
		fill(e, entityType, entityId, action, null, after);
		events.save(e);
	}

	/** Sign-in history (plan V1.7): kept even when the request itself fails, so it runs in its own transaction. */
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void recordSignIn(Integer businessId, Long userId, String userName, boolean success) {
		AuditEvent e = new AuditEvent();
		e.setBusinessId(businessId);
		e.setActorUserId(userId);
		e.setActorName(userName == null ? null : truncate(userName, 120));
		fill(e, "SignIn", userId, success ? "SIGN_IN" : "SIGN_IN_FAILED", null, null);
		events.save(e);
	}

	private void fill(AuditEvent e, String entityType, Object entityId, String action, Object before, Object after) {
		e.setEntityType(entityType);
		e.setEntityId(entityId == null ? null : String.valueOf(entityId));
		e.setAction(action);
		e.setBeforeJson(toJson(before));
		e.setAfterJson(toJson(after));
		if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
			HttpServletRequest request = attributes.getRequest();
			e.setIpAddress(truncate(request.getRemoteAddr(), 64));
			e.setUserAgent(truncate(request.getHeader("User-Agent"), 300));
		}
	}

	private static String toJson(Object value) {
		if (value == null) {
			return null;
		}
		if (value instanceof String s) {
			return s;
		}
		try {
			return JSON.writeValueAsString(value);
		} catch (RuntimeException ex) {
			return String.valueOf(value);
		}
	}

	private static String truncate(String s, int max) {
		return s == null || s.length() <= max ? s : s.substring(0, max);
	}
}
