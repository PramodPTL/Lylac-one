package com.lylac.erp.imports.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.lylac.erp.accounting.application.BookService;
import com.lylac.erp.accounting.application.PostingService;
import com.lylac.erp.accounting.application.PostingService.Leg;
import com.lylac.erp.accounting.application.PostingService.Posting;
import com.lylac.erp.accounting.domain.Account;
import com.lylac.erp.accounting.domain.PostingRoles;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.payments.application.CashBankService;
import com.lylac.erp.payments.domain.CashBankAccount;

/**
 * Balances of ledger accounts on the first day (V9.5), posted as one journal entry; any difference
 * between debits and credits goes to opening balances. Customers, suppliers, stock and cash or bank
 * accounts have their own openings, so their accounts are refused here.
 */
@Component
public class OpeningBalanceImporter implements Importer {

	private final BookService books;
	private final PostingService posting;
	private final CashBankService cashBank;

	public OpeningBalanceImporter(BookService books, PostingService posting, CashBankService cashBank) {
		this.books = books;
		this.posting = posting;
		this.cashBank = cashBank;
	}

	@Override
	public String kind() {
		return "OPENING_BALANCES";
	}

	@Override
	public List<String> required() {
		return List.of("account_code");
	}

	@Override
	public List<String> columns() {
		return List.of("account_code", "debit", "credit", "narration");
	}

	private record Line(Long accountId, BigDecimal debit, BigDecimal credit, String narration) {
	}

	@Override
	public List<RowError> check(List<Map<String, String>> rows) {
		List<RowError> errors = new ArrayList<>();
		Map<String, Account> accounts = accounts();
		Set<Long> cash = cashAccounts();
		Set<Long> seen = new HashSet<>();
		for (int i = 0; i < rows.size(); i++) {
			Cells r = new Cells(rows.get(i), i + 2, errors);
			Line l = parse(r, accounts, cash);
			if (l.accountId() != null && !seen.add(l.accountId())) {
				r.error("account_code", "appears twice in the file");
			}
		}
		return errors;
	}

	@Override
	public String commit(Long jobId, List<Map<String, String>> rows) {
		Map<String, Account> accounts = accounts();
		Set<Long> cash = cashAccounts();
		List<RowError> ignored = new ArrayList<>();
		List<Leg> legs = new ArrayList<>();
		BigDecimal debits = BigDecimal.ZERO, credits = BigDecimal.ZERO;
		for (int i = 0; i < rows.size(); i++) {
			Line l = parse(new Cells(rows.get(i), i + 2, ignored), accounts, cash);
			String text = l.narration() == null ? "Opening balance" : l.narration();
			legs.add(new Leg(null, l.accountId(), nz(l.debit()), nz(l.credit()), null, null, text));
			debits = debits.add(nz(l.debit()));
			credits = credits.add(nz(l.credit()));
		}
		BigDecimal difference = debits.subtract(credits);
		if (difference.signum() > 0) {
			legs.add(Leg.credit(PostingRoles.OPENING_BALANCE, difference, "Opening balances (difference)"));
		} else if (difference.signum() < 0) {
			legs.add(Leg.debit(PostingRoles.OPENING_BALANCE, difference.negate(), "Opening balances (difference)"));
		}
		posting.post(new Posting(null, LocalDate.now(), "OPENING_IMPORT", jobId, "import:" + jobId,
				"Opening balances imported", legs));
		return rows.size() + " account balances posted; debits " + debits.setScale(2) + ", credits " + credits.setScale(2);
	}

	private Map<String, Account> accounts() {
		Map<String, Account> byCode = new HashMap<>();
		for (Account a : books.accounts(ErpContextHolder.current().businessId())) {
			byCode.put(a.getCode(), a);
		}
		return byCode;
	}

	private Set<Long> cashAccounts() {
		Set<Long> ids = new HashSet<>();
		for (CashBankAccount a : cashBank.list(ErpContextHolder.current().businessId())) {
			ids.add(a.getAccountId());
		}
		return ids;
	}

	private static Line parse(Cells r, Map<String, Account> accounts, Set<Long> cash) {
		String code = r.required("account_code", 20);
		Long accountId = null;
		if (code != null) {
			Account a = accounts.get(code);
			if (a == null) {
				r.error("account_code", "is not an account in your chart: " + code);
			} else if (a.isGroup() || !a.isActive()) {
				r.error("account_code", code + " " + a.getName() + " is a group or inactive account");
			} else if (a.getControlRole() != null) {
				r.error("account_code", code + " " + a.getName()
						+ " is kept by documents; import customers, suppliers or opening stock instead");
			} else if (cash.contains(a.getId())) {
				r.error("account_code", code + " " + a.getName()
						+ " is a cash or bank account; set its opening balance on the Money screen");
			} else {
				accountId = a.getId();
			}
		}
		BigDecimal debit = r.money("debit", false);
		BigDecimal credit = r.money("credit", false);
		boolean d = debit != null && debit.signum() > 0, c = credit != null && credit.signum() > 0;
		if (d == c) {
			r.error("debit", "or credit: give one of them, more than 0");
		}
		return new Line(accountId, debit, credit, r.optional("narration", 200));
	}

	private static BigDecimal nz(BigDecimal v) {
		return v == null ? BigDecimal.ZERO : v;
	}
}
