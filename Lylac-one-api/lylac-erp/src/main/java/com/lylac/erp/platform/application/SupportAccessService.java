package com.lylac.erp.platform.application;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.accounting.application.LedgerService;
import com.lylac.erp.accounting.application.StatementService;
import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.platform.domain.SupportGrant;
import com.lylac.erp.platform.infrastructure.SupportGrantRepository;

/**
 * Support access to a pharmacy's books (plan V11.3). Only the pharmacy's owner grants it, for up to 72
 * hours and with a reason, and may take it back at any time. A platform user also needs the platform
 * permission to read under it, and every read is written to the pharmacy's own audit trail.
 */
@Service
public class SupportAccessService {

	public static final int MAX_HOURS = 72;

	private final SupportGrantRepository grants;
	private final PlatformAccess access;
	private final LedgerService ledger;
	private final StatementService statements;
	private final AuditService audit;

	public SupportAccessService(SupportGrantRepository grants, PlatformAccess access, LedgerService ledger,
			StatementService statements, AuditService audit) {
		this.grants = grants;
		this.access = access;
		this.ledger = ledger;
		this.statements = statements;
		this.audit = audit;
	}

	// ---------------------------------------------------------------- the pharmacy's side

	@Transactional
	public SupportGrant grant(int hours, String reason) {
		ErpContext c = owner();
		if (hours < 1 || hours > MAX_HOURS) {
			throw ErpException.invalid("Support access lasts 1 to " + MAX_HOURS + " hours");
		}
		if (reason == null || reason.isBlank() || reason.length() > 300) {
			throw ErpException.invalid("Say why support may look, in up to 300 characters");
		}
		SupportGrant g = new SupportGrant();
		g.setBusinessId(c.businessId());
		g.setReason(reason.trim());
		g.setGrantedById(c.userId());
		g.setGrantedByName(c.userName());
		g.setExpiresAt(Instant.now().plus(Duration.ofHours(hours)));
		g = grants.save(g);
		audit.record("SupportGrant", g.getId(), "GRANT", null, Map.of("hours", hours, "reason", g.getReason()));
		return g;
	}

	@Transactional
	public SupportGrant revoke(Long id) {
		ErpContext c = owner();
		SupportGrant g = grants.findByBusinessIdAndId(c.businessId(), id).orElseThrow(() -> ErpException.notFound("Support access"));
		if (g.getRevokedAt() == null) {
			g.setRevokedAt(Instant.now());
			g.setRevokedByName(c.userName());
			audit.record("SupportGrant", g.getId(), "REVOKE", null, Map.of("reason", g.getReason()));
		}
		return g;
	}

	@Transactional(readOnly = true)
	public List<SupportGrant> mine() {
		return grants.findByBusinessIdOrderByIdDesc(owner().businessId());
	}

	private static ErpContext owner() {
		ErpContext c = ErpContextHolder.current();
		if (c.platform() || !c.owner()) {
			throw ErpException.forbidden("Only the pharmacy's owner decides on support access");
		}
		return c;
	}

	// ---------------------------------------------------------------- the platform's side

	@Transactional(readOnly = true)
	public List<SupportGrant> open() {
		access.require(PlatformPermissions.SUPPORT_READ);
		return grants.allActive(Instant.now());
	}

	@Transactional
	public LedgerService.TrialBalance trialBalance(Integer businessId, LocalDate asOf) {
		SupportGrant g = check(businessId, "TRIAL_BALANCE");
		LocalDate day = asOf == null ? LocalDate.now() : asOf;
		return ErpContextHolder.callAs(ErpContext.system(businessId, null), () -> ledger.trialBalance(businessId, day, null));
	}

	@Transactional
	public StatementService.ProfitAndLoss profitAndLoss(Integer businessId, LocalDate from, LocalDate to) {
		check(businessId, "PROFIT_AND_LOSS");
		LocalDate end = to == null ? LocalDate.now() : to;
		LocalDate start = from == null ? end.withDayOfMonth(1) : from;
		return ErpContextHolder.callAs(ErpContext.system(businessId, null),
				() -> statements.profitAndLoss(businessId, start, end, null));
	}

	/** The platform permission and an open grant are both needed; the read is recorded in the pharmacy's audit trail. */
	private SupportGrant check(Integer businessId, String what) {
		ErpContext c = ErpContextHolder.current();
		access.require(PlatformPermissions.SUPPORT_READ);
		if (businessId == null || businessId == ErpContext.PLATFORM_BUSINESS) {
			throw ErpException.notFound("Business");
		}
		SupportGrant g = grants.active(businessId, Instant.now()).stream().findFirst()
				.orElseThrow(() -> ErpException.forbidden("This pharmacy has not granted support access"));
		audit.recordFor(businessId, c.userId(), c.userName(), "SupportRead", g.getId(), what,
				Map.of("grant", g.getId(), "by", c.userName() == null ? "" : c.userName()));
		return g;
	}
}
