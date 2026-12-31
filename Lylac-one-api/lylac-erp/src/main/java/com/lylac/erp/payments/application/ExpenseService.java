package com.lylac.erp.payments.application;

import java.math.BigDecimal;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.lylac.erp.accounting.application.BookService;
import com.lylac.erp.accounting.application.PostingService;
import com.lylac.erp.accounting.application.PostingService.Leg;
import com.lylac.erp.accounting.application.PostingService.Posting;
import com.lylac.erp.accounting.domain.Account;
import com.lylac.erp.accounting.domain.AccountType;
import com.lylac.erp.accounting.domain.PostingRoles;
import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.gst.application.GstCalculator;
import com.lylac.erp.gst.application.GstPostingLegs;
import com.lylac.erp.gst.application.GstService;
import com.lylac.erp.gst.domain.TaxSnapshot;
import com.lylac.erp.numbering.application.NumberingService;
import com.lylac.erp.organisation.application.GstinValidator;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.BusinessSettings;
import com.lylac.erp.organisation.domain.GstScheme;
import com.lylac.erp.payments.domain.CashBankAccount;
import com.lylac.erp.payments.domain.Expense;
import com.lylac.erp.payments.domain.ExpenseCategory;
import com.lylac.erp.payments.domain.ExpenseReceipt;
import com.lylac.erp.payments.domain.RecurringExpense;
import com.lylac.erp.payments.infrastructure.ExpenseCategoryRepository;
import com.lylac.erp.payments.infrastructure.ExpenseReceiptRepository;
import com.lylac.erp.payments.infrastructure.ExpenseRepository;
import com.lylac.erp.payments.infrastructure.RecurringExpenseRepository;

/**
 * Expenses (plan V7.5): categories mapped to expense accounts, input GST claimed when the bill carries
 * the supplier's GSTIN and the business is on the regular scheme, paid at once or owed and paid later,
 * receipts kept privately, monthly recurring expenses recorded by a daily job, and an approval hook.
 */
@Service
public class ExpenseService {

	private static final Logger LOG = LoggerFactory.getLogger(ExpenseService.class);
	private static final Set<String> RECEIPT_TYPES = Set.of("application/pdf", "image/jpeg", "image/png");
	private static final int MAX_RECEIPT = 5 * 1024 * 1024;

	public record ExpenseInput(LocalDate expenseDate, Long categoryId, String payee, String description,
			String supplierGstin, String supplierState, BigDecimal taxableAmount, BigDecimal gstRate,
			Long paidFromAccountId, String paymentReference, String idempotencyKey) {
	}

	public record RecurringInput(Long categoryId, String payee, String description, String supplierGstin,
			String supplierState, BigDecimal taxableAmount, BigDecimal gstRate, Long paidFromAccountId, int dayOfMonth,
			LocalDate firstDate) {
	}

	private final ExpenseRepository expenses;
	private final ExpenseCategoryRepository categories;
	private final RecurringExpenseRepository recurring;
	private final ExpenseReceiptRepository receipts;
	private final CashBankService cashBank;
	private final BookService books;
	private final GstService gst;
	private final PostingService posting;
	private final NumberingService numbering;
	private final OrganisationService organisation;
	private final AuditService audit;
	private final ObjectProvider<ExpenseApprovalPolicy> approval;
	private final TransactionTemplate tx;
	private final boolean jobsEnabled;

	public ExpenseService(ExpenseRepository expenses, ExpenseCategoryRepository categories,
			RecurringExpenseRepository recurring, ExpenseReceiptRepository receipts, CashBankService cashBank,
			BookService books, GstService gst, PostingService posting, NumberingService numbering,
			OrganisationService organisation, AuditService audit, ObjectProvider<ExpenseApprovalPolicy> approval,
			PlatformTransactionManager transactionManager, @Value("${lylac.erp.jobs.enabled:true}") boolean jobsEnabled) {
		this.expenses = expenses;
		this.categories = categories;
		this.recurring = recurring;
		this.receipts = receipts;
		this.cashBank = cashBank;
		this.books = books;
		this.gst = gst;
		this.posting = posting;
		this.numbering = numbering;
		this.organisation = organisation;
		this.audit = audit;
		this.approval = approval;
		this.tx = new TransactionTemplate(transactionManager);
		this.jobsEnabled = jobsEnabled;
	}

	// ---------------------------------------------------------------- categories

	/** The business's categories; rent, salaries, electricity and other expenses are made on first use. */
	@Transactional
	public List<ExpenseCategory> categories(Integer businessId) {
		List<ExpenseCategory> all = categories.findByBusinessIdOrderByNameAsc(businessId);
		if (!all.isEmpty()) {
			return all;
		}
		organisation.lockBusiness(businessId);
		all = categories.findByBusinessIdOrderByNameAsc(businessId);
		if (all.isEmpty()) {
			List<Account> chart = books.accounts(businessId);
			for (String[] seed : new String[][] { { "Rent", "5400" }, { "Salaries and wages", "5410" },
					{ "Electricity", "5420" }, { "Other expenses", "5430" } }) {
				chart.stream().filter(a -> seed[1].equals(a.getCode())).findFirst().ifPresent(a -> {
					ExpenseCategory cat = new ExpenseCategory();
					cat.setBusinessId(businessId);
					cat.setName(seed[0]);
					cat.setAccountId(a.getId());
					categories.save(cat);
				});
			}
			all = categories.findByBusinessIdOrderByNameAsc(businessId);
		}
		return all;
	}

	/**
	 * Adds a category; without an account its expenses post to other expenses. A name is taken whatever its
	 * capitals and spaces, and the business is locked so that two people cannot add the same one at once.
	 */
	@Transactional
	public ExpenseCategory addCategory(String name, Long accountId) {
		ErpContext c = ErpContextHolder.current();
		String clean = oneSpaced(name);
		if (clean.isEmpty()) {
			throw ErpException.invalid("Give the category a name");
		}
		if (clean.length() > 80) {
			throw ErpException.invalid("A category name can have at most 80 characters");
		}
		organisation.lockBusiness(c.businessId());
		categories(c.businessId());
		Long chosen = accountId == null ? books.accountFor(c.businessId(), PostingRoles.GENERAL_EXPENSE) : accountId;
		Account a = books.accounts(c.businessId()).stream().filter(x -> x.getId().equals(chosen)).findFirst()
				.orElseThrow(() -> ErpException.notFound("Account"));
		if (a.getType() != AccountType.EXPENSE || a.isGroup() || !a.isActive()) {
			throw ErpException.invalid("Choose an active expense account");
		}
		if (categories.findByBusinessIdOrderByNameAsc(c.businessId()).stream()
				.anyMatch(x -> oneSpaced(x.getName()).equalsIgnoreCase(clean))) {
			throw ErpException.conflict("DUPLICATE_NAME", clean + " already exists");
		}
		ExpenseCategory cat = new ExpenseCategory();
		cat.setBusinessId(c.businessId());
		cat.setName(clean);
		cat.setAccountId(a.getId());
		return categories.save(cat);
	}

	/** Without spaces around it, and with one space between words. */
	private static String oneSpaced(String name) {
		return name == null ? "" : name.replaceAll("(?U)\\s+", " ").strip();
	}

	// ---------------------------------------------------------------- expenses

	/** Records an expense; it posts at once unless the approval hook holds it. Replays of a key return the first. */
	@Transactional
	public Expense record(ExpenseInput in) {
		ErpContext c = ErpContextHolder.current();
		String key = in.idempotencyKey() == null || in.idempotencyKey().isBlank() ? null : in.idempotencyKey().trim();
		if (key != null) {
			Expense done = expenses.findByBusinessIdAndIdempotencyKey(c.businessId(), key).orElse(null);
			if (done != null) {
				return done;
			}
		}
		ExpenseCategory cat = category(c.businessId(), in.categoryId());
		if (in.payee() == null || in.payee().isBlank()) {
			throw ErpException.invalid("Who was paid?");
		}
		BigDecimal taxable = PostingService.money(in.taxableAmount() == null ? BigDecimal.ZERO : in.taxableAmount());
		BigDecimal rate = in.gstRate() == null ? BigDecimal.ZERO : in.gstRate();
		if (taxable.signum() <= 0) {
			throw ErpException.invalid("The amount must be more than 0");
		}
		if (rate.signum() < 0 || rate.compareTo(BigDecimal.valueOf(40)) > 0) {
			throw ErpException.invalid("GST rate must be between 0 and 40 percent");
		}
		String gstin = in.supplierGstin() == null || in.supplierGstin().isBlank() ? null : in.supplierGstin().trim().toUpperCase();
		if (gstin != null && !GstinValidator.isValid(gstin)) {
			throw ErpException.invalid("That GSTIN is not valid");
		}
		LocalDate day = in.expenseDate() == null ? LocalDate.now() : in.expenseDate();
		BusinessSettings s = organisation.requireSettings(c.businessId());
		String branchState = gst.branchState(c.businessId(), c.branchId(), s);
		String supplierState = gstin != null ? gstin.substring(0, 2)
				: in.supplierState() == null || in.supplierState().isBlank() ? null : in.supplierState().trim();
		TaxSnapshot t = GstCalculator.calculate(new GstCalculator.Input(null, taxable, rate, BigDecimal.ZERO,
				rate.signum() == 0 ? "NIL" : "TAXABLE", supplierState == null ? branchState : supplierState, branchState, false,
				GstCalculator.Mode.EXCLUSIVE));
		CashBankAccount paidFrom = in.paidFromAccountId() == null ? null : cashBank.require(c.businessId(), in.paidFromAccountId());

		Expense e = new Expense();
		e.setBusinessId(c.businessId());
		e.setBranchId(c.branchId());
		e.setNumber(numbering.next("EXP", day));
		e.setExpenseDate(day);
		e.setCategoryId(cat.getId());
		e.setPayee(in.payee().trim());
		e.setDescription(in.description() == null || in.description().isBlank() ? null : in.description().trim());
		e.setSupplierGstin(gstin);
		e.setSupplierState(supplierState);
		e.setTaxableAmount(taxable);
		e.setGstRate(rate);
		e.setCgst(t.getCgst());
		e.setSgst(t.getSgst());
		e.setIgst(t.getIgst());
		e.setGstClaimed(gstin != null && t.tax().signum() > 0 && s.getGstScheme() == GstScheme.REGULAR);
		// claimed input tax needs the branch's registration (GST fix plan phase 3)
		var registration = (e.isGstClaimed() ? organisation.documentRegistration(c.businessId(), c.branchId(), day)
				: organisation.branchRegistration(c.businessId(), c.branchId())).orElse(null);
		if (registration != null) {
			e.setRegistrationId(registration.getId());
			e.setOwnGstin(registration.getGstin());
		}
		e.setTotal(t.total());
		e.setPaidFromAccountId(paidFrom == null ? null : paidFrom.getId());
		e.setPaidDate(paidFrom == null ? null : day);
		e.setPaymentReference(in.paymentReference() == null || in.paymentReference().isBlank() ? null : in.paymentReference().trim());
		e.setIdempotencyKey(key);
		e.setRecordedBy(c.userId());
		ExpenseApprovalPolicy policy = approval.getIfAvailable();
		boolean hold = policy != null && policy.needsApproval(e);
		e.setStatus(hold ? Expense.PENDING_APPROVAL : Expense.POSTED);
		e = expenses.saveAndFlush(e);
		if (!hold) {
			post(e, cat, paidFrom);
		}
		audit.record("Expense", e.getId(), hold ? "HOLD" : "RECORD", null,
				Map.of("number", e.getNumber(), "total", e.getTotal(), "payee", e.getPayee()));
		return e;
	}

	/** Approves an expense the hook held, and posts it. */
	@Transactional
	public Expense approve(Long id) {
		ErpContext c = ErpContextHolder.current();
		Expense e = lock(c, id);
		if (!Expense.PENDING_APPROVAL.equals(e.getStatus())) {
			throw ErpException.conflict("NOT_PENDING", "Expense " + e.getNumber() + " is not waiting for approval");
		}
		e.setStatus(Expense.POSTED);
		post(e, category(c.businessId(), e.getCategoryId()),
				e.getPaidFromAccountId() == null ? null : cashBank.require(c.businessId(), e.getPaidFromAccountId()));
		audit.record("Expense", e.getId(), "APPROVE", null, Map.of("number", e.getNumber()));
		return e;
	}

	/** Pays an expense that was recorded as owed: expenses payable debited, the cash or bank account credited. */
	@Transactional
	public Expense pay(Long id, Long cashBankAccountId, LocalDate date, String reference) {
		ErpContext c = ErpContextHolder.current();
		Expense e = lock(c, id);
		if (!Expense.POSTED.equals(e.getStatus()) || e.getPaidFromAccountId() != null) {
			throw ErpException.conflict("NOT_OWED", "Expense " + e.getNumber() + " is not waiting to be paid");
		}
		CashBankAccount from = cashBank.require(c.businessId(), cashBankAccountId);
		LocalDate day = date == null ? LocalDate.now() : date;
		String text = "Paid " + e.getPayee() + " for " + e.getNumber();
		e.setPaidFromAccountId(from.getId());
		e.setPaidDate(day);
		e.setPaymentReference(reference == null || reference.isBlank() ? null : reference.trim());
		e.setPaymentEntryId(posting.post(new Posting(e.getBranchId(), day, "EXPENSE_PAYMENT", e.getId(),
				"expense-payment:" + e.getId(), text, List.of(Leg.debit(PostingRoles.EXPENSES_PAYABLE, e.getTotal(), text),
						new Leg(null, from.getAccountId(), BigDecimal.ZERO, e.getTotal(), null, null, text)))).getId());
		return e;
	}

	/** Undoes a posted expense (and its later payment) with reversing entries. */
	@Transactional
	public Expense reverse(Long id, String reason) {
		ErpContext c = ErpContextHolder.current();
		Expense e = lock(c, id);
		if (Expense.REVERSED.equals(e.getStatus())) {
			throw ErpException.conflict("ALREADY_REVERSED", "Expense " + e.getNumber() + " is already reversed");
		}
		if (reason == null || reason.isBlank()) {
			throw ErpException.invalid("Give a reason for the reversal");
		}
		if (e.getPaymentEntryId() != null) {
			posting.reverse(e.getPaymentEntryId(), LocalDate.now(), reason.trim());
		}
		if (e.getJournalEntryId() != null) {
			posting.reverse(e.getJournalEntryId(), LocalDate.now(), reason.trim());
		}
		e.setStatus(Expense.REVERSED);
		audit.record("Expense", e.getId(), "REVERSE", null, Map.of("reason", reason.trim()));
		return e;
	}

	@Transactional(readOnly = true)
	public Expense get(Long id) {
		ErpContext c = ErpContextHolder.current();
		return expenses.findByBusinessIdAndId(c.businessId(), id).filter(x -> c.canActIn(x.getBranchId()))
				.orElseThrow(() -> ErpException.notFound("Expense"));
	}

	/** Sort keys of the expense list (ADR 0050); the default is the newest first. */
	public static final com.lylac.erp.common.web.ErpPaging.Sorts SORTS = com.lylac.erp.common.web.ErpPaging.Sorts.by("date", org.springframework.data.domain.Sort.Direction.DESC, "expenseDate")
			.and("number", "number").and("payee", "payee").and("total", "total");

	/** One page of the branch's expenses of the dates (default the last 30 days); 200 a page by default. */
	@Transactional(readOnly = true)
	public org.springframework.data.domain.Page<Expense> page(Long categoryId, String q, LocalDate from, LocalDate to, com.lylac.erp.common.web.ErpPaging.Request request) {
		ErpContext c = ErpContextHolder.current();
		LocalDate t = to == null ? LocalDate.now() : to;
		LocalDate f = from == null ? t.minusDays(30) : from;
		String like = q == null || q.isBlank() ? null : "%" + q.trim().toLowerCase(java.util.Locale.ROOT) + "%";
		return expenses.page(c.businessId(), c.branchId(), categoryId, like, f, t, com.lylac.erp.common.web.ErpPaging.pageable(request, 200, SORTS));
	}

	@Transactional(readOnly = true)
	public List<Expense> list(LocalDate from, LocalDate to) {
		ErpContext c = ErpContextHolder.current();
		LocalDate t = to == null ? LocalDate.now() : to;
		LocalDate f = from == null ? t.minusDays(30) : from;
		return expenses.list(c.businessId(), c.branchId(), f, t, PageRequest.of(0, 200));
	}

	// ---------------------------------------------------------------- receipts

	/** Keeps the bill or receipt of an expense (PDF, JPEG or PNG, up to 5 MB); one per expense. */
	@Transactional
	public ExpenseReceipt attach(Long expenseId, String fileName, String contentType, byte[] content) {
		ErpContext c = ErpContextHolder.current();
		Expense e = lock(c, expenseId);
		if (receipts.findByBusinessIdAndExpenseId(c.businessId(), e.getId()).isPresent()) {
			throw ErpException.conflict("RECEIPT_KEPT", "Expense " + e.getNumber() + " already has its receipt");
		}
		if (content == null || content.length == 0 || content.length > MAX_RECEIPT) {
			throw ErpException.invalid("The receipt must be a file of at most 5 MB");
		}
		String type = contentType == null ? "" : contentType.trim().toLowerCase();
		if (!RECEIPT_TYPES.contains(type) || !matches(type, content)) {
			throw ErpException.invalid("The receipt must be a PDF, JPEG or PNG file");
		}
		ExpenseReceipt r = new ExpenseReceipt();
		r.setBusinessId(c.businessId());
		r.setExpenseId(e.getId());
		String name = fileName == null || fileName.isBlank() ? "receipt" : fileName.replaceAll("[^A-Za-z0-9._ -]", "_");
		r.setFileName(name.length() > 160 ? name.substring(0, 160) : name);
		r.setContentType(type);
		r.setSizeBytes(content.length);
		r.setSha256(sha256(content));
		r.setContent(content);
		e.setHasReceipt(true);
		return receipts.save(r);
	}

	@Transactional(readOnly = true)
	public ExpenseReceipt receipt(Long expenseId) {
		Expense e = get(expenseId);
		return receipts.findByBusinessIdAndExpenseId(e.getBusinessId(), e.getId())
				.orElseThrow(() -> ErpException.notFound("Receipt"));
	}

	/** The file's first bytes must match its type, so a renamed file is refused. */
	private static boolean matches(String type, byte[] b) {
		return switch (type) {
		case "application/pdf" -> b.length > 4 && b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F';
		case "image/png" -> b.length > 8 && (b[0] & 0xff) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G';
		case "image/jpeg" -> b.length > 3 && (b[0] & 0xff) == 0xff && (b[1] & 0xff) == 0xd8;
		default -> false;
		};
	}

	// ---------------------------------------------------------------- recurring

	@Transactional
	public RecurringExpense addRecurring(RecurringInput in) {
		ErpContext c = ErpContextHolder.current();
		category(c.businessId(), in.categoryId());
		if (in.dayOfMonth() < 1 || in.dayOfMonth() > 28) {
			throw ErpException.invalid("Choose a day from 1 to 28");
		}
		if (in.taxableAmount() == null || in.taxableAmount().signum() <= 0 || in.payee() == null || in.payee().isBlank()) {
			throw ErpException.invalid("A recurring expense needs a payee and an amount");
		}
		if (in.paidFromAccountId() != null) {
			cashBank.require(c.businessId(), in.paidFromAccountId());
		}
		LocalDate first = in.firstDate() == null ? LocalDate.now() : in.firstDate();
		LocalDate next = first.withDayOfMonth(in.dayOfMonth());
		if (next.isBefore(first)) {
			next = next.plusMonths(1);
		}
		RecurringExpense r = new RecurringExpense();
		r.setBusinessId(c.businessId());
		r.setBranchId(c.branchId());
		r.setCategoryId(in.categoryId());
		r.setPayee(in.payee().trim());
		r.setDescription(in.description());
		r.setSupplierGstin(in.supplierGstin() == null || in.supplierGstin().isBlank() ? null : in.supplierGstin().trim().toUpperCase());
		r.setSupplierState(in.supplierState());
		r.setTaxableAmount(PostingService.money(in.taxableAmount()));
		r.setGstRate(in.gstRate() == null ? BigDecimal.ZERO : in.gstRate());
		r.setPaidFromAccountId(in.paidFromAccountId());
		r.setDayOfMonth(in.dayOfMonth());
		r.setNextDate(next);
		r = recurring.save(r);
		audit.record("RecurringExpense", r.getId(), "CREATE", null, Map.of("payee", r.getPayee(), "day", in.dayOfMonth()));
		return r;
	}

	@Transactional
	public RecurringExpense stopRecurring(Long id) {
		ErpContext c = ErpContextHolder.current();
		RecurringExpense r = recurring.findByBusinessIdAndId(c.businessId(), id)
				.orElseThrow(() -> ErpException.notFound("Recurring expense"));
		r.setActive(false);
		return r;
	}

	@Transactional(readOnly = true)
	public List<RecurringExpense> recurring(Integer businessId) {
		return recurring.findByBusinessIdOrderByIdAsc(businessId);
	}

	@Scheduled(cron = "${lylac.erp.recurring-expenses.cron:0 30 0 * * *}")
	public void scheduledRecurring() {
		if (jobsEnabled) {
			runRecurring(LocalDate.now());
		}
	}

	/**
	 * Records every recurring expense due on or before {@code day}, each once (its key is the recurring
	 * expense and the date), catching up missed months. Returns how many expenses were recorded.
	 */
	public int runRecurring(LocalDate day) {
		List<RecurringExpense> due = tx.execute(s -> recurring.dueOn(day, PageRequest.of(0, 500)));
		int made = 0;
		for (RecurringExpense r : due) {
			try {
				Integer count = tx.execute(s -> ErpContextHolder.callAs(ErpContext.system(r.getBusinessId(), r.getBranchId()),
						() -> recordDue(r.getId(), day)));
				made += count == null ? 0 : count;
			} catch (RuntimeException e) {
				LOG.warn("Recurring expense {} could not be recorded: {}", r.getId(), e.getMessage());
			}
		}
		return made;
	}

	private int recordDue(Long id, LocalDate day) {
		ErpContext c = ErpContextHolder.current();
		RecurringExpense r = recurring.findByBusinessIdAndId(c.businessId(), id).orElseThrow();
		int made = 0;
		while (r.isActive() && !r.getNextDate().isAfter(day)) {
			LocalDate date = r.getNextDate();
			Expense e = record(new ExpenseInput(date, r.getCategoryId(), r.getPayee(), r.getDescription(), r.getSupplierGstin(),
					r.getSupplierState(), r.getTaxableAmount(), r.getGstRate(), r.getPaidFromAccountId(), null,
					"recurring:" + r.getId() + ":" + date));
			if (e.getRecurringId() == null) {
				e.setRecurringId(r.getId());
				made++;
			}
			r.setNextDate(date.plusMonths(1).withDayOfMonth(r.getDayOfMonth()));
		}
		return made;
	}

	// ---------------------------------------------------------------- helpers

	/** Expense account debited with the amount (and the GST when it cannot be claimed); input GST; paid or owed. */
	private void post(Expense e, ExpenseCategory cat, CashBankAccount paidFrom) {
		String text = "Expense " + e.getNumber() + ": " + e.getPayee();
		BigDecimal tax = e.getCgst().add(e.getSgst()).add(e.getIgst());
		List<Leg> legs = new ArrayList<>();
		legs.add(new Leg(null, cat.getAccountId(), e.isGstClaimed() ? e.getTaxableAmount() : e.getTotal(), BigDecimal.ZERO,
				null, null, text));
		if (e.isGstClaimed() && tax.signum() > 0) {
			legs.addAll(GstPostingLegs.input(List.of(new TaxSnapshot(null, e.getTaxableAmount(), e.getGstRate(), e.getCgst(),
					e.getSgst(), e.getIgst(), BigDecimal.ZERO, "TAXABLE")), text));
		}
		legs.add(paidFrom == null ? Leg.credit(PostingRoles.EXPENSES_PAYABLE, e.getTotal(), text)
				: new Leg(null, paidFrom.getAccountId(), BigDecimal.ZERO, e.getTotal(), null, null, text));
		e.setJournalEntryId(posting.post(new Posting(e.getBranchId(), e.getExpenseDate(), "EXPENSE", e.getId(),
				"expense:" + e.getId(), text, legs)).getId());
	}

	private ExpenseCategory category(Integer businessId, Long id) {
		categories(businessId);
		ExpenseCategory cat = categories.findByBusinessIdAndId(businessId, id)
				.orElseThrow(() -> ErpException.notFound("Expense category"));
		if (!cat.isActive()) {
			throw ErpException.invalid(cat.getName() + " is no longer used");
		}
		return cat;
	}

	private Expense lock(ErpContext c, Long id) {
		return expenses.lock(c.businessId(), id).filter(x -> c.canActIn(x.getBranchId()))
				.orElseThrow(() -> ErpException.notFound("Expense"));
	}

	private static String sha256(byte[] content) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
		} catch (java.security.NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}
}
