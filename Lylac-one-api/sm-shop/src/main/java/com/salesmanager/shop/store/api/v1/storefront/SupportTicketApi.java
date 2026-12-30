package com.salesmanager.shop.store.api.v1.storefront;

import java.security.Principal;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.salesmanager.shop.model.storefront.support.PersistableSupportTicket;
import com.salesmanager.shop.model.storefront.support.PublicSupportTicket;
import com.salesmanager.shop.model.storefront.support.ReadableSupportTicket;
import com.salesmanager.shop.model.storefront.support.ReadableSupportTicketList;
import com.salesmanager.shop.model.storefront.support.SupportTicketLookup;
import com.salesmanager.shop.model.storefront.support.SupportTicketUpdate;
import com.salesmanager.shop.store.facade.storefront.SupportTicketFacade;

import io.swagger.v3.oas.annotations.Operation;

/**
 * Support tickets (brand site plan, module 4.1). Sending one and looking one up are public and
 * limited per address (PublicWriteThrottle); the inbox is SUPERADMIN only, because
 * PrivateWriteRoles guards reads and writes under /private/platform.
 */
@RestController
@RequestMapping("/api/v1")
public class SupportTicketApi {

	private final SupportTicketFacade tickets;

	public SupportTicketApi(SupportTicketFacade tickets) {
		this.tickets = tickets;
	}

	@PostMapping("/support/tickets")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Send a question or complaint to Lylac-One; the answer is the ticket number")
	public Map<String, String> create(@RequestBody PersistableSupportTicket body) {
		return Map.of("number", tickets.create(body));
	}

	@PostMapping("/support/tickets/lookup")
	@Operation(summary = "A ticket's status and answers, by its number and the phone it was sent with")
	public PublicSupportTicket lookup(@RequestBody SupportTicketLookup body) {
		return tickets.lookup(body);
	}

	@GetMapping("/private/platform/support/tickets")
	@Operation(summary = "The support inbox: OPEN (oldest first), one status, or all (newest first)")
	public ReadableSupportTicketList list(@RequestParam(required = false) String status,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int count) {
		return tickets.list(status, page, count);
	}

	@GetMapping("/private/platform/support/tickets/{id}")
	@Operation(summary = "One ticket with its message, answers and notes")
	public ReadableSupportTicket get(@PathVariable Long id) {
		return tickets.get(id);
	}

	@PatchMapping("/private/platform/support/tickets/{id}")
	@Operation(summary = "Answer a ticket, add a note or change its status")
	public ReadableSupportTicket update(@PathVariable Long id, @RequestBody SupportTicketUpdate body, Principal user) {
		return tickets.update(id, body, user.getName());
	}
}
