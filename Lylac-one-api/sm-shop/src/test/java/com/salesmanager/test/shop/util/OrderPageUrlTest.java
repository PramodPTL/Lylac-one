package com.salesmanager.test.shop.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

import com.salesmanager.shop.utils.EmailTemplatesUtils;

/** The order link in status e-mails (customer frontend 5.3): only from an http(s) storefront address. */
class OrderPageUrlTest {

	@Test
	void buildsTheOrderPageFromTheConfiguredAddress() {
		assertEquals("https://shop.test/?view=tracking&id=42&store=CITY+CARE",
				EmailTemplatesUtils.orderPageUrl("https://shop.test//", 42L, "CITY CARE"));
		assertEquals("http://localhost:3000/?view=tracking&id=7", EmailTemplatesUtils.orderPageUrl("http://localhost:3000", 7L, null));
	}

	@Test
	void sendsNoLinkWithoutASafeAddress() {
		assertNull(EmailTemplatesUtils.orderPageUrl("", 1L, "A"));
		assertNull(EmailTemplatesUtils.orderPageUrl(null, 1L, "A"));
		assertNull(EmailTemplatesUtils.orderPageUrl("javascript:alert(1)", 1L, "A"));
		assertNull(EmailTemplatesUtils.orderPageUrl("https://shop.test/\"><script>", 1L, "A"));
		assertNull(EmailTemplatesUtils.orderPageUrl("https://shop.test", null, "A"));
	}
}
