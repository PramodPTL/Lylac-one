package com.salesmanager.core.business.services.storefront.support;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.salesmanager.core.business.repositories.storefront.support.SupportTicketEntryRepository;
import com.salesmanager.core.business.repositories.storefront.support.SupportTicketRepository;
import com.salesmanager.core.business.services.storefront.PublicFormText;
import com.salesmanager.core.business.exception.StorefrontRuleException;
import com.salesmanager.core.business.exception.StorefrontRuleException.Reason;
import com.salesmanager.core.model.storefront.support.SupportTicket;
import com.salesmanager.core.model.storefront.support.SupportTicket.Audience;
import com.salesmanager.core.model.storefront.support.SupportTicket.Status;
import com.salesmanager.core.model.storefront.support.SupportTicket.Topic;
import com.salesmanager.core.model.storefront.support.SupportTicketEntry;
import com.salesmanager.core.model.storefront.support.SupportTicketEntry.Kind;

/**
 * Support tickets: a visitor sends one and follows it with its number and the phone; the platform
 * admin answers it. A ticket can hold health details, so no refusal repeats what was typed and
 * nothing here writes to the log.
 */
@Service
public class SupportTicketService {

	/** The e-commerce rules of 2020: confirm a complaint within 48 hours, settle it within a month. */
	public static final Duration ACKNOWLEDGE_WITHIN = Duration.ofHours(48);
	private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

	/** No 0, O, 1, I or L: a number is read out on the phone. */
	private static final String ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ";
	private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
	private static final Sort OLDEST_FIRST = Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("id"));
	private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

	/** What a visitor typed. */
	public record Draft(String audience, String topic, String name, String phone, String email, String pharmacyName,
			String orderNumber, String message) {
	}

	private final SupportTicketRepository tickets;
	private final SupportTicketEntryRepository entries;
	private final SecureRandom random = new SecureRandom();

	public SupportTicketService(SupportTicketRepository tickets, SupportTicketEntryRepository entries) {
		this.tickets = tickets;
		this.entries = entries;
	}

	public static Instant resolveBy(Instant createdAt) {
		return createdAt.atZone(INDIA).plusMonths(1).toInstant();
	}

	/** A new random number, such as LY-7KQ4M2XB. */
	public String newNumber() {
		StringBuilder number = new StringBuilder("LY-");
		for (int i = 0; i < 8; i++) {
			number.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
		}
		return number.toString();
	}

	@Transactional
	public SupportTicket create(Draft draft) {
		SupportTicket ticket = new SupportTicket();
		ticket.setAudience(PublicFormText.choice(Audience.class, draft.audience(), null, "TICKET_AUDIENCE", "customer or pharmacy"));
		ticket.setTopic(PublicFormText.choice(Topic.class, draft.topic(), null, "TICKET_TOPIC", "topic"));
		ticket.setName(PublicFormText.required(draft.name(), 120, "TICKET_NAME", "name"));
		ticket.setPhone(PublicFormText.phone(draft.phone(), "TICKET_PHONE"));
		ticket.setEmail(PublicFormText.optional(draft.email(), 160, "TICKET_EMAIL", "email address"));
		if (ticket.getEmail() != null && !EMAIL.matcher(ticket.getEmail()).matches()) {
			throw PublicFormText.refused("TICKET_EMAIL", "Enter a full email address, or leave it empty.");
		}
		ticket.setPharmacyName(PublicFormText.optional(draft.pharmacyName(), 160, "TICKET_PHARMACY", "pharmacy name"));
		ticket.setOrderNumber(PublicFormText.optional(draft.orderNumber(), 20, "TICKET_ORDER", "order number"));
		ticket.setMessage(PublicFormText.required(draft.message(), 4000, "TICKET_MESSAGE", "message"));
		Instant now = Instant.now();
		ticket.setCreatedAt(now);
		ticket.setUpdatedAt(now);
		String number = newNumber();
		while (tickets.existsByNumber(number)) {
			number = newNumber();
		}
		ticket.setNumber(number);
		return tickets.save(ticket);
	}

	private static StorefrontRuleException notFound() {
		return new StorefrontRuleException(Reason.NOT_FOUND, "TICKET_NOT_FOUND",
				"No ticket with this number and phone number.");
	}

	/** The visitor's ticket. A wrong number, a wrong phone and a malformed one all answer the same. */
	@Transactional(readOnly = true)
	public SupportTicket lookup(String number, String phone) {
		String digits;
		try {
			digits = PublicFormText.phone(phone, "TICKET_PHONE");
		} catch (StorefrontRuleException e) {
			throw notFound();
		}
		String clean = number == null ? "" : number.replaceAll("\\s", "").toUpperCase(Locale.ROOT);
		return tickets.findByNumber(clean).filter(ticket -> ticket.getPhone().equals(digits))
				.orElseThrow(SupportTicketService::notFound);
	}

	/** What the visitor may read of the answers: never a note. */
	@Transactional(readOnly = true)
	public List<SupportTicketEntry> replies(SupportTicket ticket) {
		return entries.findByTicketIdAndKindOrderById(ticket.getId(), Kind.REPLY);
	}

	@Transactional(readOnly = true)
	public List<SupportTicketEntry> entries(SupportTicket ticket) {
		return entries.findByTicketIdOrderById(ticket.getId());
	}

	/** Every ticket still open, the oldest first, because its deadline comes first. */
	@Transactional(readOnly = true)
	public Page<SupportTicket> open(int page, int count) {
		return tickets.findByStatusNot(Status.RESOLVED, request(page, count, OLDEST_FIRST));
	}

	/** Tickets of one status, or all of them for null, newest first. */
	@Transactional(readOnly = true)
	public Page<SupportTicket> list(Status status, int page, int count) {
		PageRequest request = request(page, count, NEWEST_FIRST);
		return status == null ? tickets.findAll(request) : tickets.findByStatus(status, request);
	}

	private static PageRequest request(int page, int count, Sort sort) {
		return PageRequest.of(Math.max(0, page), Math.min(Math.max(1, count), 200), sort);
	}

	@Transactional(readOnly = true)
	public SupportTicket get(Long id) {
		return tickets.findById(id).orElseThrow(
				() -> new StorefrontRuleException(Reason.NOT_FOUND, "TICKET_NOT_FOUND", "Ticket not found."));
	}

	/** Adds an answer or a note, and changes the status. The first answer or change of status acknowledges the ticket. */
	@Transactional
	public SupportTicket update(Long id, Status status, String reply, String note, String author) {
		SupportTicket ticket = get(id);
		String answer = PublicFormText.optional(reply, 4000, "TICKET_REPLY", "answer");
		String remark = PublicFormText.optional(note, 4000, "TICKET_NOTE", "note");
		Instant now = Instant.now();
		if (answer != null) {
			entries.save(new SupportTicketEntry(id, Kind.REPLY, author, answer, now));
		}
		if (remark != null) {
			entries.save(new SupportTicketEntry(id, Kind.NOTE, author, remark, now));
		}
		Status next = status != null ? status : ticket.getStatus();
		if (answer != null && next == Status.NEW) {
			next = Status.IN_PROGRESS;
		}
		if (next == Status.NEW && ticket.getStatus() != Status.NEW) {
			throw PublicFormText.refused("TICKET_STATUS", "A ticket that was taken on cannot be new again.");
		}
		if (next != Status.NEW && ticket.getAcknowledgedAt() == null) {
			ticket.setAcknowledgedAt(now);
		}
		if (next != Status.RESOLVED) {
			ticket.setResolvedAt(null);
		} else if (ticket.getStatus() != Status.RESOLVED) {
			ticket.setResolvedAt(now);
		}
		ticket.setStatus(next);
		ticket.setUpdatedAt(now);
		return tickets.save(ticket);
	}
}
