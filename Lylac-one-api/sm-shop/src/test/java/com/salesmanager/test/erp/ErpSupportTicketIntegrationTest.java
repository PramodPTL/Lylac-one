package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import com.salesmanager.core.business.services.storefront.support.SupportTicketService;
import com.salesmanager.core.model.storefront.support.SupportTicket;
import com.salesmanager.core.model.storefront.support.SupportTicket.Status;

/** Brand site plan, module 4.1 on PostgreSQL (V41): the tables fit the entities and refuse unknown values. */
class ErpSupportTicketIntegrationTest extends ErpPostgresTestSupport {

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private SupportTicketService tickets;

	@Test
	void aTicketGoesFromNewToResolved() {
		SupportTicket ticket = tickets.create(new SupportTicketService.Draft("CUSTOMER", "RETURN", "Asha", "98765 43210",
				null, "PG Pharmacy", "12", "One strip was missing."));
		tickets.update(ticket.getId(), null, "Please send a photo.", "Called the shop", "platform");
		assertEquals(Status.IN_PROGRESS, tickets.lookup(ticket.getNumber(), "9876543210").getStatus());
		SupportTicket resolved = tickets.update(ticket.getId(), Status.RESOLVED, null, null, "platform");
		assertEquals(1, tickets.replies(resolved).size());
		assertEquals(2, tickets.entries(resolved).size());
		assertEquals(ticket.getId(), tickets.list(Status.RESOLVED, 0, 20).getContent().get(0).getId());
	}

	@Test
	void theDatabaseRefusesUnknownValues() {
		String insert = "insert into lylac_storefront.support_ticket (ticket_number, audience, topic, name, phone, message, status) "
				+ "values (?, 'CUSTOMER', ?, 'A', ?, 'M', ?)";
		jdbc.update(insert, "LY-TEST0001", "ORDER", "9876543210", "NEW");
		assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(insert, "LY-TEST0001", "ORDER", "9876543210", "NEW"));
		assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(insert, "LY-TEST0002", "ORDER", "12345", "NEW"));
		assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(insert, "LY-TEST0003", "PARKING", "9876543210", "NEW"));
		// resolved without a date
		assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(insert, "LY-TEST0004", "ORDER", "9876543210", "RESOLVED"));
	}
}
