package com.lylac.erp.payments.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.lylac.erp.access.domain.ErpPermissions;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.security.RequiresErpPermission;
import com.lylac.erp.common.security.RequiresFeature;
import com.lylac.erp.common.web.ErpWebConfiguration;
import com.lylac.erp.entitlement.domain.ErpFeatures;
import com.lylac.erp.payments.application.CashBankService;
import com.lylac.erp.payments.application.PaymentService;
import com.lylac.erp.payments.domain.CashBankAccount;
import com.lylac.erp.payments.domain.CashTransfer;
import com.lylac.erp.payments.domain.Payment;

/** Payments in and out, cash and bank accounts, transfers, outstanding and ageing (plan V7.1 to V7.3, V7.8). */
@RestController
@RequestMapping(ErpWebConfiguration.BASE + "/payments")
@RequiresFeature(ErpFeatures.PAYMENTS)
@RequiresErpPermission(ErpPermissions.PAYMENTS_VIEW)
public class PaymentsApi {

	private final PaymentService payments;
	private final CashBankService cashBank;

	public PaymentsApi(PaymentService payments, CashBankService cashBank) {
		this.payments = payments;
		this.cashBank = cashBank;
	}

	public record AccountView(Long id, String name, String kind, Long ledgerAccountId, Integer homeBranchId,
			String bankName, String accountLast4, BigDecimal openingBalance, boolean active) {
		static AccountView of(CashBankAccount a) {
			return new AccountView(a.getId(), a.getName(), a.getKind(), a.getAccountId(), a.getHomeBranchId(), a.getBankName(),
					a.getAccountLast4(), a.getOpeningBalance(), a.isActive());
		}
	}

	public record NewAccount(String name, String kind, String bankName, String accountLast4, BigDecimal openingBalance,
			Integer homeBranchId) {
	}

	public record Opening(BigDecimal amount) {
	}

	public record TransferInput(Long fromAccountId, Long toAccountId, BigDecimal amount, BigDecimal charges,
			LocalDate date, String reference) {
	}

	public record TransferView(Long id, String number, String kind, Long fromAccountId, Long toAccountId,
			BigDecimal amount, BigDecimal charges, LocalDate date, String reference, Long journalEntryId) {
		static TransferView of(CashTransfer t) {
			return new TransferView(t.getId(), t.getNumber(), t.getKind(), t.getFromAccountId(), t.getToAccountId(),
					t.getAmount(), t.getCharges(), t.getTransferDate(), t.getReference(), t.getJournalEntryId());
		}
	}

	public record AllocationView(String documentType, Long documentId, BigDecimal amount, boolean reversed) {
	}

	public record PaymentView(Long id, String number, String direction, String partyType, Long partyId,
			Long cashBankAccountId, String method, BigDecimal amount, BigDecimal allocated, BigDecimal unallocated,
			LocalDate date, String reference, String notes, String status, Long journalEntryId, Long reversalEntryId,
			Instant reversedAt, List<AllocationView> allocations) {
	}

	public record Reversal(String reason) {
	}

	// ---------------------------------------------------------------- cash and bank

	@GetMapping("/accounts")
	@Transactional
	public List<AccountView> accounts() {
		return cashBank.list(ErpContextHolder.current().businessId()).stream().map(AccountView::of).toList();
	}

	@PostMapping("/accounts")
	@RequiresErpPermission(ErpPermissions.PAYMENTS_MANAGE)
	public AccountView addAccount(@RequestBody NewAccount in) {
		return AccountView.of(cashBank.create(in.name(), in.kind(), in.bankName(), in.accountLast4(), in.openingBalance(),
				in.homeBranchId()));
	}

	@PostMapping("/accounts/{id}/opening")
	@RequiresErpPermission(ErpPermissions.PAYMENTS_MANAGE)
	public AccountView opening(@PathVariable Long id, @RequestBody Opening in) {
		return AccountView.of(cashBank.setOpening(id, in.amount()));
	}

	@GetMapping("/cash-book")
	public List<CashBankService.CashBookRow> cashBook(
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
		return cashBank.cashBook(ErpContextHolder.current().businessId(), from, to);
	}

	@GetMapping("/transfers")
	public List<TransferView> transfers(@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer count,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) String sort,
			@RequestParam(required = false) String direction, jakarta.servlet.http.HttpServletResponse response) {
		return com.lylac.erp.common.web.ErpPaging.respond(cashBank.transfersPage(ErpContextHolder.current().businessId(), com.lylac.erp.common.web.ErpPaging.Request.of(page, count, size, sort, direction)), response)
				.stream().map(TransferView::of).toList();
	}

	@PostMapping("/transfers")
	@RequiresErpPermission(ErpPermissions.PAYMENTS_MANAGE)
	public TransferView transfer(@RequestBody TransferInput in) {
		return TransferView.of(cashBank.transfer(in.fromAccountId(), in.toAccountId(), in.amount(), in.charges(), in.date(),
				in.reference()));
	}

	// ---------------------------------------------------------------- payments

	@GetMapping
	@Transactional(readOnly = true)
	public List<PaymentView> list(@RequestParam(required = false) String partyType,
			@RequestParam(required = false) Long partyId,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(required = false) String method, @RequestParam(required = false) String q, @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer count,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) String sort,
			@RequestParam(required = false) String direction, jakarta.servlet.http.HttpServletResponse response) {
		return com.lylac.erp.common.web.ErpPaging.respond(payments.page(partyType, partyId, method, q, from, to,
				com.lylac.erp.common.web.ErpPaging.Request.of(page, count, size, sort, direction)), response).stream().map(this::view).toList();
	}

	@GetMapping("/{id}")
	@Transactional(readOnly = true)
	public PaymentView get(@PathVariable Long id) {
		return view(payments.get(id));
	}

	/** Records a payment; an Idempotency-Key header (or the body's key) makes a retried call return the first. */
	@PostMapping
	@RequiresErpPermission(ErpPermissions.PAYMENTS_MANAGE)
	@Transactional
	public PaymentView record(@RequestBody PaymentService.PaymentInput in,
			@RequestHeader(name = "Idempotency-Key", required = false) String key) {
		PaymentService.PaymentInput input = key == null || key.isBlank() ? in
				: new PaymentService.PaymentInput(in.direction(), in.partyType(), in.partyId(), in.cashBankAccountId(),
						in.method(), in.amount(), in.paymentDate(), in.reference(), in.notes(), key, in.allocations());
		return view(payments.record(input));
	}

	@PostMapping("/{id}/allocations")
	@RequiresErpPermission(ErpPermissions.PAYMENTS_MANAGE)
	@Transactional
	public PaymentView allocate(@PathVariable Long id, @RequestBody List<PaymentService.AllocationInput> lines) {
		return view(payments.allocate(id, lines));
	}

	@PostMapping("/{id}/reverse")
	@RequiresErpPermission(ErpPermissions.PAYMENTS_MANAGE)
	@Transactional
	public PaymentView reverse(@PathVariable Long id, @RequestBody Reversal r) {
		return view(payments.reverse(id, r.reason()));
	}

	// ---------------------------------------------------------------- outstanding and ageing

	@GetMapping("/open")
	public List<PaymentService.OpenDocument> open(@RequestParam String partyType, @RequestParam(required = false) Long partyId,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {
		return payments.open(partyType, partyId, asOf);
	}

	@GetMapping("/ageing")
	public List<PaymentService.PartyAgeing> ageing(@RequestParam String partyType,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {
		return payments.ageing(partyType, asOf);
	}

	private PaymentView view(Payment p) {
		List<AllocationView> allocations = payments.allocationsOf(p.getId()).stream()
				.map(a -> new AllocationView(a.getDocumentType(), a.getDocumentId(), a.getAmount(), a.isReversed())).toList();
		return new PaymentView(p.getId(), p.getNumber(), p.getDirection(), p.getPartyType(), p.getPartyId(),
				p.getCashBankAccountId(), p.getMethod(), p.getAmount(), p.getAllocated(), p.unallocated(), p.getPaymentDate(),
				p.getReference(), p.getNotes(), p.getStatus(), p.getJournalEntryId(), p.getReversalEntryId(), p.getReversedAt(),
				allocations);
	}
}
