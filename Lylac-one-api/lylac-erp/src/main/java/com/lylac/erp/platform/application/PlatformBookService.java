package com.lylac.erp.platform.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.accounting.application.BookService;
import com.lylac.erp.accounting.application.LedgerService;
import com.lylac.erp.accounting.application.PostingService;
import com.lylac.erp.accounting.application.PostingService.Leg;
import com.lylac.erp.accounting.application.PostingService.Posting;
import com.lylac.erp.accounting.application.StatementService;
import com.lylac.erp.accounting.domain.Account;
import com.lylac.erp.accounting.domain.JournalEntry;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.organisation.application.OrganisationService;
import com.salesmanager.core.business.services.user.UserService;
import com.salesmanager.core.model.user.User;

/**
 * Lylac-One's own book (plan V11.1): the same accounting engine as a pharmacy's, with a book owned by
 * the platform (business id 0, owner type PLATFORM) and its own chart. Entries are posted by platform
 * users only, by hand; nothing a pharmacy does ever posts here (baseline 13.10), which both the
 * posting service and the database refuse.
 */
@Service
public class PlatformBookService {

	public record JournalLine(Long accountId, BigDecimal debit, BigDecimal credit, String description) {
	}

	private final BookService books;
	private final PostingService posting;
	private final LedgerService ledger;
	private final StatementService statements;
	private final PlatformAccess access;
	private final UserService users;

	public PlatformBookService(BookService books, PostingService posting, LedgerService ledger,
			StatementService statements, PlatformAccess access, UserService users) {
		this.books = books;
		this.posting = posting;
		this.ledger = ledger;
		this.statements = statements;
		this.access = access;
		this.users = users;
	}

	/** Runs in the platform book: business 0, the platform store standing in as its only branch. */
	private <T> T inBook(Supplier<T> work) {
		ErpContext c = ErpContextHolder.current();
		if (!c.platform()) {
			throw ErpException.notFound("Platform book");
		}
		Integer store;
		try {
			User u = users.getById(c.userId());
			store = OrganisationService.businessOf(u.getMerchantStore()).getId();
		} catch (Exception e) {
			throw new IllegalStateException("Cannot find the platform store", e);
		}
		ErpContext book = new ErpContext(c.userId(), c.userName(), ErpContext.PLATFORM_BUSINESS, store, "PLATFORM", false,
				true, true, Set.of(), Set.of(store));
		return ErpContextHolder.callAs(book, work::get);
	}

	@Transactional
	public List<Account> accounts() {
		access.require(PlatformPermissions.BOOKS_VIEW);
		return inBook(() -> {
			books.book(ErpContext.PLATFORM_BUSINESS);
			return books.accounts(ErpContext.PLATFORM_BUSINESS);
		});
	}

	@Transactional
	public LedgerService.TrialBalance trialBalance(LocalDate asOf) {
		access.require(PlatformPermissions.BOOKS_VIEW);
		return inBook(() -> ledger.trialBalance(ErpContext.PLATFORM_BUSINESS, asOf == null ? LocalDate.now() : asOf, null));
	}

	@Transactional
	public StatementService.ProfitAndLoss profitAndLoss(LocalDate from, LocalDate to) {
		access.require(PlatformPermissions.REPORTS_VIEW);
		LocalDate end = to == null ? LocalDate.now() : to;
		return inBook(() -> statements.profitAndLoss(ErpContext.PLATFORM_BUSINESS, from == null ? end.withDayOfMonth(1) : from,
				end, null));
	}

	@Transactional
	public List<JournalEntry> journals(LocalDate from, LocalDate to, int page) {
		access.require(PlatformPermissions.BOOKS_VIEW);
		LocalDate end = to == null ? LocalDate.now() : to;
		return inBook(() -> posting.list(ErpContext.PLATFORM_BUSINESS, null, from == null ? end.minusMonths(3) : from, end, page));
	}

	@Transactional
	public JournalEntry post(LocalDate date, String narration, List<JournalLine> lines) {
		access.require(PlatformPermissions.BOOKS_POST);
		if (lines == null || lines.size() < 2) {
			throw ErpException.invalid("A journal entry needs at least one debit and one credit");
		}
		if (narration == null || narration.isBlank()) {
			throw ErpException.invalid("Say what the entry is for");
		}
		return inBook(() -> {
			ErpContext c = ErpContextHolder.current();
			books.book(ErpContext.PLATFORM_BUSINESS);
			List<Leg> legs = lines.stream().map(l -> new Leg(null, l.accountId(), nz(l.debit()), nz(l.credit()), null, null,
					l.description())).toList();
			JournalEntry e = posting.post(new Posting(c.branchId(), date, PostingService.PLATFORM_MANUAL, null, null, narration,
					legs));
			e.getLines().size();
			return e;
		});
	}

	@Transactional
	public JournalEntry reverse(Long id, LocalDate date, String reason) {
		access.require(PlatformPermissions.BOOKS_POST);
		return inBook(() -> {
			JournalEntry e = posting.reverse(id, date, reason);
			e.getLines().size();
			return e;
		});
	}

	private static BigDecimal nz(BigDecimal v) {
		return v == null ? BigDecimal.ZERO : v;
	}
}
