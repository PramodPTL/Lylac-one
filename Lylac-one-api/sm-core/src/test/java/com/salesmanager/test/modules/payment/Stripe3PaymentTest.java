package com.salesmanager.test.modules.payment;

import static com.salesmanager.test.modules.payment.StripePaymentTest.config;
import static com.salesmanager.test.modules.payment.StripePaymentTest.order;
import static com.salesmanager.test.modules.payment.StripePaymentTest.payment;
import static com.salesmanager.test.modules.payment.StripePaymentTest.store;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.modules.integration.payment.impl.Stripe3Payment;
import com.salesmanager.core.business.utils.ProductPriceUtils;
import com.salesmanager.core.model.payments.Transaction;
import com.salesmanager.core.model.payments.TransactionType;
import com.salesmanager.core.modules.integration.IntegrationException;
import com.stripe.Stripe;

/**
 * Stripe3Payment (module "stripe3", PaymentIntents) against a local Stripe stub. No network, fake keys only.
 */
public class Stripe3PaymentTest {

	private static final String KEY_A = "sk_test_storeA_fake";
	private static final String KEY_B = "sk_test_storeB_fake";

	private static final String INTENT = "{\"id\":\"pi_1\",\"object\":\"payment_intent\",\"status\":\"requires_capture\","
			+ "\"client_secret\":\"pi_1_secret_fake\"}";
	private static final String CAPTURED = "{\"id\":\"pi_1\",\"object\":\"payment_intent\",\"status\":\"succeeded\"}";

	private StripeStubServer stripe;
	private Stripe3Payment module;

	@BeforeEach
	public void setUp() throws Exception {
		stripe = new StripeStubServer();
		module = new Stripe3Payment();
		ReflectionTestUtils.setField(module, "productPriceUtils", new ProductPriceUtils());
	}

	@AfterEach
	public void tearDown() {
		stripe.close();
	}

	@Test
	public void initTransactionCreatesAManualCapturePaymentIntent() throws Exception {
		stripe.on("POST", "/v1/payment_intents", 200, INTENT);

		Transaction t = module.initTransaction(store("Store A"), null, new BigDecimal("12.50"), payment("x", "y"),
				config(KEY_A), null);

		StripeStubServer.Recorded r = stripe.requests().get(0);
		assertEquals("POST /v1/payment_intents", r.method + " " + r.path);
		assertEquals("Bearer " + KEY_A, r.authorization);
		assertEquals("CAD", r.form.get("currency"));
		assertEquals("1250", r.form.get("amount"));
		assertEquals("manual", r.form.get("capture_method"));

		assertEquals(TransactionType.AUTHORIZE, t.getTransactionType());
		assertEquals("pi_1", t.getTransactionDetails().get("TRANSACTIONID"));
		assertEquals("pi_1", t.getTransactionDetails().get("TRNORDERNUMBER"));
		assertEquals("requires_capture", t.getTransactionDetails().get("TRNAPPROVED"));
		assertEquals("pi_1_secret_fake", t.getTransactionDetails().get("INTENTSECRET"));
		assertNull(Stripe.apiKey);
	}

	@Test
	public void authorizeRetrievesThePaymentIntentFromTheFrontend() throws Exception {
		stripe.on("GET", "/v1/payment_intents/pi_1", 200, INTENT);

		Transaction t = module.authorize(store("Store A"), null, null, new BigDecimal("12.50"),
				payment("stripe_token", "pi_1"), config(KEY_A), null);

		assertEquals("GET /v1/payment_intents/pi_1", stripe.requests().get(0).method + " " + stripe.requests().get(0).path);
		assertEquals(TransactionType.AUTHORIZE, t.getTransactionType());
		assertEquals("pi_1", t.getTransactionDetails().get("TRANSACTIONID"));
		assertEquals("requires_capture", t.getTransactionDetails().get("TRNAPPROVED"));
		assertEquals("pi_1", t.getTransactionDetails().get("TRNORDERNUMBER"));
	}

	@Test
	public void captureSendsTheOrderTotalAndATruncatedStatementDescriptor() throws Exception {
		stripe.on("GET", "/v1/payment_intents/pi_1", 200, INTENT)
				.on("POST", "/v1/payment_intents/pi_1/capture", 200, CAPTURED);

		Transaction authorized = new Transaction();
		authorized.getTransactionDetails().put("TRNORDERNUMBER", "pi_1");
		authorized.getTransactionDetails().put("TRANSACTIONID", "pi_1");

		Transaction t = module.capture(store("A Pharmacy With A Very Long Name"), null, order("20.00"), authorized,
				config(KEY_A), null);

		StripeStubServer.Recorded r = stripe.requests().get(1);
		assertEquals("POST /v1/payment_intents/pi_1/capture", r.method + " " + r.path);
		assertEquals("Bearer " + KEY_A, r.authorization);
		assertEquals("2000", r.form.get("amount_to_capture"));
		assertEquals("A Pharmacy With A Very", r.form.get("statement_descriptor"));
		assertEquals(TransactionType.CAPTURE, t.getTransactionType());
		assertEquals("succeeded", t.getTransactionDetails().get("TRNAPPROVED"));
		assertEquals("pi_1", t.getTransactionDetails().get("TRNORDERNUMBER"));
	}

	@Test
	public void authorizeAndCaptureCapturesThePaymentIntent() throws Exception {
		stripe.on("GET", "/v1/payment_intents/pi_1", 200, INTENT)
				.on("POST", "/v1/payment_intents/pi_1/capture", 200, CAPTURED);

		Transaction t = module.authorizeAndCapture(store("Store A"), null, null, new BigDecimal("7.10"),
				payment("paymentToken", "pi_1"), config(KEY_A), null);

		StripeStubServer.Recorded r = stripe.requests().get(1);
		assertEquals("710", r.form.get("amount_to_capture"));
		assertEquals("Store A", r.form.get("statement_descriptor"));
		assertEquals(TransactionType.AUTHORIZECAPTURE, t.getTransactionType());
		assertEquals("pi_1", t.getTransactionDetails().get("TRANSACTIONID"));
	}

	@Test
	public void refundCreatesARefundForThePaymentIntent() throws Exception {
		stripe.on("GET", "/v1/payment_intents/pi_1", 200, CAPTURED)
				.on("POST", "/v1/refunds", 200, "{\"id\":\"re_9\",\"object\":\"refund\",\"reason\":null}");

		Transaction captured = new Transaction();
		captured.getTransactionDetails().put("TRNORDERNUMBER", "pi_1");

		Transaction t = module.refund(false, store("Store A"), captured, order("20.00"), new BigDecimal("20.00"),
				config(KEY_A), null);

		StripeStubServer.Recorded r = stripe.requests().get(1);
		assertEquals("POST /v1/refunds", r.method + " " + r.path);
		assertEquals("pi_1", r.form.get("payment_intent"));
		assertEquals("2000", r.form.get("amount"));
		assertEquals("re_9", t.getTransactionDetails().get("TRNORDERNUMBER"));
		assertNull(t.getTransactionDetails().get("TRNAPPROVED"));
	}

	@Test
	public void eachStoreSendsItsOwnSecretKey() throws Exception {
		stripe.on("GET", "/v1/payment_intents/pi_1", 200, INTENT);

		module.authorize(store("Store A"), null, null, BigDecimal.ONE, payment("stripe_token", "pi_1"), config(KEY_A), null);
		module.authorize(store("Store B"), null, null, BigDecimal.ONE, payment("stripe_token", "pi_1"), config(KEY_B), null);

		List<StripeStubServer.Recorded> calls = stripe.requests();
		assertEquals("Bearer " + KEY_A, calls.get(0).authorization);
		assertEquals("Bearer " + KEY_B, calls.get(1).authorization);
	}

	@Test
	public void declinedCardOnCaptureMapsToPaymentDeclined() {
		stripe.on("GET", "/v1/payment_intents/pi_1", 200, INTENT)
				.on("POST", "/v1/payment_intents/pi_1/capture", 402, "{\"error\":{\"type\":\"card_error\","
						+ "\"code\":\"card_declined\",\"decline_code\":\"card_declined\",\"message\":\"Declined.\"}}");

		Transaction authorized = new Transaction();
		authorized.getTransactionDetails().put("TRNORDERNUMBER", "pi_1");

		IntegrationException e = assertThrows(IntegrationException.class,
				() -> module.capture(store("Store A"), null, order("1.00"), authorized, config(KEY_A), null));

		assertEquals(ServiceException.EXCEPTION_PAYMENT_DECLINED, e.getExceptionType());
		assertEquals("message.payment.declined", e.getMessageCode());
	}

	@Test
	public void missingSecretKeyFailsWithoutCallingStripe() {
		IntegrationException e = assertThrows(IntegrationException.class,
				() -> module.initTransaction(store("Store A"), null, BigDecimal.ONE, payment("x", "y"), config(""), null));

		// IntegrationException(String) stores its text as the message code, and setMessageCode replaces it,
		// so getMessage() is null for these errors (unchanged behaviour); the message code is what callers see.
		assertNull(e.getMessage());
		assertEquals("message.payment.error", e.getMessageCode());
		assertEquals(IntegrationException.TRANSACTION_EXCEPTION, e.getErrorCode());
		assertTrue(stripe.requests().isEmpty());
	}
}
