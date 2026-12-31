package com.lylac.erp.accounting.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.accounting.domain.Account;
import com.lylac.erp.accounting.domain.AccountingBook;
import com.lylac.erp.accounting.infrastructure.AccountRepository;
import com.lylac.erp.accounting.infrastructure.LedgerQuery;
import com.lylac.erp.common.error.ErpException;

/**
 * Trial balance and account ledger (plan V3.6), optionally for one branch
 * (D24).
 */
@Service
public class LedgerService {

	public record TrialBalanceRow(Long accountId, String code, String name, String type, BigDecimal debit,
			BigDecimal credit, BigDecimal balanceDebit, BigDecimal balanceCredit) {
	}

	public record TrialBalance(LocalDate asOf, Integer branchId, List<TrialBalanceRow> rows, BigDecimal totalDebit,
			BigDecimal totalCredit) {
		public boolean balanced() {
			return totalDebit.compareTo(totalCredit) == 0;
		}
	}

	public record LedgerRow(Long entryId, String number, LocalDate date, String sourceType, String narration,
			Integer branchId, BigDecimal debit, BigDecimal credit, BigDecimal balance, String description) {
	}

	public record Ledger(Long accountId, String code, String name, LocalDate from, LocalDate to, BigDecimal opening,
			List<LedgerRow> rows, BigDecimal closing) {
	}

	private final BookService books;
	private final AccountRepository accounts;
	private final LedgerQuery query;

	public LedgerService(BookService books, AccountRepository accounts, LedgerQuery query) {
		this.books = books;
		this.accounts = accounts;
		this.query = query;
	}

	@Transactional
	public TrialBalance trialBalance(Integer businessId, LocalDate asOf, Integer branchId) {
		AccountingBook book = books.book(businessId);
		LocalDate day = asOf == null ? LocalDate.now() : asOf;
		Map<Long, LedgerQuery.AccountTotal> totals = query.totals(businessId, book.getId(), null, day, branchId)
				.stream()
				.collect(Collectors.toMap(LedgerQuery.AccountTotal::accountId, Function.identity()));
		List<TrialBalanceRow> rows = new ArrayList<>();
		BigDecimal td = BigDecimal.ZERO;
		BigDecimal tc = BigDecimal.ZERO;
		for (Account a : accounts.findByBusinessIdAndBookIdOrderByCodeAsc(businessId, book.getId())) {
			LedgerQuery.AccountTotal t = totals.get(a.getId());
			if (t == null || a.isGroup()) {
				continue;
			}
			BigDecimal net = t.debit().subtract(t.credit());
			BigDecimal bd = net.signum() > 0 ? net : BigDecimal.ZERO;
			BigDecimal bc = net.signum() < 0 ? net.negate() : BigDecimal.ZERO;
			td = td.add(bd);
			tc = tc.add(bc);
			rows.add(new TrialBalanceRow(a.getId(), a.getCode(), a.getName(), a.getType().name(), t.debit(), t.credit(),
					bd, bc));
		}
		return new TrialBalance(day, branchId, rows, td, tc);
	}

	/**
	 * A party's statement on the account a posting role points at (a supplier on
	 * PAYABLE, a customer on
	 * RECEIVABLE). The balance is shown in the account's natural direction: what is
	 * owed.
	 */
	@Transactional
	public Ledger partyLedger(Integer businessId, String role, String partyType, Long partyId) {
		// AccountingBook book = books.book(businessId);
		Long accountId = books.accountFor(businessId, role);
		Account a = accounts.findByBusinessIdAndId(businessId, accountId).orElseThrow();
		boolean debitNature = a.getType().debitNature();
		BigDecimal running = BigDecimal.ZERO;
		List<LedgerRow> rows = new ArrayList<>();
		LocalDate first = null;
		for (LedgerQuery.LedgerLine l : query.partyLines(businessId, accountId, partyType, partyId, 5000)) {
			first = first == null ? l.entryDate() : first;
			running = running.add(debitNature ? l.debit().subtract(l.credit()) : l.credit().subtract(l.debit()));
			rows.add(new LedgerRow(l.entryId(), l.number(), l.entryDate(), l.sourceType(), l.narration(), l.branchId(),
					l.debit(), l.credit(), running, l.description()));
		}
		return new Ledger(a.getId(), a.getCode(), a.getName(), first, LocalDate.now(), BigDecimal.ZERO, rows, running);
	}

	/**
	 * Balance per party on a role's account, in the account's natural direction.
	 */
	@Transactional
	public Map<Long, BigDecimal> partyBalances(Integer businessId, String role, String partyType) {
		Long accountId = books.accountFor(businessId, role);
		Account a = accounts.findByBusinessIdAndId(businessId, accountId).orElseThrow();
		Map<Long, BigDecimal> creditMinusDebit = query.partyBalances(businessId, accountId, partyType);
		if (a.getType().debitNature()) {
			creditMinusDebit.replaceAll((k, v) -> v.negate());
		}
		return creditMinusDebit;
	}

	@Transactional
	public Ledger ledger(Integer businessId, Long accountId, LocalDate from, LocalDate to, Integer branchId) {
		AccountingBook book = books.book(businessId);
		Account a = accounts.findByBusinessIdAndId(businessId, accountId)
				.filter(x -> x.getBookId().equals(book.getId()))
				.orElseThrow(() -> ErpException.notFound("Account"));
		LocalDate end = to == null ? LocalDate.now() : to;
		LocalDate start = from == null ? end.withDayOfMonth(1) : from;
		boolean debitNature = a.getType().debitNature();
		BigDecimal opening = query.totals(businessId, book.getId(), null, start.minusDays(1), branchId).stream()
				.filter(t -> t.accountId().equals(accountId)).findFirst()
				.map(t -> debitNature ? t.debit().subtract(t.credit()) : t.credit().subtract(t.debit()))
				.orElse(BigDecimal.ZERO);
		BigDecimal running = opening;
		List<LedgerRow> rows = new ArrayList<>();
		for (LedgerQuery.LedgerLine l : query.lines(businessId, book.getId(), accountId, start, end, branchId, 2000)) {
			running = running.add(debitNature ? l.debit().subtract(l.credit()) : l.credit().subtract(l.debit()));
			rows.add(new LedgerRow(l.entryId(), l.number(), l.entryDate(), l.sourceType(), l.narration(), l.branchId(),
					l.debit(), l.credit(), running, l.description()));
		}
		return new Ledger(a.getId(), a.getCode(), a.getName(), start, end, opening, rows, running);
	}

	/** As {@link #roleMovement}, for the entries posted under one GST registration. */
	@Transactional
	public BigDecimal[] roleMovementOfRegistration(Integer businessId, String role, LocalDate from, LocalDate to,
			Long registrationId) {
		AccountingBook book = books.book(businessId);
		Long accountId = books.rules(businessId).stream().filter(r -> r.getRole().equals(role))
				.map(com.lylac.erp.accounting.domain.PostingRule::getAccountId).findFirst().orElse(null);
		if (accountId == null) {
			return new BigDecimal[] { BigDecimal.ZERO, BigDecimal.ZERO };
		}
		return query.registrationTotals(businessId, book.getId(), from, to, registrationId).stream()
				.filter(t -> t.accountId().equals(accountId))
				.findFirst().map(t -> new BigDecimal[] { t.debit(), t.credit() })
				.orElse(new BigDecimal[] { BigDecimal.ZERO, BigDecimal.ZERO });
	}

	/**
	 * Debits and credits posted to the account a role points at between two dates
	 * (both included), for the
	 * business or one branch; zeros when the business's chart has no such role (for
	 * example output GST on
	 * the composition scheme).
	 */
	@Transactional
	public BigDecimal[] roleMovement(Integer businessId, String role, LocalDate from, LocalDate to, Integer branchId) {
		AccountingBook book = books.book(businessId);
		Long accountId = books.rules(businessId).stream().filter(r -> r.getRole().equals(role))
				.map(com.lylac.erp.accounting.domain.PostingRule::getAccountId).findFirst().orElse(null);
		if (accountId == null) {
			return new BigDecimal[] { BigDecimal.ZERO, BigDecimal.ZERO };
		}
		return query.totals(businessId, book.getId(), from, to, branchId).stream()
				.filter(t -> t.accountId().equals(accountId))
				.findFirst().map(t -> new BigDecimal[] { t.debit(), t.credit() })
				.orElse(new BigDecimal[] { BigDecimal.ZERO, BigDecimal.ZERO });
	}
}
