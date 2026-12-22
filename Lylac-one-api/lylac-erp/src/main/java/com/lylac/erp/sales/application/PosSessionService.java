package com.lylac.erp.sales.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

	public PosSessionService(PosSessionRepository sessions, SalesInvoiceRepository invoices, SalesReturnRepository returns,
			NumberingService numbering, AuditService audit) {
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

	@Transactional
	public PosSession close(Long sessionId) {
		PosSession s = requireOwnOpen(sessionId);
		s.setExpectedCash(expectedCash(s));
		s.setStatus(PosSession.CLOSED);
		s.setClosedAt(Instant.now());
		audit.record("PosSession", s.getId(), "CLOSE", null, Map.of("expectedCash", s.getExpectedCash()));
		return s;
	}

	@Transactional(readOnly = true)
	public List<PosSession> list() {
		ErpContext c = ErpContextHolder.current();
		return sessions.findByBusinessIdAndBranchIdOrderByIdDesc(c.businessId(), c.branchId(), PageRequest.of(0, 100));
	}
}
