package com.lylac.erp.sales.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.accounting.application.PostingService;
import com.lylac.erp.accounting.application.PostingService.Leg;
import com.lylac.erp.accounting.application.PostingService.Posting;
import com.lylac.erp.accounting.domain.PostingRoles;
import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.numbering.application.NumberingService;
import com.lylac.erp.sales.domain.PosSession;
import com.lylac.erp.sales.infrastructure.PosSessionRepository;
import com.lylac.erp.sales.infrastructure.SalesInvoiceRepository;
import com.lylac.erp.sales.infrastructure.SalesReturnRepository;

/** Counter sessions (plan V6.1). Closing records the cash the drawer should hold; phase 7 posts the count. */
@Service
public class PosSessionService {

	private final PosSessionRepository sessions;
	private final SalesInvoiceRepository invoices;
	private final SalesReturnRepository returns;
	private final NumberingService numbering;
	private final AuditService audit;
	private final PostingService posting;

	public PosSessionService(PosSessionRepository sessions, SalesInvoiceRepository invoices, SalesReturnRepository returns,
			NumberingService numbering, AuditService audit, PostingService posting) {
		this.posting = posting;
		this.sessions = sessions;
		this.invoices = invoices;
		this.returns = returns;
		this.numbering = numbering;
		this.audit = audit;
	}

	/** Opens a session for the signed-in user in the request's branch; one open session per cashier and branch. */
	@Transactional
	public PosSession open(String counterName, BigDecimal openingFloat) {
		ErpContext c = ErpContextHolder.current();
		if (c.userId() == null) {
			throw ErpException.invalid("A counter session belongs to a signed-in user");
		}
		sessions.findFirstByBusinessIdAndBranchIdAndCashierUserIdAndStatus(c.businessId(), c.branchId(), c.userId(),
				PosSession.OPEN).ifPresent(s -> {
					throw ErpException.conflict("SESSION_OPEN", "You already have session " + s.getNumber() + " open");
				});
		BigDecimal floatAmount = openingFloat == null ? BigDecimal.ZERO : openingFloat;
		if (floatAmount.signum() < 0) {
			throw ErpException.invalid("The opening cash cannot be negative");
		}
		PosSession s = new PosSession();
		s.setBusinessId(c.businessId());
		s.setBranchId(c.branchId());
		s.setNumber(numbering.next("POS", LocalDate.now()));
		s.setCounterName(counterName == null || counterName.isBlank() ? "Counter 1" : counterName.trim());
		s.setCashierUserId(c.userId());
		s.setCashierName(c.userName());
		s.setOpeningFloat(floatAmount);
		s = sessions.save(s);
		audit.record("PosSession", s.getId(), "OPEN", null, Map.of("float", floatAmount));
		return s;
	}

	/** The cashier's open session in this branch, if any. */
	@Transactional(readOnly = true)
	public PosSession current() {
		ErpContext c = ErpContextHolder.current();
		return c.userId() == null ? null
				: sessions.findFirstByBusinessIdAndBranchIdAndCashierUserIdAndStatus(c.businessId(), c.branchId(),
						c.userId(), PosSession.OPEN).orElse(null);
	}

	/** A session the signed-in user may sell in: open, in this branch, and theirs. */
	@Transactional
	public PosSession requireOwnOpen(Long sessionId) {
		ErpContext c = ErpContextHolder.current();
		PosSession s = sessions.lock(c.businessId(), sessionId).filter(x -> x.getBranchId().equals(c.branchId()))
				.orElseThrow(() -> ErpException.notFound("Counter session"));
		if (!s.isOpen()) {
			throw ErpException.conflict("SESSION_CLOSED", "Session " + s.getNumber() + " is closed");
		}
		if (!s.getCashierUserId().equals(c.userId())) {
			throw ErpException.forbidden("This counter session belongs to another cashier");
		}
		return s;
	}

	/** Expected cash in the drawer: float plus cash sales less cash refunds paid from it. */
	@Transactional(readOnly = true)
	public BigDecimal expectedCash(PosSession s) {
		return s.getOpeningFloat().add(invoices.cashTakenIn(s.getBusinessId(), s.getId()))
				.subtract(returns.cashRefundedIn(s.getBusinessId(), s.getId()));
	}

	/** Closes the cashier's session; with the counted cash, the difference from the expected cash posts at once. */
	@Transactional
	public PosSession close(Long sessionId, BigDecimal countedCash) {
		PosSession s = requireOwnOpen(sessionId);
		s.setExpectedCash(expectedCash(s));
		s.setStatus(PosSession.CLOSED);
		s.setClosedAt(Instant.now());
		audit.record("PosSession", s.getId(), "CLOSE", null, Map.of("expectedCash", s.getExpectedCash()));
		if (countedCash != null) {
			recordCount(s, countedCash);
		}
		return s;
	}

	/**
	 * Daily cash closing (plan V7.4): the cash counted in a closed session's drawer against what it should
	 * hold. A shortage or excess posts once, to the cash shortage and excess account.
	 */
	@Transactional
	public PosSession count(Long sessionId, BigDecimal countedCash) {
		ErpContext c = ErpContextHolder.current();
		PosSession s = sessions.lock(c.businessId(), sessionId).filter(x -> x.getBranchId().equals(c.branchId()))
				.orElseThrow(() -> ErpException.notFound("Counter session"));
		if (s.isOpen()) {
			throw ErpException.conflict("SESSION_OPEN", "Close session " + s.getNumber() + " before counting its cash");
		}
		recordCount(s, countedCash);
		return s;
	}

	private void recordCount(PosSession s, BigDecimal countedCash) {
		if (s.getCountedCash() != null) {
			throw ErpException.conflict("ALREADY_COUNTED", "The cash of session " + s.getNumber() + " is already counted");
		}
		if (countedCash == null || countedCash.signum() < 0) {
			throw ErpException.invalid("Enter the cash counted in the drawer");
		}
		BigDecimal counted = PostingService.money(countedCash);
		s.setCountedCash(counted);
		BigDecimal variance = counted.subtract(s.getExpectedCash());
		if (variance.signum() != 0) {
			String text = "Cash " + (variance.signum() < 0 ? "short" : "over") + " in session " + s.getNumber();
			BigDecimal amount = variance.abs();
			List<Leg> legs = variance.signum() < 0
					? List.of(Leg.debit(PostingRoles.CASH_OVER_SHORT, amount, text), Leg.credit(PostingRoles.CASH, amount, text))
					: List.of(Leg.debit(PostingRoles.CASH, amount, text), Leg.credit(PostingRoles.CASH_OVER_SHORT, amount, text));
			posting.post(new Posting(s.getBranchId(), LocalDate.now(), "CASH_CLOSING", s.getId(), "cash-close:" + s.getId(),
					text, legs));
		}
		audit.record("PosSession", s.getId(), "COUNT", null, Map.of("expected", s.getExpectedCash(), "counted", counted));
	}

	/** One page of the branch's counter sessions, newest first by default (100 a page). */
	@Transactional(readOnly = true)
	public org.springframework.data.domain.Page<PosSession> page(com.lylac.erp.common.web.ErpPaging.Request request) {
		ErpContext c = ErpContextHolder.current();
		return sessions.findByBusinessIdAndBranchId(c.businessId(), c.branchId(), com.lylac.erp.common.web.ErpPaging
				.pageable(request, 100, com.lylac.erp.common.web.ErpPaging.Sorts.by("id", org.springframework.data.domain.Sort.Direction.DESC, "id")));
	}

	@Transactional(readOnly = true)
	public List<PosSession> list() {
		ErpContext c = ErpContextHolder.current();
		return sessions.findByBusinessIdAndBranchIdOrderByIdDesc(c.businessId(), c.branchId(), PageRequest.of(0, 100));
	}
}
