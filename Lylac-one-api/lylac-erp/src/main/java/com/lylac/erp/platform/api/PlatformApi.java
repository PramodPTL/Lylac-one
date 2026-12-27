package com.lylac.erp.platform.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.lylac.erp.accounting.application.LedgerService;
import com.lylac.erp.accounting.application.StatementService;
import com.lylac.erp.accounting.domain.Account;
import com.lylac.erp.accounting.domain.JournalEntry;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.security.PlatformEndpoint;
import com.lylac.erp.common.web.ErpWebConfiguration;
import com.lylac.erp.platform.application.PlatformAccess;
import com.lylac.erp.platform.application.PlatformBookService;
import com.lylac.erp.platform.application.PlatformPermissions;
import com.lylac.erp.platform.application.PlatformReports;
import com.lylac.erp.platform.application.SupportAccessService;
import com.lylac.erp.platform.domain.SupportGrant;

/**
 * The platform ERP (plan V11.1, V11.3), for platform users only: Lylac-One's own book, platform
 * permissions, platform reports, and support reads of a pharmacy's books under the pharmacy's grant.
 */
@RestController
@RequestMapping(ErpWebConfiguration.BASE + "/platform")
@PlatformEndpoint
public class PlatformApi {

	private final PlatformAccess access;
	private final PlatformBookService book;
	private final PlatformReports reports;
	private final SupportAccessService support;

	public PlatformApi(PlatformAccess access, PlatformBookService book, PlatformReports reports, SupportAccessService support) {
		this.access = access;
		this.book = book;
		this.reports = reports;
		this.support = support;
	}

	public record AccountView(Long id, String code, String name, String type, boolean group, String controlRole) {
		static AccountView of(Account a) {
			return new AccountView(a.getId(), a.getCode(), a.getName(), a.getType().name(), a.isGroup(), a.getControlRole());
		}
	}

	public record LineView(Long accountId, BigDecimal debit, BigDecimal credit, String description) {
	}

	public record EntryView(Long id, String number, LocalDate date, String sourceType, String narration, BigDecimal total,
			String status, List<LineView> lines) {
		static EntryView of(JournalEntry e) {
			return new EntryView(e.getId(), e.getNumber(), e.getEntryDate(), e.getSourceType(), e.getNarration(), e.getTotal(),
					e.getStatus(), e.getLines().stream().map(l -> new LineView(l.getAccountId(), l.getDebit(), l.getCredit(),
							l.getDescription())).toList());
		}
	}

	public record JournalInput(LocalDate date, String narration, List<PlatformBookService.JournalLine> lines) {
	}

	public record Reversal(LocalDate date, String reason) {
	}

	public record GrantView(Long id, Integer businessId, String reason, String grantedBy, Instant expiresAt) {
		static GrantView of(SupportGrant g) {
			return new GrantView(g.getId(), g.getBusinessId(), g.getReason(), g.getGrantedByName(), g.getExpiresAt());
		}
	}

	@GetMapping("/me")
	public Map<String, Object> me() {
		return Map.of("userName", String.valueOf(ErpContextHolder.current().userName()),
				"permissions", access.permissions(ErpContextHolder.current()), "catalogue", PlatformPermissions.CATALOGUE);
	}

	@GetMapping("/users")
	public List<PlatformAccess.PlatformUser> users() {
		return access.users();
	}

	@PutMapping("/users/{userId}/permissions/{permission}")
	public Set<String> give(@PathVariable Long userId, @PathVariable String permission) {
		access.grant(userId, permission, true);
		return held(userId);
	}

	@DeleteMapping("/users/{userId}/permissions/{permission}")
	public Set<String> take(@PathVariable Long userId, @PathVariable String permission) {
		access.grant(userId, permission, false);
		return held(userId);
	}

	private Set<String> held(Long userId) {
		return access.users().stream().filter(u -> u.userId().equals(userId)).findFirst().map(PlatformAccess.PlatformUser::permissions)
				.orElse(Set.of());
	}

	@GetMapping("/books/accounts")
	public List<AccountView> accounts() {
		return book.accounts().stream().map(AccountView::of).toList();
	}

	@GetMapping("/books/trial-balance")
	public LedgerService.TrialBalance trialBalance(@RequestParam(required = false) LocalDate asOf) {
		return book.trialBalance(asOf);
	}

	@GetMapping("/books/profit-and-loss")
	public StatementService.ProfitAndLoss profitAndLoss(@RequestParam(required = false) LocalDate from,
			@RequestParam(required = false) LocalDate to) {
		return book.profitAndLoss(from, to);
	}

	@GetMapping("/books/journals")
	public List<EntryView> journals(@RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to,
			@RequestParam(defaultValue = "0") int page) {
		return book.journals(from, to, page).stream().map(EntryView::of).toList();
	}

	@PostMapping("/books/journals")
	public EntryView post(@RequestBody JournalInput in) {
		return EntryView.of(book.post(in.date(), in.narration(), in.lines()));
	}

	@PostMapping("/books/journals/{id}/reverse")
	public EntryView reverse(@PathVariable Long id, @RequestBody Reversal r) {
		return EntryView.of(book.reverse(id, r.date(), r.reason()));
	}

	@GetMapping("/reports/businesses")
	public List<Map<String, Object>> businesses(@RequestParam(required = false) String q,
			@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer count,
			@RequestParam(required = false) Integer size, jakarta.servlet.http.HttpServletResponse response) {
		// Lylac-One (ADR 0050): every business was returned; q keeps the names that hold it, and with
		// page, count or size one page of them (200 by default). The total goes in X-Total-Count.
		List<Map<String, Object>> all = reports.businesses();
		if (q != null && !q.isBlank()) {
			String wanted = q.trim().toLowerCase(java.util.Locale.ROOT);
			all = all.stream().filter(b -> String.valueOf(b.getOrDefault("legal_name", "")).toLowerCase(java.util.Locale.ROOT)
					.contains(wanted)).toList();
		}
		if (page == null && count == null && size == null) {
			com.lylac.erp.common.web.ErpPaging.total(response, all.size());
			return all;
		}
		return com.lylac.erp.common.web.ErpPaging.slice(all, com.lylac.erp.common.web.ErpPaging.pageable(com.lylac.erp.common.web.ErpPaging.Request.of(page, count, size, null, null), 200, null), response);
	}

	@GetMapping("/reports/overview")
	public Map<String, Object> overview() {
		return reports.overview();
	}

	@GetMapping("/support/grants")
	public List<GrantView> openGrants() {
		return support.open().stream().map(GrantView::of).toList();
	}

	@GetMapping("/support/{businessId}/trial-balance")
	public LedgerService.TrialBalance supportTrialBalance(@PathVariable Integer businessId,
			@RequestParam(required = false) LocalDate asOf) {
		return support.trialBalance(businessId, asOf);
	}

	@GetMapping("/support/{businessId}/profit-and-loss")
	public StatementService.ProfitAndLoss supportProfitAndLoss(@PathVariable Integer businessId,
			@RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to) {
		return support.profitAndLoss(businessId, from, to);
	}
}
