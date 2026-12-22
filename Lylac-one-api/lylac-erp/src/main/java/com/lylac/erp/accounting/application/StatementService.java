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
import com.lylac.erp.accounting.domain.AccountType;
import com.lylac.erp.accounting.domain.AccountingBook;
import com.lylac.erp.accounting.infrastructure.AccountRepository;
import com.lylac.erp.accounting.infrastructure.LedgerQuery;

/**
 * Profit and loss and balance sheet (plan V7.8), from the journal lines alone, for the business or one
 * branch (D24). The balance sheet carries the year's profit not yet closed into retained earnings.
 */
@Service
public class StatementService {

	public record Row(Long accountId, String code, String name, BigDecimal amount) {
	}

	public record Section(String type, List<Row> rows, BigDecimal total) {
	}

	public record ProfitAndLoss(LocalDate from, LocalDate to, Integer branchId, Section income, Section expenses,
			BigDecimal netProfit) {
	}

	public record BalanceSheet(LocalDate asOf, Integer branchId, Section assets, Section liabilities, Section equity,
			BigDecimal profitNotYetClosed, BigDecimal totalLiabilitiesAndEquity, boolean balanced) {
	}

	private final BookService books;
	private final AccountRepository accounts;
	private final LedgerQuery query;

	public StatementService(BookService books, AccountRepository accounts, LedgerQuery query) {
		this.books = books;
		this.accounts = accounts;
		this.query = query;
	}

	@Transactional
	public ProfitAndLoss profitAndLoss(Integer businessId, LocalDate from, LocalDate to, Integer branchId) {
		AccountingBook book = books.book(businessId);
		LocalDate t = to == null ? LocalDate.now() : to;
		LocalDate f = from == null ? t.withDayOfMonth(1) : from;
		Map<Long, LedgerQuery.AccountTotal> totals = totals(businessId, book, f, t, branchId);
		List<Account> chart = accounts.findByBusinessIdAndBookIdOrderByCodeAsc(businessId, book.getId());
		Section income = section(AccountType.INCOME, chart, totals);
		Section expenses = section(AccountType.EXPENSE, chart, totals);
		return new ProfitAndLoss(f, t, branchId, income, expenses, income.total().subtract(expenses.total()));
	}

	@Transactional
	public BalanceSheet balanceSheet(Integer businessId, LocalDate asOf, Integer branchId) {
		AccountingBook book = books.book(businessId);
		LocalDate day = asOf == null ? LocalDate.now() : asOf;
		Map<Long, LedgerQuery.AccountTotal> totals = totals(businessId, book, null, day, branchId);
		List<Account> chart = accounts.findByBusinessIdAndBookIdOrderByCodeAsc(businessId, book.getId());
		Section assets = section(AccountType.ASSET, chart, totals);
		Section liabilities = section(AccountType.LIABILITY, chart, totals);
		Section equity = section(AccountType.EQUITY, chart, totals);
		BigDecimal profit = section(AccountType.INCOME, chart, totals).total()
				.subtract(section(AccountType.EXPENSE, chart, totals).total());
		BigDecimal right = liabilities.total().add(equity.total()).add(profit);
		return new BalanceSheet(day, branchId, assets, liabilities, equity, profit, right,
				assets.total().compareTo(right) == 0);
	}

	private Map<Long, LedgerQuery.AccountTotal> totals(Integer businessId, AccountingBook book, LocalDate from,
			LocalDate to, Integer branchId) {
		return query.totals(businessId, book.getId(), from, to, branchId).stream()
				.collect(Collectors.toMap(LedgerQuery.AccountTotal::accountId, Function.identity()));
	}

	/** Accounts of one class with a balance, signed so that each class's normal side is positive. */
	private static Section section(AccountType type, List<Account> chart, Map<Long, LedgerQuery.AccountTotal> totals) {
		List<Row> rows = new ArrayList<>();
		BigDecimal sum = BigDecimal.ZERO;
		for (Account a : chart) {
			LedgerQuery.AccountTotal t = totals.get(a.getId());
			if (a.getType() != type || a.isGroup() || t == null) {
				continue;
			}
			BigDecimal amount = type.debitNature() ? t.debit().subtract(t.credit()) : t.credit().subtract(t.debit());
			if (amount.signum() != 0) {
				rows.add(new Row(a.getId(), a.getCode(), a.getName(), amount));
				sum = sum.add(amount);
			}
		}
		return new Section(type.name(), rows, sum);
	}
}
