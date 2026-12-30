package com.salesmanager.shop.store.facade.storefront;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

import com.salesmanager.core.business.services.storefront.PublicFormText;
import com.salesmanager.core.business.services.storefront.support.SupportTicketService;
import com.salesmanager.core.model.storefront.support.SupportTicket;
import com.salesmanager.core.model.storefront.support.SupportTicket.Status;
import com.salesmanager.core.model.storefront.support.SupportTicketEntry;
import com.salesmanager.shop.model.storefront.support.PersistableSupportTicket;
import com.salesmanager.shop.model.storefront.support.PublicSupportTicket;
import com.salesmanager.shop.model.storefront.support.ReadableSupportTicket;
import com.salesmanager.shop.model.storefront.support.ReadableSupportTicketList;
import com.salesmanager.shop.model.storefront.support.SupportTicketEntryView;
import com.salesmanager.shop.model.storefront.support.SupportTicketLookup;
import com.salesmanager.shop.model.storefront.support.SupportTicketUpdate;

/** Support tickets for the API (brand site plan, module 4.1). */
@Component
public class SupportTicketFacade {

	/** Every ticket that is not resolved, the oldest first. */
	private static final String OPEN = "OPEN";

	private final SupportTicketService tickets;

	public SupportTicketFacade(SupportTicketService tickets) {
		this.tickets = tickets;
	}

	private static boolean fromProgram(String website) {
		return website != null && !website.isBlank();
	}

	/** Saves the ticket and gives its number. A program gets a number of no ticket. */
	public String create(PersistableSupportTicket body) {
		if (fromProgram(body.getWebsite())) {
			return tickets.newNumber();
		}
		return tickets.create(new SupportTicketService.Draft(body.getAudience(), body.getTopic(), body.getName(),
				body.getPhone(), body.getEmail(), body.getPharmacyName(), body.getOrderNumber(), body.getMessage()))
				.getNumber();
	}

	public PublicSupportTicket lookup(SupportTicketLookup body) {
		SupportTicket ticket = tickets.lookup(fromProgram(body.getWebsite()) ? null : body.getNumber(), body.getPhone());
		PublicSupportTicket view = new PublicSupportTicket();
		view.setNumber(ticket.getNumber());
		view.setTopic(ticket.getTopic().name());
		view.setStatus(ticket.getStatus().name());
		view.setCreatedAt(ticket.getCreatedAt().toString());
		view.setUpdatedAt(ticket.getUpdatedAt().toString());
		view.setReplies(tickets.replies(ticket).stream().map(reply -> {
			SupportTicketEntryView answer = new SupportTicketEntryView();
			answer.setMessage(reply.getMessage());
			answer.setCreatedAt(reply.getCreatedAt().toString());
			return answer;
		}).toList());
		return view;
	}

	private static Status status(String value) {
		return value == null || value.isBlank() ? null
				: PublicFormText.choice(Status.class, value, null, "TICKET_STATUS", "status");
	}

	public ReadableSupportTicketList list(String status, int page, int count) {
		Page<SupportTicket> found = OPEN.equalsIgnoreCase(status) ? tickets.open(page, count)
				: tickets.list(status(status), page, count);
		ReadableSupportTicketList list = new ReadableSupportTicketList();
		Instant now = Instant.now();
		list.setTickets(found.stream().map(ticket -> view(ticket, now)).toList());
		list.setRecordsTotal(found.getTotalElements());
		list.setTotalPages(found.getTotalPages());
		return list;
	}

	public ReadableSupportTicket get(Long id) {
		return detail(tickets.get(id));
	}

	public ReadableSupportTicket update(Long id, SupportTicketUpdate body, String author) {
		return detail(tickets.update(id, status(body.getStatus()), body.getReply(), body.getNote(), author));
	}

	private ReadableSupportTicket detail(SupportTicket ticket) {
		ReadableSupportTicket view = view(ticket, Instant.now());
		view.setMessage(ticket.getMessage());
		view.setEntries(entries(tickets.entries(ticket)));
		return view;
	}

	private static List<SupportTicketEntryView> entries(List<SupportTicketEntry> entries) {
		return entries.stream().map(entry -> {
			SupportTicketEntryView view = new SupportTicketEntryView();
			view.setKind(entry.getKind().name());
			view.setAuthor(entry.getAuthor());
			view.setMessage(entry.getMessage());
			view.setCreatedAt(entry.getCreatedAt().toString());
			return view;
		}).toList();
	}

	private static String text(Instant time) {
		return time == null ? null : time.toString();
	}

	/** Without the message and the answers: a list does not need them. */
	private static ReadableSupportTicket view(SupportTicket ticket, Instant now) {
		ReadableSupportTicket view = new ReadableSupportTicket();
		view.setId(ticket.getId());
		view.setNumber(ticket.getNumber());
		view.setAudience(ticket.getAudience().name());
		view.setTopic(ticket.getTopic().name());
		view.setStatus(ticket.getStatus().name());
		view.setName(ticket.getName());
		view.setPhone(ticket.getPhone());
		view.setEmail(ticket.getEmail());
		view.setPharmacyName(ticket.getPharmacyName());
		view.setOrderNumber(ticket.getOrderNumber());
		view.setCreatedAt(text(ticket.getCreatedAt()));
		view.setUpdatedAt(text(ticket.getUpdatedAt()));
		Instant acknowledgeBy = ticket.getCreatedAt().plus(SupportTicketService.ACKNOWLEDGE_WITHIN);
		Instant resolveBy = SupportTicketService.resolveBy(ticket.getCreatedAt());
		view.setAcknowledgeBy(text(acknowledgeBy));
		view.setAcknowledgedAt(text(ticket.getAcknowledgedAt()));
		view.setAcknowledgeLate(late(ticket.getAcknowledgedAt(), acknowledgeBy, now));
		view.setResolveBy(text(resolveBy));
		view.setResolvedAt(text(ticket.getResolvedAt()));
		view.setResolveLate(late(ticket.getResolvedAt(), resolveBy, now));
		return view;
	}

	/** Done after the deadline, or not done and the deadline has passed. */
	private static boolean late(Instant done, Instant deadline, Instant now) {
		return (done == null ? now : done).isAfter(deadline);
	}
}
