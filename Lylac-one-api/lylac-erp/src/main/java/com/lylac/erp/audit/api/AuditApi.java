package com.lylac.erp.audit.api;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.lylac.erp.access.domain.ErpPermissions;
import com.lylac.erp.audit.domain.AuditModule;
import com.lylac.erp.audit.infrastructure.AuditEventQuery;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.security.RequiresErpPermission;
import com.lylac.erp.common.web.ErpPaging;
import com.lylac.erp.common.web.ErpWebConfiguration;
import com.lylac.erp.jobs.domain.BackgroundJob;
import com.lylac.erp.jobs.application.JobService;

/** Audit trail and background jobs of the business (plan V1.7, V1.9). */
@RestController
@RequestMapping(ErpWebConfiguration.BASE)
@RequiresErpPermission(ErpPermissions.AUDIT_VIEW)
public class AuditApi {

	private final AuditEventQuery events;
	private final JobService jobs;

	public AuditApi(AuditEventQuery events, JobService jobs) {
		this.events = events;
		this.jobs = jobs;
	}

	public record AuditView(Long id, Integer branchId, String actor, String entityType, String entityId, String action,
			String before, String after, String ipAddress, Instant occurredAt, AuditModule module) {
		static AuditView of(AuditEventQuery.Row e) {
			return new AuditView(e.id(), e.branchId(), e.actor(), e.entityType(), e.entityId(), e.action(), e.before(),
					e.after(), e.ipAddress(), e.occurredAt(), AuditModule.of(e.entityType()));
		}
	}

	/** What the user and action filters of the trail can be. */
	public record AuditChoices(List<String> users, List<String> actions) {
	}

	public record JobView(Long id, String type, String status, int attempts, Instant nextRunAt, String result,
			String lastError, Instant createdAt) {
		static JobView of(BackgroundJob j) {
			return new JobView(j.getId(), j.getType(), j.getStatus().name(), j.getAttempts(), j.getNextRunAt(),
					j.getResult(), j.getLastError(), j.getCreatedAt());
		}
	}

	/** The business's audit trail, newest first unless another order is asked for (ADR 0050). */
	@GetMapping("/audit")
	public List<AuditView> audit(@RequestParam(required = false) String q,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(required = false) String user, @RequestParam(required = false) String action,
			@RequestParam(required = false) String module, @RequestParam(required = false) String entityType,
			@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer count,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) String sort,
			@RequestParam(required = false) String direction, jakarta.servlet.http.HttpServletResponse response) {
		Integer business = ErpContextHolder.current().businessId();
		String part = ErpPaging.choice("module", module, Arrays.stream(AuditModule.values()).map(Enum::name).toList());
		AuditEventQuery.Filter filter = new AuditEventQuery.Filter(q, ErpPaging.startOf(from), ErpPaging.endOf(to),
				given(user), given(action), part == null ? null : AuditModule.valueOf(part), given(entityType));
		ErpPaging.Request request = ErpPaging.Request.of(page, count, size, sort, direction);
		Pageable p = ErpPaging.pageable(request, 50, null);
		String order = ErpPaging.key(request, AuditEventQuery.sorts(), "date");
		ErpPaging.total(response, events.count(business, filter));
		return events.page(business, filter, order, ErpPaging.descending(request, "date".equals(order)), p.getPageSize(),
				p.getOffset()).stream().map(AuditView::of).toList();
	}

	@GetMapping("/audit/choices")
	public AuditChoices auditChoices() {
		Integer business = ErpContextHolder.current().businessId();
		return new AuditChoices(events.users(business), events.actions(business));
	}

	private static String given(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

	@GetMapping("/jobs")
	public List<JobView> jobs(@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer count,
			@RequestParam(required = false) Integer size, jakarta.servlet.http.HttpServletResponse response) {
		return com.lylac.erp.common.web.ErpPaging.respond(jobs.page(ErpContextHolder.current().businessId(), com.lylac.erp.common.web.ErpPaging.Request.of(page, count, size, null, null)),
				response).stream().map(JobView::of).toList();
	}
}
