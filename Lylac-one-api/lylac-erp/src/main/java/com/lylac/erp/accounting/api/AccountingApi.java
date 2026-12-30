package com.lylac.erp.accounting.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

// import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.lylac.erp.access.domain.ErpPermissions;
import com.lylac.erp.accounting.application.BookService;
import com.lylac.erp.accounting.application.LedgerService;
import com.lylac.erp.accounting.application.PostingService;
import com.lylac.erp.accounting.application.StatementService;
import com.lylac.erp.accounting.application.PostingService.Leg;
import com.lylac.erp.accounting.application.PostingService.Posting;
import com.lylac.erp.accounting.domain.Account;
import com.lylac.erp.accounting.domain.AccountingPeriod;
import com.lylac.erp.accounting.domain.JournalEntry;
import com.lylac.erp.accounting.domain.JournalLine;
import com.lylac.erp.accounting.domain.PostingRule;
import com.lylac.erp.accounting.infrastructure.JournalEntryRepository;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.common.security.RequiresErpPermission;
import com.lylac.erp.common.security.RequiresFeature;
import com.lylac.erp.common.web.ErpWebConfiguration;
import com.lylac.erp.entitlement.domain.ErpFeatures;

/**
 * The business's book (plan V3.1 to V3.8): chart, posting rules, journals,
 * periods, ledger, trial balance.
 */
@RestController
@RequestMapping(ErpWebConfiguration.BASE + "/accounting")
@RequiresFeature(ErpFeatures.ACCOUNTING)
@RequiresErpPermission(ErpPermissions.ACCOUNTING_VIEW)
public class AccountingApi {

	private final BookService books;
	private final PostingService posting;
	private final LedgerService ledger;
	private final JournalEntryRepository entries;

	private final StatementService statements;

	public AccountingApi(BookService books, PostingService posting, LedgerService ledger,
			JournalEntryRepository entries,
			StatementService statements) {
		this.statements = statements;
		this.books = books;
		this.posting = posting;
		this.ledger = ledger;
		this.entries = entries;
	}

	public record AccountView(Long id, String code, String name, String type, Long parentId, boolean group,
			String controlRole, boolean system, boolean active) {
		static AccountView of(Account a) {
			return new AccountView(a.getId(), a.getCode(), a.getName(), a.getType().name(), a.getParentId(),
					a.isGroup(),
					a.getControlRole(), a.isSystem(), a.isActive());
		}
	}

	public record NewAccount(String code, String name, Long parentId) {
	}

	public record AccountChange(String name, Boolean active) {
	}

	public record RuleView(String role, Long accountId, String accountCode, String accountName) {
	}

	public record PeriodView(Long id, String financialYear, LocalDate startDate, LocalDate endDate, String status,
			Instant closedAt) {
		static PeriodView of(AccountingPeriod p) {
			return new PeriodView(p.getId(), p.getFinancialYear(), p.getStartDate(), p.getEndDate(), p.getStatus(),
					p.getClosedAt());
		}
	}

	public record LineView(int lineNo, Long accountId, String accountCode, String accountName, Integer branchId,
			BigDecimal debit, BigDecimal credit, String description) {
	}

	public record EntryView(Long id, String number, LocalDate date, Integer branchId, String sourceType, Long sourceId,
			String narration, BigDecimal total, String status, Long reversalOfId, Long reversedById,
			List<LineView> lines) {
	}

	public record ManualLine(Long accountId, BigDecimal debit, BigDecimal credit, String description) {
	}

	public record ManualJournal(LocalDate date, String narration, List<ManualLine> lines) {
	}

	public record Reversal(LocalDate date, String reason) {
	}

	@GetMapping("/accounts")
	public List<AccountView> accounts() {
		return books.accounts(ErpContextHolder.current().businessId()).stream().map(AccountView::of).toList();
	}

	@PostMapping("/accounts")
	@RequiresErpPermission(ErpPermissions.ACCOUNTING_ACCOUNTS)
	public AccountView addAccount(@RequestBody NewAccount a) {
		return AccountView.of(books.addAccount(a.code(), a.name(), a.parentId()));
	}

	@PutMapping("/accounts/{id}")
	@RequiresErpPermission(ErpPermissions.ACCOUNTING_ACCOUNTS)
	public AccountView updateAccount(@PathVariable Long id, @RequestBody AccountChange c) {
		return AccountView.of(books.updateAccount(id, c.name(), c.active()));
	}

	@GetMapping("/posting-rules")
	@Transactional
	public List<RuleView> rules() {
		Integer business = ErpContextHolder.current().businessId();
		Map<Long, Account> byId = books.accounts(business).stream()
				.collect(Collectors.toMap(Account::getId, Function.identity()));
		return books.rules(business).stream().map(r -> view(r, byId)).toList();
	}

	@PutMapping("/posting-rules/{role}")
	@RequiresErpPermission(ErpPermissions.ACCOUNTING_ACCOUNTS)
	@Transactional
	public RuleView setRule(@PathVariable String role, @RequestBody Map<String, Long> body) {
		PostingRule r = books.setRule(role, body.get("accountId"));
		Integer business = ErpContextHolder.current().businessId();
		Map<Long, Account> byId = books.accounts(business).stream()
				.collect(Collectors.toMap(Account::getId, Function.identity()));
		return view(r, byId);
	}

	@GetMapping("/periods")
	public List<PeriodView> periods() {
		return books.periods(ErpContextHolder.current().businessId()).stream().map(PeriodView::of).toList();
	}

	@PostMapping("/periods/{id}/close")
	@RequiresErpPermission(ErpPermissions.ACCOUNTING_PERIODS)
	public PeriodView close(@PathVariable Long id) {
		return PeriodView.of(books.close(id));
	}

	@PostMapping("/periods/{id}/reopen")
	@RequiresErpPermission(ErpPermissions.ACCOUNTING_PERIODS)
	public PeriodView reopen(@PathVariable Long id) {
		return PeriodView.of(books.reopen(id));
	}

	/**
	 * Journal entries of the request's branch, or of every branch with
	 * {@code allBranches=true} for the owner.
	 */
	@GetMapping("/journals")
	@Transactional
	public List<EntryView> journals(
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(required = false) String sourceType,
			@RequestParam(defaultValue = "false") boolean allBranches,
			@RequestParam(required = false) String q, @RequestParam(required = false) Integer page,
			@RequestParam(required = false) Integer count,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) String sort,
			@RequestParam(required = false) String direction, jakarta.servlet.http.HttpServletResponse response) {
		ErpContext c = ErpContextHolder.current();
		LocalDate end = to == null ? LocalDate.now() : to;
		LocalDate start = from == null ? end.minusMonths(3) : from;
		Integer branch = allBranches && c.owner() ? null : c.branchId();
		Map<Long, Account> byId = accountsById(c.businessId());
		String like = q == null || q.isBlank() ? null : "%" + q.trim().toLowerCase(java.util.Locale.ROOT) + "%";
		// Lylac-One (ADR 0050): sorted by a whitelisted key, paged (100 by default),
		// total in the header
		return com.lylac.erp.common.web.ErpPaging
				.respond(
						entries.page(c.businessId(), branch,
								sourceType == null || sourceType.isBlank() ? null : sourceType,
								like, start, end,
								com.lylac.erp.common.web.ErpPaging.pageable(com.lylac.erp.common.web.ErpPaging.Request
										.of(page, count, size, sort, direction), 100, JOURNAL_SORTS)),
						response)
				.stream().map(e -> view(e, byId)).toList();
	}

	/**
	 * Sort keys of the journal list (ADR 0050); the default is the newest entry
	 * first.
	 */
	static final com.lylac.erp.common.web.ErpPaging.Sorts JOURNAL_SORTS = com.lylac.erp.common.web.ErpPaging.Sorts
			.by("date", org.springframework.data.domain.Sort.Direction.DESC, "entryDate")
			.and("number", "number").and("total", "total");

	@GetMapping("/journals/{id}")
	@Transactional
	public EntryView journal(@PathVariable Long id) {
		ErpContext c = ErpContextHolder.current();
		JournalEntry e = entries.findByBusinessIdAndId(c.businessId(), id)
				.orElseThrow(() -> ErpException.notFound("Journal entry"));
		// an entry belongs to one branch; someone who cannot act there does not see it
		// (found by the phase 12 sweep)
		if (!c.owner() && !c.canActIn(e.getBranchId())) {
			throw ErpException.notFound("Journal entry");
		}
		return view(e, accountsById(c.businessId()));
	}

	@PostMapping("/journals")
	@RequiresErpPermission(ErpPermissions.ACCOUNTING_JOURNAL)
	@Transactional
	public EntryView postManual(@RequestBody ManualJournal j) {
		ErpContext c = ErpContextHolder.current();
		if (j.lines() == null || j.lines().isEmpty()) {
			throw ErpException.invalid("A journal entry needs lines");
		}
		if (j.narration() == null || j.narration().isBlank()) {
			throw ErpException.invalid("Say what the entry is for");
		}
		List<Leg> legs = j.lines().stream().map(l -> new Leg(null, l.accountId(), nz(l.debit()), nz(l.credit()), null,
				null, l.description())).toList();
		JournalEntry e = posting.post(new Posting(c.branchId(), j.date(), PostingService.MANUAL, null, null,
				j.narration(), legs));
		return view(e, accountsById(c.businessId()));
	}

	@PostMapping("/journals/{id}/reverse")
	@RequiresErpPermission(ErpPermissions.ACCOUNTING_JOURNAL)
	@Transactional
	public EntryView reverse(@PathVariable Long id, @RequestBody Reversal r) {
		ErpContext c = ErpContextHolder.current();
		JournalEntry e = posting.reverse(id, r.date(), r.reason());
		return view(e, accountsById(c.businessId()));
	}

	@GetMapping("/trial-balance")
	public LedgerService.TrialBalance trialBalance(
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf,
			@RequestParam(defaultValue = "false") boolean branchOnly) {
		ErpContext c = ErpContextHolder.current();
		return ledger.trialBalance(c.businessId(), asOf, branchFilter(c, branchOnly));
	}

	@GetMapping("/ledger/{accountId}")
	public LedgerService.Ledger ledger(@PathVariable Long accountId,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(defaultValue = "false") boolean branchOnly) {
		ErpContext c = ErpContextHolder.current();
		return ledger.ledger(c.businessId(), accountId, from, to, branchFilter(c, branchOnly));
	}

	@GetMapping("/profit-and-loss")
	public StatementService.ProfitAndLoss profitAndLoss(
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(defaultValue = "false") boolean branchOnly) {
		ErpContext c = ErpContextHolder.current();
		return statements.profitAndLoss(c.businessId(), from, to, branchFilter(c, branchOnly));
	}

	@GetMapping("/balance-sheet")
	public StatementService.BalanceSheet balanceSheet(
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf,
			@RequestParam(defaultValue = "false") boolean branchOnly) {
		ErpContext c = ErpContextHolder.current();
		return statements.balanceSheet(c.businessId(), asOf, branchFilter(c, branchOnly));
	}

	/**
	 * The owner sees the whole business unless asking for one branch; other staff
	 * see their branch only.
	 */
	private static Integer branchFilter(ErpContext c, boolean branchOnly) {
		return c.owner() && !branchOnly ? null : c.branchId();
	}

	private Map<Long, Account> accountsById(Integer business) {
		return books.accounts(business).stream().collect(Collectors.toMap(Account::getId, Function.identity()));
	}

	private static RuleView view(PostingRule r, Map<Long, Account> byId) {
		Account a = byId.get(r.getAccountId());
		return new RuleView(r.getRole(), r.getAccountId(), a == null ? null : a.getCode(),
				a == null ? null : a.getName());
	}

	private static EntryView view(JournalEntry e, Map<Long, Account> byId) {
		List<LineView> lines = e.getLines().stream().map((JournalLine l) -> {
			Account a = byId.get(l.getAccountId());
			return new LineView(l.getLineNo(), l.getAccountId(), a == null ? null : a.getCode(),
					a == null ? null : a.getName(), l.getBranchId(), l.getDebit(), l.getCredit(), l.getDescription());
		}).toList();
		return new EntryView(e.getId(), e.getNumber(), e.getEntryDate(), e.getBranchId(), e.getSourceType(),
				e.getSourceId(), e.getNarration(), e.getTotal(), e.getStatus(), e.getReversalOfId(),
				e.getReversedById(),
				lines);
	}

	private static BigDecimal nz(BigDecimal v) {
		return v == null ? BigDecimal.ZERO : v;
	}
}
