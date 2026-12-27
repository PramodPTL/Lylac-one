package com.lylac.erp.audit.api;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.lylac.erp.access.domain.ErpPermissions;
import com.lylac.erp.audit.domain.AuditEvent;
import com.lylac.erp.audit.infrastructure.AuditEventRepository;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.security.RequiresErpPermission;
import com.lylac.erp.common.web.ErpWebConfiguration;
import com.lylac.erp.jobs.domain.BackgroundJob;
import com.lylac.erp.jobs.application.JobService;

/** Audit trail and background jobs of the business (plan V1.7, V1.9). */
@RestController
@RequestMapping(ErpWebConfiguration.BASE)
@RequiresErpPermission(ErpPermissions.AUDIT_VIEW)
public class AuditApi {

	private final AuditEventRepository events;
	private final JobService jobs;

	public AuditApi(AuditEventRepository events, JobService jobs) {
		this.events = events;
		this.jobs = jobs;
	}

	public record AuditView(Long id, Integer branchId, String actor, String entityType, String entityId, String action,
			String before, String after, String ipAddress, Instant occurredAt) {
		static AuditView of(AuditEvent e) {
			return new AuditView(e.getId(), e.getBranchId(), e.getActorName(), e.getEntityType(), e.getEntityId(),
					e.getAction(), e.getBeforeJson(), e.getAfterJson(), e.getIpAddress(), e.getOccurredAt());
		}
	}

	public record JobView(Long id, String type, String status, int attempts, Instant nextRunAt, String result,
			String lastError, Instant createdAt) {
		static JobView of(BackgroundJob j) {
			return new JobView(j.getId(), j.getType(), j.getStatus().name(), j.getAttempts(), j.getNextRunAt(),
					j.getResult(), j.getLastError(), j.getCreatedAt());
		}
	}

	@GetMapping("/audit")
	public List<AuditView> audit(@RequestParam(required = false) String entityType,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size,
			@RequestParam(required = false) Integer count, jakarta.servlet.http.HttpServletResponse response) {
		Integer business = ErpContextHolder.current().businessId();
		int rows = count != null ? count : size;
		PageRequest p = PageRequest.of(Math.max(0, page), Math.min(200, Math.max(1, rows)));
		var result = entityType == null ? events.findByBusinessIdOrderByIdDesc(business, p)
				: events.findByBusinessIdAndEntityTypeOrderByIdDesc(business, entityType, p);
		// Lylac-One (ADR 0050): the total goes in X-Total-Count; count is another name for size
		com.lylac.erp.common.web.ErpPaging.total(response, result.getTotalElements());
		return result.map(AuditView::of).getContent();
	}

	@GetMapping("/jobs")
	public List<JobView> jobs(@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer count,
			@RequestParam(required = false) Integer size, jakarta.servlet.http.HttpServletResponse response) {
		return com.lylac.erp.common.web.ErpPaging.respond(jobs.page(ErpContextHolder.current().businessId(), com.lylac.erp.common.web.ErpPaging.Request.of(page, count, size, null, null)),
				response).stream().map(JobView::of).toList();
	}
}
