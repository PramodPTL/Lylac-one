package com.lylac.erp.payments.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.accounting.application.BookService;
import com.lylac.erp.accounting.application.LedgerService;
import com.lylac.erp.accounting.application.PostingService;
import com.lylac.erp.accounting.application.PostingService.Leg;
import com.lylac.erp.accounting.application.PostingService.Posting;
import com.lylac.erp.accounting.domain.Account;
import com.lylac.erp.accounting.domain.PostingRoles;
import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.numbering.application.NumberingService;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.payments.domain.CashBankAccount;
import com.lylac.erp.payments.domain.CashTransfer;
import com.lylac.erp.payments.infrastructure.CashBankAccountRepository;
import com.lylac.erp.payments.infrastructure.CashTransferRepository;

/**
 * Cash and bank accounts (plan V7.3): each is backed by its own ledger account, so its balance is
 * always the ledger's. Transfers and card/UPI settlements post balanced entries.
 */
@Service
public class CashBankService {

	public record CashBookRow(Long id, String name, String kind, BigDecimal opening, BigDecimal received, BigDecimal paid,
			BigDecimal closing) {
	}

	private final CashBankAccountRepository accounts;
	private final CashTransferRepository transfers;
	private final BookService books;
	private final LedgerService ledger;
	private final PostingService posting;
	private final NumberingService numbering;
	private final OrganisationService organisation;
	private final AuditService audit;

	public CashBankService(CashBankAccountRepository accounts, CashTransferRepository transfers, BookService books,
			LedgerService ledger, PostingService posting, NumberingService numbering, OrganisationService organisation,
			AuditService audit) {
		this.accounts = accounts;
		this.transfers = transfers;
		this.books = books;
		this.ledger = ledger;
		this.posting = posting;
		this.numbering = numbering;
		this.organisation = organisation;
		this.audit = audit;
	}

	/** The business's cash and bank accounts; the drawer, the bank and card/UPI receipts are made on first use. */
	@Transactional
	public List<CashBankAccount> list(Integer businessId) {
		List<CashBankAccount> all = accounts.findByBusinessIdOrderByIdAsc(businessId);
		if (!all.isEmpty()) {
			return all;
		}
		organisation.lockBusiness(businessId);
		all = accounts.findByBusinessIdOrderByIdAsc(businessId);
		if (all.isEmpty()) {
			seed(businessId, "Cash drawer", CashBankAccount.CASH, PostingRoles.CASH);
			seed(businessId, "Bank account", CashBankAccount.BANK, PostingRoles.BANK);
			seed(businessId, "Card and UPI receipts", CashBankAccount.UPI_SETTLEMENT, PostingRoles.CARD_UPI_CLEARING);
			all = accounts.findByBusinessIdOrderByIdAsc(businessId);
		}
		return all;
	}

	private void seed(Integer businessId, String name, String kind, String role) {
		CashBankAccount a = new CashBankAccount();
		a.setBusinessId(businessId);
		a.setName(name);
		a.setKind(kind);
		a.setAccountId(books.accountFor(businessId, role));
		accounts.save(a);
	}

	/** An active cash or bank account of the business. */
	@Transactional
	public CashBankAccount require(Integer businessId, Long id) {
		list(businessId);
		CashBankAccount a = accounts.findByBusinessIdAndId(businessId, id)
				.orElseThrow(() -> ErpException.notFound("Cash or bank account"));
		if (!a.isActive()) {
			throw ErpException.invalid(a.getName() + " is closed");
		}
		return a;
	}

	/** Adds a bank, petty cash or settlement account with its own ledger account, and posts its opening balance. */
	@Transactional
	public CashBankAccount create(String name, String kind, String bankName, String last4, BigDecimal opening,
			Integer homeBranchId) {
		ErpContext c = ErpContextHolder.current();
		list(c.businessId());
		String k = kind == null ? "" : kind.trim().toUpperCase();
		if (!List.of(CashBankAccount.BANK, CashBankAccount.PETTY_CASH, CashBankAccount.UPI_SETTLEMENT, CashBankAccount.CASH)
				.contains(k)) {
			throw ErpException.invalid("Kind must be BANK, PETTY_CASH, UPI_SETTLEMENT or CASH");
		}
		if (name == null || name.isBlank()) {
			throw ErpException.invalid("Give the account a name");
		}
		if (accounts.existsByBusinessIdAndNameIgnoreCase(c.businessId(), name.trim())) {
			throw ErpException.conflict("DUPLICATE_NAME", name.trim() + " already exists");
		}
		if (last4 != null && !last4.isBlank() && !last4.trim().matches("[0-9]{4}")) {
			throw ErpException.invalid("Keep only the last four digits of the account number");
		}
		if (homeBranchId != null) {
			organisation.branch(c.businessId(), homeBranchId);
		}
		List<Account> chart = books.accounts(c.businessId());
		Long assets = chart.stream().filter(a -> "1000".equals(a.getCode())).map(Account::getId).findFirst()
				.orElseThrow(() -> ErpException.conflict("NO_ASSETS_GROUP", "The chart has no assets group 1000"));
		String code = null;
		for (int n = 1130; n < 1200; n++) {
			String candidate = String.valueOf(n);
			if (chart.stream().noneMatch(a -> candidate.equals(a.getCode()))) {
				code = candidate;
				break;
			}
		}
		if (code == null) {
			throw ErpException.conflict("NO_CODE", "No free account code between 1130 and 1199");
		}
		Account ledgerAccount = books.addAccount(code, name.trim(), assets);
		CashBankAccount a = new CashBankAccount();
		a.setBusinessId(c.businessId());
		a.setName(name.trim());
		a.setKind(k);
		a.setAccountId(ledgerAccount.getId());
		a.setBankName(bankName == null || bankName.isBlank() ? null : bankName.trim());
		a.setAccountLast4(last4 == null || last4.isBlank() ? null : last4.trim());
		a.setHomeBranchId(homeBranchId);
		a = accounts.saveAndFlush(a);
		audit.record("CashBankAccount", a.getId(), "CREATE", null, Map.of("name", a.getName(), "kind", k));
		if (opening != null && opening.signum() > 0) {
			setOpening(a.getId(), opening);
		}
		return a;
	}

	/** Posts an account's opening balance, once: debit the account, credit opening balances. */
	@Transactional
	public CashBankAccount setOpening(Long id, BigDecimal amount) {
		ErpContext c = ErpContextHolder.current();
		list(c.businessId());
		CashBankAccount a = accounts.lock(c.businessId(), id).orElseThrow(() -> ErpException.notFound("Cash or bank account"));
		if (a.getOpeningEntryId() != null) {
			throw ErpException.conflict("OPENING_POSTED", "The opening balance of " + a.getName() + " is already posted");
		}
		if (amount == null || amount.signum() <= 0) {
			throw ErpException.invalid("The opening balance must be more than 0");
		}
		BigDecimal value = PostingService.money(amount);
		String text = "Opening balance of " + a.getName();
		a.setOpeningBalance(value);
		a.setOpeningEntryId(posting.post(new Posting(null, null, "CASH_BANK_OPENING", a.getId(), "cashbank-opening:" + a.getId(),
				text, List.of(new Leg(null, a.getAccountId(), value, BigDecimal.ZERO, null, null, text),
						Leg.credit(PostingRoles.OPENING_BALANCE, value, text)))).getId());
		return a;
	}

	/**
	 * Moves money between two accounts. From card and UPI receipts it is a settlement: the bank gets the
	 * amount less the provider's charges, which go to payment gateway charges.
	 */
	@Transactional
	public CashTransfer transfer(Long fromId, Long toId, BigDecimal amount, BigDecimal charges, LocalDate date,
			String reference) {
		ErpContext c = ErpContextHolder.current();
		CashBankAccount from = require(c.businessId(), fromId);
		CashBankAccount to = require(c.businessId(), toId);
		if (from.getId().equals(to.getId())) {
			throw ErpException.invalid("Choose two different accounts");
		}
		BigDecimal value = PostingService.money(amount == null ? BigDecimal.ZERO : amount);
		BigDecimal fee = PostingService.money(charges == null ? BigDecimal.ZERO : charges);
		if (value.signum() <= 0) {
			throw ErpException.invalid("The amount must be more than 0");
		}
		boolean settlement = CashBankAccount.UPI_SETTLEMENT.equals(from.getKind());
		if (fee.signum() < 0 || (fee.signum() > 0 && !settlement) || fee.compareTo(value) >= 0) {
			throw ErpException.invalid("Charges apply only to a card or UPI settlement and must be less than the amount");
		}
		LocalDate day = date == null ? LocalDate.now() : date;
		CashTransfer t = new CashTransfer();
		t.setBusinessId(c.businessId());
		t.setBranchId(c.branchId());
		t.setNumber(numbering.next("CT", day));
		t.setKind(settlement ? CashTransfer.SETTLEMENT : CashTransfer.TRANSFER);
		t.setFromAccountId(from.getId());
		t.setToAccountId(to.getId());
		t.setAmount(value);
		t.setCharges(fee);
		t.setTransferDate(day);
		t.setReference(reference == null || reference.isBlank() ? null : reference.trim());
		t = transfers.saveAndFlush(t);
		String text = (settlement ? "Settlement " : "Transfer ") + t.getNumber() + ": " + from.getName() + " to " + to.getName();
		List<Leg> legs = new ArrayList<>();
		legs.add(new Leg(null, to.getAccountId(), value.subtract(fee), BigDecimal.ZERO, null, null, text));
		if (fee.signum() > 0) {
			legs.add(Leg.debit(PostingRoles.GATEWAY_CHARGES, fee, text + " (charges)"));
		}
		legs.add(new Leg(null, from.getAccountId(), BigDecimal.ZERO, value, null, null, text));
		t.setJournalEntryId(posting.post(new Posting(null, day, "CASH_TRANSFER", t.getId(), "cash-transfer:" + t.getId(), text,
				legs)).getId());
		audit.record("CashTransfer", t.getId(), "POST", null, Map.of("number", t.getNumber(), "amount", value, "charges", fee));
		return t;
	}

	/** One page of the business's transfers, newest first (100 a page by default). */
	@Transactional(readOnly = true)
	public org.springframework.data.domain.Page<CashTransfer> transfersPage(Integer businessId, com.lylac.erp.common.web.ErpPaging.Request request) {
		return transfers.page(businessId, com.lylac.erp.common.web.ErpPaging.pageable(request, 100, com.lylac.erp.common.web.ErpPaging.Sorts.by("date", org.springframework.data.domain.Sort.Direction.DESC, "transferDate")
				.and("amount", "amount")));
	}

	@Transactional(readOnly = true)
	public List<CashTransfer> transfers(Integer businessId) {
		return transfers.recent(businessId, PageRequest.of(0, 100));
	}

	/** Cash and bank book (plan V7.8): each account's opening, money in, money out and closing for the dates. */
	@Transactional
	public List<CashBookRow> cashBook(Integer businessId, LocalDate from, LocalDate to) {
		LocalDate t = to == null ? LocalDate.now() : to;
		LocalDate f = from == null ? t.withDayOfMonth(1) : from;
		List<CashBookRow> rows = new ArrayList<>();
		for (CashBankAccount a : list(businessId)) {
			LedgerService.Ledger l = ledger.ledger(businessId, a.getAccountId(), f, t, null);
			BigDecimal in = l.rows().stream().map(LedgerService.LedgerRow::debit).reduce(BigDecimal.ZERO, BigDecimal::add);
			BigDecimal out = l.rows().stream().map(LedgerService.LedgerRow::credit).reduce(BigDecimal.ZERO, BigDecimal::add);
			rows.add(new CashBookRow(a.getId(), a.getName(), a.getKind(), l.opening(), in, out, l.closing()));
		}
		return rows;
	}
}
