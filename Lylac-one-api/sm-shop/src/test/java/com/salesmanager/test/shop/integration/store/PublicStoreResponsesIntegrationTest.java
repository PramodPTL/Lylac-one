package com.salesmanager.test.shop.integration.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.http.HttpStatus.OK;

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.test.shop.common.ServicesTestSupport;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Lylac-One: no public store response carries payment settings. The unversioned
 * GET /api/store/{code} returned the core-model StoreFrontResponse, payment configuration
 * included, and is retired; the storefront reads /api/v1/merchant/store/{code}/details instead,
 * whose payment block holds only on/off flags and the provider name.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class PublicStoreResponsesIntegrationTest extends ServicesTestSupport {

	private static final Set<String> SAFE_PAYMENT_FIELDS = Set.of("codEnabled", "onlinePaymentEnabled", "upiEnabled",
			"paymentProvider", "active");

	@Test
	public void rawStorefrontEndpointIsGone() {
		assertEquals(NOT_FOUND, testRestTemplate.getForEntity("/api/store/DEFAULT", String.class).getStatusCode());
	}

	@Test
	public void publicStoreResponsesHaveNoPaymentSettings() throws Exception {
		ObjectMapper mapper = new ObjectMapper();
		for (String path : new String[] { "/api/v1/merchant/store/DEFAULT", "/api/v1/merchant/store/DEFAULT/details" }) {
			ResponseEntity<String> response = testRestTemplate.getForEntity(path, String.class);
			assertEquals(OK, response.getStatusCode(), path);
			checkPaymentBlocks(path, mapper.readTree(response.getBody()));
		}
	}

	/** Any object under a payment key may hold only the safe flags, never settings or keys. */
	private static void checkPaymentBlocks(String path, JsonNode node) {
		if (node.isObject()) {
			for (Map.Entry<String, JsonNode> field : node.properties()) {
				if (field.getKey().toLowerCase().contains("payment") && field.getValue().isObject()) {
					for (String name : field.getValue().propertyNames()) {
						assertTrue(SAFE_PAYMENT_FIELDS.contains(name), path + " exposes " + field.getKey() + "." + name);
					}
				}
				checkPaymentBlocks(path, field.getValue());
			}
		} else if (node.isArray()) {
			for (JsonNode child : node) {
				checkPaymentBlocks(path, child);
			}
		}
	}
}
