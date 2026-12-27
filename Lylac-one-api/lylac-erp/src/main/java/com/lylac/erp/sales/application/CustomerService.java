package com.lylac.erp.sales.application;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.access.domain.ErpPermissions;
import com.lylac.erp.accounting.application.LedgerService;
import com.lylac.erp.accounting.application.PostingService;
import com.lylac.erp.accounting.application.PostingService.Leg;
import com.lylac.erp.accounting.application.PostingService.Posting;
import com.lylac.erp.accounting.domain.PostingRoles;
import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.organisation.application.GstinValidator;
import com.lylac.erp.sales.domain.CustomerAccount;
import com.lylac.erp.sales.infrastructure.CustomerAccountRepository;

/** A pharmacy's customer accounts (plan V6.5, D10) and what each owes (from the receivables lines). */
@Service
public class CustomerService {

	public static final String PARTY = "CUSTOMER";

	private final CustomerAccountRepository accounts;
	private final LedgerService ledger;
	private final AuditService audit;

	private final PostingService posting;

	public CustomerService(CustomerAccountRepository accounts, LedgerService ledger, AuditService audit,
			PostingService posting) {
		this.posting = posting;
		this.accounts = accounts;
		this.ledger = ledger;
		this.audit = audit;
	}

	/** The business's walk-in account, made on first use. */
	@Transactional
	public CustomerAccount walkIn(Integer businessId) {
		return accounts.findByBusinessIdAndWalkInTrue(businessId).orElseGet(() -> {
			CustomerAccount a = new CustomerAccount();
			a.setBusinessId(businessId);
			a.setName("Walk-in customer");
			a.setWalkIn(true);
			return accounts.save(a);
		});
	}

	@Transactional(readOnly = true)
	public CustomerAccount get(Integer businessId, Long id) {
		return accounts.findByBusinessIdAndId(businessId, id).orElseThrow(() -> ErpException.notFound("Customer"));
	}

	/** Sort keys of the customer list (ADR 0050); walk-in customers stay first by default. */
	public static final com.lylac.erp.common.web.ErpPaging.Sorts SORTS = com.lylac.erp.common.web.ErpPaging.Sorts
			.by("name", org.springframework.data.domain.Sort.Direction.ASC, "-walkIn", "name").and("phone", "phone");

	/** One page of the customer list (200 a page by default). */
	@Transactional
	public org.springframework.data.domain.Page<CustomerAccount> page(Integer businessId, String q,
			com.lylac.erp.common.web.ErpPaging.Request request) {
		walkIn(businessId);
		String like = q == null || q.isBlank() ? null : "%" + q.trim().toLowerCase() + "%";
		return accounts.page(businessId, like, com.lylac.erp.common.web.ErpPaging.pageable(request, 200, SORTS));
	}

	@Transactional
	public List<CustomerAccount> search(Integer businessId, String q) {
		walkIn(businessId);
		String like = q == null || q.isBlank() ? null : "%" + q.trim().toLowerCase() + "%";
		return accounts.search(businessId, like, PageRequest.of(0, 200));
	}

	@Transactional
	public CustomerAccount create(CustomerAccount in) {
		ErpContext c = ErpContextHolder.current();
		CustomerAccount a = new CustomerAccount();
		a.setBusinessId(c.businessId());
		apply(c, a, in);
		a = accounts.save(a);
		audit.record("CustomerAccount", a.getId(), "CREATE", null, Map.of("name", a.getName()));
		return a;
	}

	@Transactional
	public CustomerAccount update(Long id, CustomerAccount in) {
		ErpContext c = ErpContextHolder.current();
		CustomerAccount a = get(c.businessId(), id);
		if (a.isWalkIn()) {
			throw ErpException.conflict("WALK_IN", "The walk-in account cannot be changed");
		}
		apply(c, a, in);
		a.setActive(in.isActive());
		audit.record("CustomerAccount", a.getId(), "UPDATE", null, Map.of("name", a.getName(), "credit", a.isCreditAllowed()));
		return a;
	}

	private void apply(ErpContext c, CustomerAccount a, CustomerAccount in) {
		if (in.getName() == null || in.getName().isBlank()) {
			throw ErpException.invalid("A customer needs a name");
		}
		a.setName(in.getName().trim());
		a.setPhone(in.getPhone());
		a.setEmail(in.getEmail());
		String gstin = in.getGstin() == null ? "" : in.getGstin().trim().toUpperCase();
		if (!gstin.isEmpty()) {
			if (!GstinValidator.isValid(gstin)) {
				throw ErpException.invalid("GSTIN is not valid");
			}
			a.setGstin(gstin);
			a.setStateCode(gstin.substring(0, 2));
		} else {
			a.setGstin(null);
			a.setStateCode(in.getStateCode());
		}
		boolean creditChange = in.isCreditAllowed() != a.isCreditAllowed()
				|| (in.getCreditLimit() != null && in.getCreditLimit().compareTo(a.getCreditLimit()) != 0);
		if (creditChange && !c.has(ErpPermissions.CUSTOMERS_CREDIT)) {
			throw ErpException.forbidden("Only a manager can change a customer's credit");
		}
		BigDecimal limit = in.getCreditLimit() == null ? BigDecimal.ZERO : in.getCreditLimit();
		if (limit.signum() < 0) {
			throw ErpException.invalid("A credit limit cannot be negative");
		}
		a.setCreditAllowed(in.isCreditAllowed());
		a.setCreditLimit(limit);
		a.setCreditDays(in.getCreditDays() <= 0 ? 30 : in.getCreditDays());
	}

	/**
	 * What a customer already owed when the pharmacy moved to Lylac-One (V9.5 import): receivable for
	 * the customer, against opening balances. Posted once per account.
	 */
	@Transactional
	public void openingBalance(CustomerAccount a, BigDecimal amount) {
		BigDecimal value = PostingService.money(amount);
		if (value.signum() <= 0) {
			return;
		}
		String text = "Opening balance owed by " + a.getName();
		posting.post(new Posting(null, java.time.LocalDate.now(), "CUSTOMER_OPENING", a.getId(),
				"customer-opening:" + a.getId(), text, List.of(
						new Leg(PostingRoles.RECEIVABLE, null, value, BigDecimal.ZERO, PARTY, a.getId(), text),
						Leg.credit(PostingRoles.OPENING_BALANCE, value, text))));
		audit.record("CustomerAccount", a.getId(), "OPENING_BALANCE", null, Map.of("amount", value));
	}

	/** The account an online order belongs to (D10): by platform customer, else by e-mail, else a new one. */
	@Transactional
	public CustomerAccount forOnlineOrder(Integer businessId, Long platformCustomerId, String name, String email,
			String phone) {
		if (platformCustomerId != null) {
			return accounts.findByBusinessIdAndPlatformCustomerId(businessId, platformCustomerId)
					.orElseGet(() -> newOnline(businessId, platformCustomerId, name, email, phone));
		}
		if (email != null && !email.isBlank()) {
			return accounts.findFirstByBusinessIdAndEmailIgnoreCaseAndPlatformCustomerIdIsNull(businessId, email.trim())
					.orElseGet(() -> newOnline(businessId, null, name, email, phone));
		}
		return walkIn(businessId);
	}

	private CustomerAccount newOnline(Integer businessId, Long platformCustomerId, String name, String email, String phone) {
		CustomerAccount a = new CustomerAccount();
		a.setBusinessId(businessId);
		a.setName(name == null || name.isBlank() ? (email == null ? "Online customer" : email) : name);
		a.setEmail(email == null ? null : email.trim());
		a.setPhone(phone);
		a.setPlatformCustomerId(platformCustomerId);
		return accounts.save(a);
	}

	/** What each customer owes (receivables lines with the customer as party). */
	@Transactional
	public Map<Long, BigDecimal> balances(Integer businessId) {
		return ledger.partyBalances(businessId, PostingRoles.RECEIVABLE, PARTY);
	}

	@Transactional
	public BigDecimal owed(Integer businessId, Long accountId) {
		return balances(businessId).getOrDefault(accountId, BigDecimal.ZERO);
	}

	@Transactional
	public LedgerService.Ledger statement(Integer businessId, Long accountId) {
		get(businessId, accountId);
		return ledger.partyLedger(businessId, PostingRoles.RECEIVABLE, PARTY, accountId);
	}
}
