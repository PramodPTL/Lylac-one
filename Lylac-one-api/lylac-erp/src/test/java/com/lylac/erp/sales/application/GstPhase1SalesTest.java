package com.lylac.erp.sales.application;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.lylac.erp.inventory.application.OrderFulfilmentListener.Fulfilment;
import com.lylac.erp.organisation.domain.BusinessSettings;
import com.lylac.erp.organisation.domain.GstScheme;
import com.lylac.erp.sales.domain.CustomerAccount;

/** GST fix plan phase 1: an online invoice's place of supply (S1) and the document's title (S2). */
class GstPhase1SalesTest {

	private static Fulfilment order(String method, String state) {
		return new Fulfilment(1, 1, 7L, 9L, "Ravi", null, null, List.of(), method, state);
	}

	private static CustomerAccount customerIn(String state) {
		CustomerAccount c = new CustomerAccount();
		c.setStateCode(state);
		return c;
	}

	@Test
	void aDeliveryIsSuppliedWhereItGoesNotWhereTheCustomerAccountSays() {
		assertEquals("24", SalesService.placeOfSupply(order("DELIVERY", "24"), customerIn("08"), "08"));
	}

	@Test
	void aPickupIsSuppliedInTheBranchsState() {
		assertEquals("08", SalesService.placeOfSupply(order("PICKUP", null), customerIn("24"), "08"));
		assertEquals("08", SalesService.placeOfSupply(order("PICKUP", "24"), customerIn("24"), "08"));
	}

	@Test
	void aDeliveryWithAnUnknownStateFallsBackToTheBranch() {
		assertEquals("08", SalesService.placeOfSupply(order("DELIVERY", null), customerIn("24"), "08"));
	}

	@Test
	void anOrderWithNoDeliveryDetailsKeepsTheOldRule() {
		assertEquals("24", SalesService.placeOfSupply(order(null, null), customerIn("24"), "08"));
		assertEquals("08", SalesService.placeOfSupply(order(null, null), customerIn(null), "08"));
	}

	@Test
	void theTitleFollowsTheScheme() {
		assertEquals("TAX INVOICE", SalesDocuments.title(settings(GstScheme.REGULAR, "08ABCDE1234F1Z5")));
		assertEquals("BILL OF SUPPLY", SalesDocuments.title(settings(GstScheme.COMPOSITION, "08ABCDE1234F1Z5")));
		assertEquals("BILL OF SUPPLY", SalesDocuments.title(settings(GstScheme.REGULAR, null)));
		assertEquals("BILL OF SUPPLY", SalesDocuments.title(settings(GstScheme.UNREGISTERED, null)));
	}

	private static BusinessSettings settings(GstScheme scheme, String gstin) {
		BusinessSettings s = new BusinessSettings();
		s.setGstScheme(scheme);
		s.setGstin(gstin);
		return s;
	}
}
