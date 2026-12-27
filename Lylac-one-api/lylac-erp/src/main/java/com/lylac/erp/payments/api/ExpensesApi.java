package com.lylac.erp.payments.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.lylac.erp.access.domain.ErpPermissions;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.common.security.RequiresErpPermission;
import com.lylac.erp.common.security.RequiresFeature;
import com.lylac.erp.common.web.ErpWebConfiguration;
import com.lylac.erp.entitlement.domain.ErpFeatures;
import com.lylac.erp.payments.application.ExpenseService;
import com.lylac.erp.payments.domain.Expense;
import com.lylac.erp.payments.domain.ExpenseCategory;
import com.lylac.erp.payments.domain.ExpenseReceipt;
import com.lylac.erp.payments.domain.RecurringExpense;

/** Expenses, their categories, receipts and recurring expenses (plan V7.5). */
@RestController
@RequestMapping(ErpWebConfiguration.BASE + "/expenses")
@RequiresFeature(ErpFeatures.EXPENSES)
@RequiresErpPermission(ErpPermissions.PAYMENTS_VIEW)
public class ExpensesApi {

	private final ExpenseService expenses;

	public ExpensesApi(ExpenseService expenses) {
		this.expenses = expenses;
	}

	public record CategoryView(Long id, String name, Long accountId, boolean active) {
		static CategoryView of(ExpenseCategory c) {
			return new CategoryView(c.getId(), c.getName(), c.getAccountId(), c.isActive());
		}
	}

	public record NewCategory(String name, Long accountId) {
	}

	public record ExpenseView(Long id, String number, LocalDate date, Long categoryId, String payee, String description,
			String supplierGstin, BigDecimal taxableAmount, BigDecimal gstRate, BigDecimal cgst, BigDecimal sgst,
			BigDecimal igst, boolean gstClaimed, BigDecimal total, Long paidFromAccountId, LocalDate paidDate, String status,
			Long journalEntryId, Long paymentEntryId, Long recurringId, boolean hasReceipt) {
		static ExpenseView of(Expense e) {
			return new ExpenseView(e.getId(), e.getNumber(), e.getExpenseDate(), e.getCategoryId(), e.getPayee(),
					e.getDescription(), e.getSupplierGstin(), e.getTaxableAmount(), e.getGstRate(), e.getCgst(), e.getSgst(),
					e.getIgst(), e.isGstClaimed(), e.getTotal(), e.getPaidFromAccountId(), e.getPaidDate(), e.getStatus(),
					e.getJournalEntryId(), e.getPaymentEntryId(), e.getRecurringId(), e.isHasReceipt());
		}
	}

	public record PayInput(Long cashBankAccountId, LocalDate date, String reference) {
	}

	public record Reversal(String reason) {
	}

	public record ReceiptInput(String fileName, String contentType, String data) {
	}

	public record RecurringView(Long id, Long categoryId, String payee, BigDecimal taxableAmount, BigDecimal gstRate,
			Long paidFromAccountId, int dayOfMonth, LocalDate nextDate, boolean active) {
		static RecurringView of(RecurringExpense r) {
			return new RecurringView(r.getId(), r.getCategoryId(), r.getPayee(), r.getTaxableAmount(), r.getGstRate(),
					r.getPaidFromAccountId(), r.getDayOfMonth(), r.getNextDate(), r.isActive());
		}
	}

	@GetMapping("/categories")
	@Transactional
	public List<CategoryView> categories() {
		return expenses.categories(ErpContextHolder.current().businessId()).stream().map(CategoryView::of).toList();
	}

	@PostMapping("/categories")
	@RequiresErpPermission(ErpPermissions.EXPENSES_MANAGE)
	public CategoryView addCategory(@RequestBody NewCategory in) {
		return CategoryView.of(expenses.addCategory(in.name(), in.accountId()));
	}

	@GetMapping
	public List<ExpenseView> list(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(required = false) Long categoryId, @RequestParam(required = false) String q, @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer count,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) String sort,
			@RequestParam(required = false) String direction, jakarta.servlet.http.HttpServletResponse response) {
		return com.lylac.erp.common.web.ErpPaging.respond(expenses.page(categoryId, q, from, to, com.lylac.erp.common.web.ErpPaging.Request.of(page, count, size, sort, direction)),
				response).stream().map(ExpenseView::of).toList();
	}

	@GetMapping("/{id}")
	public ExpenseView get(@PathVariable Long id) {
		return ExpenseView.of(expenses.get(id));
	}

	@PostMapping
	@RequiresErpPermission(ErpPermissions.EXPENSES_MANAGE)
	public ExpenseView record(@RequestBody ExpenseService.ExpenseInput in) {
		return ExpenseView.of(expenses.record(in));
	}

	@PostMapping("/{id}/approve")
	@RequiresErpPermission(ErpPermissions.EXPENSES_MANAGE)
	public ExpenseView approve(@PathVariable Long id) {
		return ExpenseView.of(expenses.approve(id));
	}

	@PostMapping("/{id}/pay")
	@RequiresErpPermission(ErpPermissions.PAYMENTS_MANAGE)
	public ExpenseView pay(@PathVariable Long id, @RequestBody PayInput in) {
		return ExpenseView.of(expenses.pay(id, in.cashBankAccountId(), in.date(), in.reference()));
	}

	@PostMapping("/{id}/reverse")
	@RequiresErpPermission(ErpPermissions.EXPENSES_MANAGE)
	public ExpenseView reverse(@PathVariable Long id, @RequestBody Reversal r) {
		return ExpenseView.of(expenses.reverse(id, r.reason()));
	}

	@PostMapping("/{id}/receipt")
	@RequiresErpPermission(ErpPermissions.EXPENSES_MANAGE)
	public ExpenseView attach(@PathVariable Long id, @RequestBody ReceiptInput in) {
		byte[] content;
		try {
			content = in.data() == null ? new byte[0] : Base64.getDecoder().decode(in.data());
		} catch (IllegalArgumentException e) {
			throw ErpException.invalid("The receipt must be sent as base64");
		}
		expenses.attach(id, in.fileName(), in.contentType(), content);
		return ExpenseView.of(expenses.get(id));
	}

	@GetMapping("/{id}/receipt")
	@Transactional(readOnly = true)
	public ResponseEntity<byte[]> receipt(@PathVariable Long id) {
		ExpenseReceipt r = expenses.receipt(id);
		return ResponseEntity.ok().contentType(MediaType.parseMediaType(r.getContentType()))
				.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + r.getFileName() + "\"")
				.header("X-Content-Type-Options", "nosniff").body(r.getContent());
	}

	@GetMapping("/recurring")
	public List<RecurringView> recurring() {
		return expenses.recurring(ErpContextHolder.current().businessId()).stream().map(RecurringView::of).toList();
	}

	@PostMapping("/recurring")
	@RequiresErpPermission(ErpPermissions.EXPENSES_MANAGE)
	public RecurringView addRecurring(@RequestBody ExpenseService.RecurringInput in) {
		return RecurringView.of(expenses.addRecurring(in));
	}

	@PostMapping("/recurring/{id}/stop")
	@RequiresErpPermission(ErpPermissions.EXPENSES_MANAGE)
	public RecurringView stop(@PathVariable Long id) {
		return RecurringView.of(expenses.stopRecurring(id));
	}
}
