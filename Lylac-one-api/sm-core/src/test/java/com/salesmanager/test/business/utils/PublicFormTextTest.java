package com.salesmanager.test.business.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.salesmanager.core.business.exception.StorefrontRuleException;
import com.salesmanager.core.business.services.storefront.PublicFormText;
import com.salesmanager.core.model.storefront.lead.PharmacyLead.BestTime;

class PublicFormTextTest {

	@Test
	void readsAnIndianPhoneNumberHoweverItIsTyped() {
		for (String typed : new String[] { "9876543210", "+91 98765 43210", "098765-43210", "91 9876543210", "(987) 654.3210" }) {
			assertEquals("9876543210", PublicFormText.phone(typed, "PHONE"), typed);
		}
		for (String typed : new String[] { null, "", "12345", "0123456789", "98765432101", "98765abcde", "+1 987 654 3210 99" }) {
			assertThrows(StorefrontRuleException.class, () -> PublicFormText.phone(typed, "PHONE"), typed);
		}
	}

	@Test
	void trimsTextAndRefusesEmptyOrLongText() {
		assertEquals("Asha", PublicFormText.required("  Asha ", 10, "NAME", "name"));
		assertNull(PublicFormText.optional("   ", 10, "NOTE", "note"));
		assertEquals("one\ntwo", PublicFormText.required("one\n\u0000two\u0007", 10, "NOTE", "note"));
		assertThrows(StorefrontRuleException.class, () -> PublicFormText.required(" ", 10, "NAME", "name"));
		assertThrows(StorefrontRuleException.class, () -> PublicFormText.optional("x".repeat(11), 10, "NOTE", "note"));
	}

	@Test
	void neverRepeatsWhatWasTyped() {
		StorefrontRuleException refused = assertThrows(StorefrontRuleException.class,
				() -> PublicFormText.phone("98765 secret", "PHONE"));
		assertFalse(refused.getMessage().contains("98765"));
		refused = assertThrows(StorefrontRuleException.class,
				() -> PublicFormText.choice(BestTime.class, "midnight", BestTime.ANY, "TIME", "time to call"));
		assertFalse(refused.getMessage().contains("midnight"));
	}

	@Test
	void takesAChoiceInAnyCase() {
		assertEquals(BestTime.EVENING, PublicFormText.choice(BestTime.class, "evening", BestTime.ANY, "TIME", "time"));
		assertEquals(BestTime.ANY, PublicFormText.choice(BestTime.class, "", BestTime.ANY, "TIME", "time"));
		assertThrows(StorefrontRuleException.class,
				() -> PublicFormText.choice(BestTime.class, null, null, "TIME", "time"));
	}
}
