package com.salesmanager.shop.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Properties;

import org.junit.jupiter.api.Test;

import com.salesmanager.core.business.utils.CoreConfiguration;

/** Rebranding item A5: the reCaptcha address is read under its Lylac-One key, then Shopizer's. */
class CaptchaRequestUtilsTest {

	private static CoreConfiguration config(String... keysAndValues) {
		Properties properties = new Properties();
		for (int i = 0; i < keysAndValues.length; i += 2) {
			properties.setProperty(keysAndValues[i], keysAndValues[i + 1]);
		}
		CoreConfiguration configuration = new CoreConfiguration();
		configuration.setProperties(properties);
		return configuration;
	}

	@Test
	void theLylacOneKeyIsRead() {
		assertEquals("https://new.example/verify",
				CaptchaRequestUtils.recaptchaUrl(config("lylac.recaptcha_url", "https://new.example/verify")));
	}

	@Test
	void theOldShopizerKeyStillWorks() {
		assertEquals("https://old.example/verify",
				CaptchaRequestUtils.recaptchaUrl(config("shopizer.recapatcha_url", "https://old.example/verify")));
	}

	@Test
	void theLylacOneKeyWinsWhenBothAreSet() {
		assertEquals("https://new.example/verify", CaptchaRequestUtils.recaptchaUrl(config(
				"lylac.recaptcha_url", "https://new.example/verify",
				"shopizer.recapatcha_url", "https://old.example/verify")));
	}

	@Test
	void neitherKeyGivesNothing() {
		assertNull(CaptchaRequestUtils.recaptchaUrl(config()));
	}
}
