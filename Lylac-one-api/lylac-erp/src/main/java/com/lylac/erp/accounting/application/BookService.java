package com.lylac.erp.accounting.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.accounting.domain.Account;
import com.lylac.erp.accounting.domain.AccountingBook;
import com.lylac.erp.accounting.domain.AccountingPeriod;
import com.lylac.erp.accounting.domain.PostingRule;
import com.lylac.erp.accounting.infrastructure.AccountRepository;
import com.lylac.erp.accounting.infrastructure.AccountingBookRepository;
import com.lylac.erp.accounting.infrastructure.AccountingPeriodRepository;
import com.lylac.erp.accounting.infrastructure.PostingRuleRepository;
import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.domain.FinancialYear;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.organisation.application.BusinessSetup;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.BusinessSettings;

/**
 * Books, charts of accounts, posting rules and periods (plan V3.1, V3.2, V3.4, V3.5). A book is made
 * when the ERP is activated, or on first use for a business activated before accounting existed.
 */
@Service
public class BookService implements BusinessSetup {

	private final AccountingBookRepository books;
	private final AccountRepository accounts;
	private final AccountingPeriodRepository periods;
	private final PostingRuleRepository rules;
	private final OrganisationService organisation;
	private final AuditService audit;

	public BookService(AccountingBookRepository books, AccountRepository accounts, AccountingPeriodRepository periods,
			PostingRuleRepository rules, OrganisationService organisation, AuditService audit) {
		this.books = books;
		this.accounts = accounts;
		this.periods = periods;
		this.rules = rules;
		this.organisation = organisation;
		this.audit = audit;
	}

	@Override
	@Transactional
	public void onActivated(Integer businessId) {
		book(businessId);
	}

	/**
	 * A change of GST scheme (an unregistered pharmacy registering, for example) adds the accounts and
	 * posting rules the new scheme needs; nothing is removed, so past entries keep their accounts.
	 */
	@Override
	@Transactional
	public void onSettingsChanged(Integer businessId) {
		books.findByBusinessId(businessId).ifPresent(book -> {
			BusinessSettings settings = organisation.lockBusiness(businessId);
			Map<String, Long> idByCode = new HashMap<>();
			for (Account a : accounts.findByBusinessIdAndBookIdOrderByCodeAsc(businessId, book.getId())) {
				idByCode.put(a.getCode(), a.getId());
			}
			for (ChartTemplate.Line line : ChartTemplate.forScheme(settings.getGstScheme().name())) {
				if (!idByCode.containsKey(line.code())) {
					Account a = templateAccount(book, line, idByCode);
					idByCode.put(line.code(), a.getId());
				}
				if (line.role() != null && rules.findByBusinessIdAndBookIdAndRole(businessId, book.getId(), line.role()).isEmpty()) {
					rule(book, line.role(), idByCode.get(line.code()));
				}
			}
		});
	}

	private Account templateAccount(AccountingBook book, ChartTemplate.Line line, Map<String, Long> idByCode) {
		Account a = new Account();
		a.setBusinessId(book.getBusinessId());
		a.setBookId(book.getId());
		a.setCode(line.code());
		a.setName(line.name());
		a.setType(line.type());
		a.setGroup(line.group());
		a.setParentId(line.parent() == null ? null : idByCode.get(line.parent()));
		a.setControlRole(line.role() != null && PostingService.CONTROL_ROLES.contains(line.role()) ? line.role() : null);
		a.setSystem(true);
		return accounts.save(a);
	}

	private void rule(AccountingBook book, String role, Long accountId) {
		PostingRule r = new PostingRule();
		r.setBusinessId(book.getBusinessId());
		r.setBookId(book.getId());
		r.setRole(role);
		r.setAccountId(accountId);
		rules.save(r);
	}

	/** The business's book, created with its chart, rules and this year's periods when missing. */
	@Transactional
	public AccountingBook book(Integer businessId) {
		return books.findByBusinessId(businessId).orElseGet(() -> create(businessId));
	}

	private AccountingBook create(Integer businessId) {
		if (businessId == ErpContext.PLATFORM_BUSINESS) {
			return createPlatform();
		}
		BusinessSettings settings = organisation.lockBusiness(businessId);
		return books.findByBusinessId(businessId).orElseGet(() -> {
			AccountingBook book = new AccountingBook();
			book.setBusinessId(businessId);
			book.setCurrency(settings.getCurrency() == null ? "INR" : settings.getCurrency());
			book.setChartTemplate(settings.getGstScheme().name());
			book = books.save(book);
			Map<String, Long> idByCode = new HashMap<>();
			for (ChartTemplate.Line line : ChartTemplate.forScheme(settings.getGstScheme().name())) {
				Account a = templateAccount(book, line, idByCode);
				idByCode.put(line.code(), a.getId());
				if (line.role() != null) {
					rule(book, line.role(), a.getId());
				}
			}
			createYear(book, LocalDate.now());
			return book;
		});
	}

	/** Lylac-One's own book (plan V11.1): owner type PLATFORM, business id 0, the platform chart. */
	private AccountingBook createPlatform() {
		AccountingBook book = new AccountingBook();
		book.setBusinessId(ErpContext.PLATFORM_BUSINESS);
		book.setOwnerType(AccountingBook.PLATFORM);
		book.setCurrency("INR");
		book.setChartTemplate("PLATFORM");
		book = books.saveAndFlush(book);
		Map<String, Long> idByCode = new HashMap<>();
		for (ChartTemplate.Line line : ChartTemplate.platform()) {
			Account a = templateAccount(book, line, idByCode);
			idByCode.put(line.code(), a.getId());
			if (line.role() != null) {
				rule(book, line.role(), a.getId());
			}
		}
		createYear(book, LocalDate.now());
		return book;
	}

	/** The open or closed period covering the day, creating that financial year's months when missing. */
	@Transactional
	public AccountingPeriod period(AccountingBook book, LocalDate day) {
		return periods.covering(book.getBusinessId(), book.getId(), day).orElseGet(() -> {
			if (book.getBusinessId() != ErpContext.PLATFORM_BUSINESS) {
				organisation.lockBusiness(book.getBusinessId());
			}
			return periods.covering(book.getBusinessId(), book.getId(), day).orElseGet(() -> {
				createYear(book, day);
				return periods.covering(book.getBusinessId(), book.getId(), day)
						.orElseThrow(() -> new IllegalStateException("Period was not created"));
			});
		});
	}

	private void createYear(AccountingBook book, LocalDate day) {
		FinancialYear fy = organisation.financialYear(book.getBusinessId(), day);
		for (LocalDate start = fy.start(); !start.isAfter(fy.end()); start = start.plusMonths(1)) {
			if (periods.covering(book.getBusinessId(), book.getId(), start).isPresent()) {
				continue;
			}
			AccountingPeriod p = new AccountingPeriod();
			p.setBusinessId(book.getBusinessId());
			p.setBookId(book.getId());
			p.setFinancialYear(fy.label());
			p.setStartDate(start);
			p.setEndDate(start.plusMonths(1).minusDays(1));
			periods.save(p);
		}
	}

	@Transactional
	public List<AccountingPeriod> periods(Integer businessId) {
		AccountingBook book = book(businessId);
		period(book, LocalDate.now());
		return periods.findByBusinessIdAndBookIdOrderByStartDateAsc(businessId, book.getId());
	}

	/** Closes a month; every earlier month of the book must be closed first (V3.4). */
	@Transactional
	public AccountingPeriod close(Long periodId) {
		ErpContext c = ErpContextHolder.current();
		AccountingBook book = book(c.businessId());
		AccountingPeriod p = periods.findByBusinessIdAndId(c.businessId(), periodId)
				.orElseThrow(() -> ErpException.notFound("Period"));
		if (!p.isOpen()) {
			throw ErpException.conflict("ALREADY_CLOSED", "This period is already closed");
		}
		boolean earlierOpen = periods.findByBusinessIdAndBookIdOrderByStartDateAsc(c.businessId(), book.getId())
				.stream().anyMatch(x -> x.getStartDate().isBefore(p.getStartDate()) && x.isOpen());
		if (earlierOpen) {
			throw ErpException.conflict("EARLIER_OPEN", "Close the earlier months first");
		}
		p.setStatus(AccountingPeriod.CLOSED);
		p.setClosedBy(c.userId());
		p.setClosedAt(Instant.now());
		audit.record("AccountingPeriod", p.getId(), "CLOSE", null, Map.of("start", p.getStartDate().toString()));
		return p;
	}

	/** Reopens the most recently closed month only, so the closed months always form one unbroken run. */
	@Transactional
	public AccountingPeriod reopen(Long periodId) {
		ErpContext c = ErpContextHolder.current();
		AccountingBook book = book(c.businessId());
		AccountingPeriod p = periods.findByBusinessIdAndId(c.businessId(), periodId)
				.orElseThrow(() -> ErpException.notFound("Period"));
		if (p.isOpen()) {
			throw ErpException.conflict("ALREADY_OPEN", "This period is open");
		}
		boolean laterClosed = periods.findByBusinessIdAndBookIdOrderByStartDateAsc(c.businessId(), book.getId())
				.stream().anyMatch(x -> x.getStartDate().isAfter(p.getStartDate()) && !x.isOpen());
		if (laterClosed) {
			throw ErpException.conflict("LATER_CLOSED", "Reopen the later months first");
		}
		p.setStatus(AccountingPeriod.OPEN);
		p.setClosedBy(null);
		p.setClosedAt(null);
		audit.record("AccountingPeriod", p.getId(), "REOPEN", null, Map.of("start", p.getStartDate().toString()));
		return p;
	}

	// chart of accounts (V3.2)

	@Transactional
	public List<Account> accounts(Integer businessId) {
		AccountingBook book = book(businessId);
		return accounts.findByBusinessIdAndBookIdOrderByCodeAsc(businessId, book.getId());
	}

	@Transactional
	public Account addAccount(String code, String name, Long parentId) {
		ErpContext c = ErpContextHolder.current();
		AccountingBook book = book(c.businessId());
		if (code == null || !code.matches("[0-9A-Za-z.-]{1,20}") || name == null || name.isBlank()) {
			throw ErpException.invalid("An account needs a code (letters, digits, dot, dash) and a name");
		}
		Account parent = accounts.findByBusinessIdAndId(c.businessId(), parentId)
				.filter(Account::isGroup).orElseThrow(() -> ErpException.invalid("Choose a group account as the parent"));
		if (accounts.findByBusinessIdAndBookIdAndCode(c.businessId(), book.getId(), code.trim()).isPresent()) {
			throw ErpException.conflict("DUPLICATE_CODE", "Account code " + code + " is already used");
		}
		Account a = new Account();
		a.setBusinessId(c.businessId());
		a.setBookId(book.getId());
		a.setCode(code.trim());
		a.setName(name.trim());
		a.setType(parent.getType());
		a.setParentId(parent.getId());
		a = accounts.save(a);
		audit.record("Account", a.getId(), "CREATE", null, Map.of("code", a.getCode(), "name", a.getName()));
		return a;
	}

	@Transactional
	public Account updateAccount(Long id, String name, Boolean active) {
		ErpContext c = ErpContextHolder.current();
		Account a = accounts.findByBusinessIdAndId(c.businessId(), id).orElseThrow(() -> ErpException.notFound("Account"));
		String before = a.getName();
		if (name != null && !name.isBlank()) {
			a.setName(name.trim());
		}
		if (active != null && active != a.isActive()) {
			if (!active && (a.isSystem() || a.isGroup())) {
				throw ErpException.conflict("SYSTEM_ACCOUNT", "Accounts from the standard chart cannot be switched off");
			}
			a.setActive(active);
		}
		audit.record("Account", a.getId(), "UPDATE", Map.of("name", before), Map.of("name", a.getName(), "active", a.isActive()));
		return a;
	}

	/** The account a posting role points at in the business's book. */
	@Transactional
	public Long accountFor(Integer businessId, String role) {
		AccountingBook book = book(businessId);
		return rules.findByBusinessIdAndBookIdAndRole(businessId, book.getId(), role)
				.orElseThrow(() -> ErpException.conflict("NO_POSTING_RULE", "No account is set for " + role)).getAccountId();
	}

	@Transactional
	public List<PostingRule> rules(Integer businessId) {
		AccountingBook book = book(businessId);
		return rules.findByBusinessIdAndBookIdOrderByRoleAsc(businessId, book.getId());
	}

	/** Points a posting role at another account of the same type (only the owner or an accounts manager). */
	@Transactional
	public PostingRule setRule(String role, Long accountId) {
		ErpContext c = ErpContextHolder.current();
		AccountingBook book = book(c.businessId());
		PostingRule r = rules.findByBusinessIdAndBookIdAndRole(c.businessId(), book.getId(), role)
				.orElseThrow(() -> ErpException.notFound("Posting role"));
		Account current = accounts.findByBusinessIdAndId(c.businessId(), r.getAccountId()).orElseThrow();
		Account next = accounts.findByBusinessIdAndId(c.businessId(), accountId)
				.orElseThrow(() -> ErpException.notFound("Account"));
		if (next.isGroup() || !next.isActive() || next.getType() != current.getType()) {
			throw ErpException.invalid("Choose an active " + current.getType().name().toLowerCase() + " account");
		}
		r.setAccountId(next.getId());
		audit.record("PostingRule", r.getId(), "UPDATE", current.getCode(), next.getCode());
		return r;
	}

}
