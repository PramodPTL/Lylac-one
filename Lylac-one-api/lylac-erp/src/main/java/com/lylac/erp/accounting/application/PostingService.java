package com.lylac.erp.accounting.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.accounting.domain.Account;
import com.lylac.erp.accounting.domain.AccountingBook;
import com.lylac.erp.accounting.domain.AccountingPeriod;
import com.lylac.erp.accounting.domain.JournalEntry;
import com.lylac.erp.accounting.domain.JournalLine;
import com.lylac.erp.accounting.domain.PostingRoles;
import com.lylac.erp.accounting.domain.PostingRule;
import com.lylac.erp.accounting.infrastructure.AccountRepository;
import com.lylac.erp.accounting.infrastructure.JournalEntryRepository;
import com.lylac.erp.accounting.infrastructure.PostingRuleRepository;
import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.organisation.application.GstRegistrationService;
import com.lylac.erp.organisation.domain.GstRegistration;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.numbering.application.NumberingService;

/**
 * The only writer of journal entries (plan V3.3, V3.5, V3.6). Documents post inside their own
 * transaction, by posting role or by account; posting is idempotent per source key. The database
 * checks balance, period and immutability again (V11).
 */
@Service
public class PostingService {

	/** Accounts that only documents post to; a manual journal cannot use them. */
	public static final Set<String> CONTROL_ROLES = Set.of(PostingRoles.RECEIVABLE, PostingRoles.PAYABLE,
			PostingRoles.STOCK, PostingRoles.INPUT_CGST, PostingRoles.INPUT_SGST, PostingRoles.INPUT_IGST,
			PostingRoles.OUTPUT_CGST, PostingRoles.OUTPUT_SGST, PostingRoles.OUTPUT_IGST,
			PostingRoles.COMPOSITION_TAX_PAYABLE);

	public static final String MANUAL = "MANUAL";
	public static final String REVERSAL = "REVERSAL";
	/** Source types of the platform book (V11.1) start with this; no pharmacy document uses it. */
	public static final String PLATFORM_PREFIX = "PLATFORM_";
	public static final String PLATFORM_MANUAL = "PLATFORM_MANUAL";
	public static final String PLATFORM_REVERSAL = "PLATFORM_REVERSAL";

	/** One side of a posting: by role (documents) or by account id (manual journal). */
	public record Leg(String role, Long accountId, BigDecimal debit, BigDecimal credit, String partyType, Long partyId,
			String description) {

		public static Leg debit(String role, BigDecimal amount, String description) {
			return new Leg(role, null, amount, BigDecimal.ZERO, null, null, description);
		}

		public static Leg credit(String role, BigDecimal amount, String description) {
			return new Leg(role, null, BigDecimal.ZERO, amount, null, null, description);
		}
	}

	public record Posting(Integer branchId, LocalDate date, String sourceType, Long sourceId, String sourceKey,
			String narration, List<Leg> legs) {
	}

	private final BookService books;
	private final AccountRepository accounts;
	private final PostingRuleRepository rules;
	private final JournalEntryRepository entries;
	private final NumberingService numbering;
	private final AuditService audit;
	private final GstRegistrationService registrations;

	public PostingService(BookService books, AccountRepository accounts, PostingRuleRepository rules,
			JournalEntryRepository entries, NumberingService numbering, AuditService audit,
			GstRegistrationService registrations) {
		this.registrations = registrations;
		this.books = books;
		this.accounts = accounts;
		this.rules = rules;
		this.entries = entries;
		this.numbering = numbering;
		this.audit = audit;
	}

	/** Posts inside the caller's transaction; returns the existing entry when the source key was posted before. */
	@Transactional(propagation = Propagation.REQUIRED)
	public JournalEntry post(Posting posting) {
		ErpContext c = ErpContextHolder.current();
		Integer businessId = c.businessId();
		boolean platformSource = posting.sourceType() != null && posting.sourceType().startsWith(PLATFORM_PREFIX);
		if ((businessId == ErpContext.PLATFORM_BUSINESS) != c.platform() || platformSource != c.platform()) {
			// a pharmacy's documents never post into the platform book, nor the platform into a pharmacy's
			// (baseline 13.10); the database checks the same rule
			throw ErpException.forbidden("This entry does not belong in this book");
		}
		if (posting.sourceKey() != null) {
			Optional<JournalEntry> done = entries.findByBusinessIdAndSourceKey(businessId, posting.sourceKey());
			if (done.isPresent()) {
				return done.get();
			}
		}
		AccountingBook book = books.book(businessId);
		Integer branchId = posting.branchId() != null ? posting.branchId() : c.branchId();
		if (branchId == null || (!c.system() && !c.canActIn(branchId))) {
			throw ErpException.invalid("A journal entry needs a branch you can act in");
		}
		LocalDate date = posting.date() == null ? LocalDate.now() : posting.date();
		AccountingPeriod period = books.period(book, date);
		if (!period.isOpen()) {
			throw ErpException.conflict("PERIOD_CLOSED", "The accounting period for " + date + " is closed");
		}
		List<Leg> legs = posting.legs().stream().map(PostingService::rounded)
				.filter(l -> l.debit().signum() != 0 || l.credit().signum() != 0).toList();
		BigDecimal debits = BigDecimal.ZERO;
		BigDecimal credits = BigDecimal.ZERO;
		for (Leg l : legs) {
			if (l.debit().signum() < 0 || l.credit().signum() < 0 || (l.debit().signum() > 0) == (l.credit().signum() > 0)) {
				throw ErpException.invalid("Each line is either a debit or a credit, more than 0");
			}
			debits = debits.add(l.debit());
			credits = credits.add(l.credit());
		}
		if (legs.size() < 2) {
			throw ErpException.invalid("A journal entry needs at least one debit and one credit");
		}
		if (debits.compareTo(credits) != 0) {
			throw ErpException.invalid("Debits (" + debits + ") and credits (" + credits + ") must be equal");
		}
		List<Long> accountIds = resolve(businessId, book, legs,
				MANUAL.equals(posting.sourceType()) || PLATFORM_MANUAL.equals(posting.sourceType()));

		JournalEntry e = new JournalEntry();
		e.setBusinessId(businessId);
		e.setBookId(book.getId());
		e.setBranchId(branchId);
		e.setPeriodId(period.getId());
		e.setEntryDate(date);
		e.setNumber(numbering.next(businessId, branchId, "JV", date));
		e.setSourceType(posting.sourceType());
		e.setSourceId(posting.sourceId());
		e.setSourceKey(posting.sourceKey());
		e.setNarration(posting.narration() == null ? null : truncate(posting.narration(), 300));
		e.setTotal(debits);
		e.setPostedBy(c.userId());
		if (REVERSAL.equals(posting.sourceType()) || PLATFORM_REVERSAL.equals(posting.sourceType())) {
			e.setReversalOfId(posting.sourceId());
			// a reversal belongs to the registration of the entry it reverses (GST fix plan phase 3)
			e.setRegistrationId(entries.findByBusinessIdAndId(businessId, posting.sourceId())
					.map(JournalEntry::getRegistrationId).orElse(null));
		} else if (!c.platform()) {
			// the registration of the branch when posted; documents are issued under the same one
			e.setRegistrationId(registrations.ofBranch(businessId, branchId).map(GstRegistration::getId).orElse(null));
			if (e.getRegistrationId() == null && touchesGst(businessId, book, accountIds)
					&& registrations.registeredOn(businessId, date)) {
				// the database refuses it too (V44); say why in words
				registrations.forDocument(businessId, branchId, date);
			}
		}
		for (int i = 0; i < legs.size(); i++) {
			Leg l = legs.get(i);
			JournalLine line = new JournalLine();
			line.setBusinessId(businessId);
			line.setAccountId(accountIds.get(i));
			line.setBranchId(branchId);
			line.setDebit(l.debit());
			line.setCredit(l.credit());
			line.setPartyType(l.partyType());
			line.setPartyId(l.partyId());
			line.setDescription(l.description() == null ? null : truncate(l.description(), 200));
			e.addLine(line);
		}
		e = entries.save(e);
		if (MANUAL.equals(posting.sourceType()) || REVERSAL.equals(posting.sourceType())
				|| posting.sourceType().startsWith(PLATFORM_PREFIX)) {
			audit.record("JournalEntry", e.getId(), "POST", null, Map.of("number", e.getNumber(), "total", debits));
		}
		return e;
	}

	/** Entries of a book, newest first (used by the platform book; the pharmacy screens read them directly). */
	@Transactional(readOnly = true)
	public List<JournalEntry> list(Integer businessId, Integer branchId, LocalDate from, LocalDate to, int page) {
		List<JournalEntry> list = entries.list(businessId, branchId, null, from, to,
				org.springframework.data.domain.PageRequest.of(Math.max(0, page), 100));
		list.forEach(e -> e.getLines().size());
		return list;
	}

	/** Reverses a posted entry with its mirror image on the given date; the original is marked reversed. */
	@Transactional
	public JournalEntry reverse(Long entryId, LocalDate date, String reason) {
		ErpContext c = ErpContextHolder.current();
		JournalEntry original = entries.lock(c.businessId(), entryId).orElseThrow(() -> ErpException.notFound("Journal entry"));
		if (!JournalEntry.POSTED.equals(original.getStatus())) {
			throw ErpException.conflict("ALREADY_REVERSED", "Entry " + original.getNumber() + " is already reversed");
		}
		if (original.getReversalOfId() != null) {
			throw ErpException.conflict("IS_REVERSAL", "A reversal cannot itself be reversed; post a new entry instead");
		}
		if (reason == null || reason.isBlank()) {
			throw ErpException.invalid("Give a reason for the reversal");
		}
		List<Leg> legs = new ArrayList<>();
		for (JournalLine l : original.getLines()) {
			legs.add(new Leg(null, l.getAccountId(), l.getCredit(), l.getDebit(), l.getPartyType(), l.getPartyId(),
					l.getDescription()));
		}
		JournalEntry reversal = postReversal(original, date == null ? LocalDate.now() : date, reason, legs);
		original.markReversed(reversal.getId());
		return reversal;
	}

	private JournalEntry postReversal(JournalEntry original, LocalDate date, String reason, List<Leg> legs) {
		return post(new Posting(original.getBranchId(), date,
				ErpContextHolder.current().platform() ? PLATFORM_REVERSAL : REVERSAL, original.getId(), "reverse:" + original.getId(),
				"Reversal of " + original.getNumber() + ": " + reason, legs));
	}

	/** The account of each leg, in leg order, checked against the book. */
	private static final java.util.Set<String> GST_ROLES = java.util.Set.of(PostingRoles.INPUT_CGST,
			PostingRoles.INPUT_SGST, PostingRoles.INPUT_IGST, PostingRoles.OUTPUT_CGST, PostingRoles.OUTPUT_SGST,
			PostingRoles.OUTPUT_IGST);

	/** True when one of the accounts is an input or output GST account of the book. */
	private boolean touchesGst(Integer businessId, AccountingBook book, List<Long> accountIds) {
		return rules.findByBusinessIdAndBookIdOrderByRoleAsc(businessId, book.getId()).stream()
				.anyMatch(r -> GST_ROLES.contains(r.getRole()) && accountIds.contains(r.getAccountId()));
	}

	private List<Long> resolve(Integer businessId, AccountingBook book, List<Leg> legs, boolean manual) {
		List<Long> ids = new ArrayList<>();
		for (Leg l : legs) {
			if (l.accountId() != null) {
				ids.add(l.accountId());
			} else if (l.role() != null) {
				Optional<PostingRule> rule = rules.findByBusinessIdAndBookIdAndRole(businessId, book.getId(), l.role());
				if (rule.isEmpty()) {
					// a role added to the standard chart after this book was made: add its account, then look again
					books.onSettingsChanged(businessId);
					rule = rules.findByBusinessIdAndBookIdAndRole(businessId, book.getId(), l.role());
				}
				ids.add(rule.orElseThrow(() -> ErpException.conflict("NO_POSTING_RULE", "No account is set for " + l.role()))
						.getAccountId());
			} else {
				throw ErpException.invalid("Each line needs an account");
			}
		}
		Map<Long, Account> byId = accounts.findByBusinessIdAndIdIn(businessId, ids).stream()
				.collect(Collectors.toMap(Account::getId, Function.identity()));
		for (Long id : ids) {
			Account a = byId.get(id);
			if (a == null || !a.getBookId().equals(book.getId())) {
				throw ErpException.notFound("Account");
			}
			if (a.isGroup() || !a.isActive()) {
				throw ErpException.invalid("Account " + a.getCode() + " cannot take postings");
			}
			if (manual && a.getControlRole() != null) {
				throw ErpException.invalid("Account " + a.getCode() + " " + a.getName()
						+ " is kept by documents; it cannot be used in a manual journal");
			}
		}
		return ids;
	}

	private static Leg rounded(Leg l) {
		return new Leg(l.role(), l.accountId(), money(l.debit()), money(l.credit()), l.partyType(), l.partyId(),
				l.description());
	}

	public static BigDecimal money(BigDecimal v) {
		return (v == null ? BigDecimal.ZERO : v).setScale(2, RoundingMode.HALF_UP);
	}

	private static String truncate(String s, int max) {
		return s.length() <= max ? s : s.substring(0, max);
	}
}
