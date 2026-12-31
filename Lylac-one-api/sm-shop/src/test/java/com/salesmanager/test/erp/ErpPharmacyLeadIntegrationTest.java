package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.jdbc.core.JdbcTemplate;

import com.salesmanager.core.business.services.storefront.lead.PharmacyLeadService;
import com.salesmanager.core.model.storefront.lead.PharmacyLead;

/** Brand site plan, module 3.1 on PostgreSQL (V51): the table fits the entity and refuses unknown values. */
class ErpPharmacyLeadIntegrationTest extends ErpPostgresTestSupport {

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private PharmacyLeadService leads;

	@Test
	void aRequestIsSavedListedAndChanged() {
		PharmacyLead lead = leads.create("Asha", "PG Pharmacy", "Jodhpur", "+91 98765 43210", null);
		assertEquals(PharmacyLead.Status.CONTACTED,
				leads.update(lead.getId(), PharmacyLead.Status.CONTACTED, "Called").getStatus());
		Page<PharmacyLead> found = leads.list(PharmacyLead.Status.CONTACTED, 0, 20);
		assertEquals(lead.getId(), found.getContent().get(0).getId());
	}

	@Test
	void theDatabaseRefusesUnknownValues() {
		String insert = "insert into lylac_storefront.pharmacy_lead (name, pharmacy_name, city, phone, best_time, status) "
				+ "values ('A', 'P', 'C', ?, ?, ?)";
		jdbc.update(insert, "9876543210", "ANY", "NEW");
		assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(insert, "12345", "ANY", "NEW"));
		assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(insert, "9876543210", "NIGHT", "NEW"));
		assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(insert, "9876543210", "ANY", "LOST"));
	}
}
