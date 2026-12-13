package com.salesmanager.test.modules.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.modules.integration.payment.impl.StripePayment;
import com.salesmanager.core.business.utils.ProductPriceUtils;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.payments.Payment;
import com.salesmanager.core.model.payments.PaymentType;
import com.salesmanager.core.model.payments.Transaction;
import com.salesmanager.core.model.payments.TransactionType;
import com.salesmanager.core.model.reference.currency.Currency;
import com.salesmanager.core.model.system.IntegrationConfiguration;
import com.salesmanager.core.modules.integration.IntegrationException;
import com.stripe.Stripe;

/**
 * StripePayment (module "stripe", Charges API) against a local Stripe stub: request shape,
 * per-store secret keys, transaction details and the error mapping. No network, fake keys only.
 */
public class StripePaymentTest {

	private static final String KEY_A = "sk_test_storeA_fake";
	private static final String KEY_B = "sk_test_storeB_fake";

	private StripeStubServer stripe;
	private StripePayment module;

	@BeforeEach
	public void setUp() throws Exception {
		stripe = new StripeStubServer();
		module = new StripePayment();
		ReflectionTestUtils.setField(module, "productPriceUtils", new ProductPriceUtils());
	}

	@AfterEach
	public void tearDown() {
		stripe.close();
	}

	@Test
	public void authorizeCreatesUncapturedChargeWithTheStoreKey() throws Exception {
		stripe.on("POST", "/v1/charges", 200, "{\"id\":\"ch_1\",\"object\":\"charge\",\"status\":\"succeeded\"}");

		Transaction t = module.authorize(store("Store A"), null, null, new BigDecimal("553.47"),
				payment("stripe_token", "tok_visa"), config(KEY_A), null);

		StripeStubServer.Recorded r = stripe.requests().get(0);
		assertEquals("POST /v1/charges", r.method + " " + r.path);
		assertEquals("Bearer " + KEY_A, r.authorization);
		assertEquals("55347", r.form.get("amount"));
		assertEquals("false", r.form.get("capture"));
		assertEquals("CAD", r.form.get("currency"));
		assertEquals("tok_visa", r.form.get("source"));
		assertEquals("Transaction - Store A", r.form.get("description"));

		assertEquals(TransactionType.AUTHORIZE, t.getTransactionType());
		assertEquals(PaymentType.CREDITCARD, t.getPaymentType());
		assertEquals(new BigDecimal("553.47"), t.getAmount());
		assertEquals("tok_visa", t.getTransactionDetails().get("TRANSACTIONID"));
		assertEquals("succeeded", t.getTransactionDetails().get("TRNAPPROVED"));
		assertEquals("ch_1", t.getTransactionDetails().get("TRNORDERNUMBER"));
		assertTrue(t.getTransactionDetails().containsKey("MESSAGETEXT"));
		// the key is no longer written to the global Stripe.apiKey
		assertNull(Stripe.apiKey);
	}

	@Test
	public void authorizeAndCaptureAcceptsTheApiPaymentToken() throws Exception {
		stripe.on("POST", "/v1/charges", 200, "{\"id\":\"ch_2\",\"object\":\"charge\",\"status\":\"succeeded\"}");

		Transaction t = module.authorizeAndCapture(store("Store A"), null, null, new BigDecimal("10.00"),
				payment("paymentToken", "tok_api"), config(KEY_A), null);

		Map<String, String> form = stripe.requests().get(0).form;
		assertEquals("1000", form.get("amount"));
		assertEquals("true", form.get("capture"));
		assertEquals("tok_api", form.get("source"));
		assertEquals(TransactionType.AUTHORIZECAPTURE, t.getTransactionType());
		assertEquals("ch_2", t.getTransactionDetails().get("TRNORDERNUMBER"));
	}

	@Test
	public void amountsOfAThousandOrMoreKeepTheGroupingSeparator() throws Exception {
		// Pre-existing behaviour (not changed in B3d): the admin-formatted amount "1,234.56" only loses
		// its ".", so Stripe receives "1,23456".
		stripe.on("POST", "/v1/charges", 200, "{\"id\":\"ch_3\",\"object\":\"charge\",\"status\":\"succeeded\"}");

		module.authorize(store("Store A"), null, null, new BigDecimal("1234.56"),
				payment("stripe_token", "tok_visa"), config(KEY_A), null);

		assertEquals("1,23456", stripe.requests().get(0).form.get("amount"));
	}

	@Test
	public void captureRetrievesThenCapturesTheCharge() throws Exception {
		stripe.on("GET", "/v1/charges/ch_1", 200, "{\"id\":\"ch_1\",\"object\":\"charge\",\"status\":\"succeeded\"}")
				.on("POST", "/v1/charges/ch_1/capture", 200, "{\"id\":\"ch_1\",\"object\":\"charge\",\"status\":\"succeeded\"}");

		Transaction authorized = new Transaction();
		authorized.getTransactionDetails().put("TRNORDERNUMBER", "ch_1");
		authorized.getTransactionDetails().put("TRANSACTIONID", "tok_visa");
		Order order = order("20.00");

		Transaction t = module.capture(store("Store A"), null, order, authorized, config(KEY_A), null);

		List<StripeStubServer.Recorded> calls = stripe.requests();
		assertEquals(2, calls.size());
		assertEquals("GET /v1/charges/ch_1", calls.get(0).method + " " + calls.get(0).path);
		assertEquals("POST /v1/charges/ch_1/capture", calls.get(1).method + " " + calls.get(1).path);
		assertEquals("Bearer " + KEY_A, calls.get(1).authorization);
		assertEquals(TransactionType.CAPTURE, t.getTransactionType());
		assertEquals(new BigDecimal("20.00"), t.getAmount());
		assertEquals(order, t.getOrder());
		assertEquals("tok_visa", t.getTransactionDetails().get("TRANSACTIONID"));
		assertEquals("ch_1", t.getTransactionDetails().get("TRNORDERNUMBER"));
	}

	@Test
	public void refundCreatesARefundForTheCharge() throws Exception {
		stripe.on("GET", "/v1/charges/ch_1", 200, "{\"id\":\"ch_1\",\"object\":\"charge\",\"status\":\"succeeded\"}")
				.on("POST", "/v1/refunds", 200, "{\"id\":\"re_1\",\"object\":\"refund\",\"reason\":\"requested_by_customer\"}");

		Transaction captured = new Transaction();
		captured.getTransactionDetails().put("TRNORDERNUMBER", "ch_1");

		Transaction t = module.refund(true, store("Store A"), captured, order("20.00"), new BigDecimal("5.25"),
				config(KEY_A), null);

		StripeStubServer.Recorded r = stripe.requests().get(1);
		assertEquals("POST /v1/refunds", r.method + " " + r.path);
		assertEquals("ch_1", r.form.get("charge"));
		assertEquals("525", r.form.get("amount"));
		// as before, a refund is recorded with type CAPTURE and the refund reason as TRNAPPROVED
		assertEquals(TransactionType.CAPTURE, t.getTransactionType());
		assertEquals("requested_by_customer", t.getTransactionDetails().get("TRNAPPROVED"));
		assertEquals("re_1", t.getTransactionDetails().get("TRNORDERNUMBER"));
	}

	@Test
	public void eachStoreSendsItsOwnSecretKey() throws Exception {
		stripe.on("POST", "/v1/charges", 200, "{\"id\":\"ch_x\",\"object\":\"charge\",\"status\":\"succeeded\"}");

		module.authorize(store("Store A"), null, null, BigDecimal.ONE, payment("stripe_token", "tok_a"), config(KEY_A), null);
		module.authorize(store("Store B"), null, null, BigDecimal.ONE, payment("stripe_token", "tok_b"), config(KEY_B), null);

		List<StripeStubServer.Recorded> calls = stripe.requests();
		assertEquals("Bearer " + KEY_A, calls.get(0).authorization);
		assertEquals("Bearer " + KEY_B, calls.get(1).authorization);
		assertNull(Stripe.apiKey);
	}

	@Test
	public void declinedCardMapsToPaymentDeclined() {
		stripe.on("POST", "/v1/charges", 402, "{\"error\":{\"type\":\"card_error\",\"code\":\"card_declined\","
				+ "\"decline_code\":\"card_declined\",\"message\":\"Your card was declined.\"}}");

		IntegrationException e = assertThrows(IntegrationException.class, () -> module.authorize(store("Store A"), null,
				null, BigDecimal.ONE, payment("stripe_token", "tok_visa"), config(KEY_A), null));

		assertEquals(ServiceException.EXCEPTION_PAYMENT_DECLINED, e.getExceptionType());
		assertEquals("message.payment.declined", e.getMessageCode());
		assertEquals(IntegrationException.TRANSACTION_EXCEPTION, e.getErrorCode());
		// IntegrationException(String) stores its text as the message code, and setMessageCode replaces it,
		// so getMessage() is null for these errors (unchanged behaviour); the message code is what callers see.
		assertNull(e.getMessage());
	}

	@Test
	public void invalidCvcMapsToTheCvcMessage() {
		stripe.on("POST", "/v1/charges", 402, "{\"error\":{\"type\":\"card_error\",\"code\":\"incorrect_cvc\","
				+ "\"decline_code\":\"invalid_cvc\",\"message\":\"Bad cvc.\"}}");

		IntegrationException e = assertThrows(IntegrationException.class, () -> module.authorize(store("Store A"), null,
				null, BigDecimal.ONE, payment("stripe_token", "tok_visa"), config(KEY_A), null));

		assertEquals(ServiceException.EXCEPTION_VALIDATION, e.getExceptionType());
		assertEquals("messages.error.creditcard.cvc", e.getMessageCode());
	}

	@Test
	public void otherCardErrorsMapToTheGenericCardMessage() {
		stripe.on("POST", "/v1/charges", 402, "{\"error\":{\"type\":\"card_error\",\"code\":\"expired_card\","
				+ "\"message\":\"Expired.\"}}");

		IntegrationException e = assertThrows(IntegrationException.class, () -> module.authorize(store("Store A"), null,
				null, BigDecimal.ONE, payment("stripe_token", "tok_visa"), config(KEY_A), null));

		// IntegrationException(String) stores its text as the message code, and setMessageCode replaces it,
		// so getMessage() is null for these errors (unchanged behaviour); the message code is what callers see.
		assertNull(e.getMessage());
		assertEquals("messages.error.creditcard.number", e.getMessageCode());
	}

	@Test
	public void invalidRequestMapsToTransactionException() {
		stripe.on("POST", "/v1/charges", 400, "{\"error\":{\"type\":\"invalid_request_error\",\"message\":\"No such token\"}}");

		IntegrationException e = assertThrows(IntegrationException.class, () -> module.authorize(store("Store A"), null,
				null, BigDecimal.ONE, payment("stripe_token", "tok_bad"), config(KEY_A), null));

		// IntegrationException(String) stores its text as the message code, and setMessageCode replaces it,
		// so getMessage() is null for these errors (unchanged behaviour); the message code is what callers see.
		assertNull(e.getMessage());
		assertEquals(IntegrationException.TRANSACTION_EXCEPTION, e.getExceptionType());
		assertEquals("messages.error.creditcard.number", e.getMessageCode());
		assertEquals(IntegrationException.TRANSACTION_EXCEPTION, e.getErrorCode());
	}

	@Test
	public void authenticationErrorMapsToPaymentError() {
		stripe.on("POST", "/v1/charges", 401, "{\"error\":{\"type\":\"invalid_request_error\",\"message\":\"Invalid API Key\"}}");

		IntegrationException e = assertThrows(IntegrationException.class, () -> module.authorize(store("Store A"), null,
				null, BigDecimal.ONE, payment("stripe_token", "tok_visa"), config(KEY_A), null));

		// IntegrationException(String) stores its text as the message code, and setMessageCode replaces it,
		// so getMessage() is null for these errors (unchanged behaviour); the message code is what callers see.
		assertNull(e.getMessage());
		assertEquals("message.payment.error", e.getMessageCode());
	}

	@Test
	public void missingTokenFailsWithoutCallingStripe() {
		IntegrationException e = assertThrows(IntegrationException.class, () -> module.authorize(store("Store A"), null,
				null, BigDecimal.ONE, payment("other", "x"), config(KEY_A), null));

		// IntegrationException(String) stores its text as the message code, and setMessageCode replaces it,
		// so getMessage() is null for these errors (unchanged behaviour); the message code is what callers see.
		assertNull(e.getMessage());
		assertEquals("message.payment.error", e.getMessageCode());
		assertTrue(stripe.requests().isEmpty());
	}

	static MerchantStore store(String name) {
		MerchantStore store = new MerchantStore();
		store.setStorename(name);
		store.setCode(name.replace(" ", "").toUpperCase());
		Currency currency = new Currency();
		currency.setCurrency(java.util.Currency.getInstance("CAD"));
		store.setCurrency(currency);
		return store;
	}

	static Payment payment(String key, String value) {
		Payment payment = new Payment();
		Map<String, String> meta = new HashMap<>();
		meta.put(key, value);
		payment.setPaymentMetaData(meta);
		return payment;
	}

	static IntegrationConfiguration config(String secretKey) {
		IntegrationConfiguration config = new IntegrationConfiguration();
		Map<String, String> keys = new HashMap<>();
		keys.put("secretKey", secretKey);
		keys.put("publishableKey", "pk_test_fake");
		config.setIntegrationKeys(keys);
		return config;
	}

	static Order order(String total) {
		Order order = new Order();
		order.setTotal(new BigDecimal(total));
		return order;
	}
}
