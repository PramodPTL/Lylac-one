package com.salesmanager.core.business.services.payments;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.salesmanager.core.business.constants.Constants;
import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.modules.utils.EncryptionImpl;
import com.salesmanager.core.business.services.system.MerchantConfigurationService;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.system.IntegrationConfiguration;
import com.salesmanager.core.model.system.MerchantConfiguration;
import com.salesmanager.core.modules.integration.payment.model.PaymentModule;

/** Payment settings saved before the encryption key changed can be entered again (ADR 0040). */
class PaymentSettingsKeyChangeTest {

	private final MerchantConfigurationService configurations = mock(MerchantConfigurationService.class);
	private final PaymentServiceImpl payments = new PaymentServiceImpl();
	private final MerchantStore store = store("RAMDEV");
	private final MerchantStore other = store("OTHER");

	@BeforeEach
	void wire() {
		PaymentModule module = mock(PaymentModule.class);
		ReflectionTestUtils.setField(payments, "merchantConfigurationService", configurations);
		ReflectionTestUtils.setField(payments, "paymentModules", Map.of("cod", module, "payatpharmacy", module));
		ReflectionTestUtils.setField(payments, "encryption", key("new-key-new-key-"));
	}

	@Test
	void settingsSavedWithAnotherKeyCountAsNotSetUp() throws Exception {
		saved(store, key("old-key-old-key-").encrypt("[{\"moduleCode\":\"cod\",\"active\":true}]"));

		assertTrue(payments.getPaymentModulesConfigured(store).isEmpty());
		assertTrue(payments.getAcceptedPaymentMethods(store).isEmpty());
	}

	@Test
	void settingsThatDecryptToGarbageCountAsNotSetUp() throws Exception {
		saved(store, key("new-key-new-key-").encrypt("\u0001garbage"));

		assertTrue(payments.getPaymentModulesConfigured(store).isEmpty());
	}

	@Test
	void enteringThemAgainReplacesOnlyThatStoresSettings() throws Exception {
		MerchantConfiguration mine = saved(store, key("old-key-old-key-").encrypt("[]"));
		MerchantConfiguration theirs = saved(other, key("new-key-new-key-").encrypt("[{\"moduleCode\":\"payatpharmacy\",\"active\":true}]"));
		String theirsBefore = theirs.getValue();

		payments.savePaymentModuleConfiguration(cod(), store);

		verify(configurations).saveOrUpdate(mine);
		verify(configurations, never()).saveOrUpdate(theirs);
		assertEquals(theirsBefore, theirs.getValue());
		assertEquals(Set.of("cod"), payments.getPaymentModulesConfigured(store).keySet());
		assertEquals(Set.of("payatpharmacy"), payments.getPaymentModulesConfigured(other).keySet());
	}

	@Test
	void readableSettingsAreKeptWhenAnotherMethodIsAdded() throws Exception {
		saved(store, key("new-key-new-key-").encrypt("[{\"moduleCode\":\"payatpharmacy\",\"active\":true}]"));

		payments.savePaymentModuleConfiguration(cod(), store);

		assertEquals(Set.of("cod", "payatpharmacy"), payments.getPaymentModulesConfigured(store).keySet());
	}

	@Test
	void aBrokenKeyStillFailsAndSavesNothing() throws Exception {
		saved(store, key("old-key-old-key-").encrypt("[]"));
		ReflectionTestUtils.setField(payments, "encryption", key("short"));

		assertThrows(ServiceException.class, () -> payments.getPaymentModulesConfigured(store));
		assertThrows(ServiceException.class, () -> payments.savePaymentModuleConfiguration(cod(), store));
		verify(configurations, never()).saveOrUpdate(any());
	}

	private MerchantConfiguration saved(MerchantStore owner, String value) throws ServiceException {
		MerchantConfiguration configuration = new MerchantConfiguration();
		configuration.setMerchantStore(owner);
		configuration.setKey(Constants.PAYMENT_MODULES);
		configuration.setValue(value);
		when(configurations.getMerchantConfiguration(Constants.PAYMENT_MODULES, owner)).thenReturn(configuration);
		return configuration;
	}

	private static IntegrationConfiguration cod() {
		IntegrationConfiguration configuration = new IntegrationConfiguration();
		configuration.setModuleCode("cod");
		configuration.setActive(true);
		return configuration;
	}

	private static MerchantStore store(String code) {
		MerchantStore store = new MerchantStore();
		store.setId(code.hashCode());
		store.setCode(code);
		return store;
	}

	private static EncryptionImpl key(String secret) {
		EncryptionImpl encryption = new EncryptionImpl();
		encryption.setSecretKey(secret);
		return encryption;
	}
}
