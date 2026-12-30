package com.salesmanager.test.shop.integration.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.entity.EntityExists;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * Public (unauthenticated) email availability check used by the admin store
 * registration form.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class SignupEmailAvailabilityIntegrationTest extends ServicesTestSupport {

	private static final String URL = "/api/v1/store/signup/email/unique?email={email}";

	@Inject
	private TestRestTemplate testRestTemplate;

	private ResponseEntity<EntityExists> check(String email) {
		// no auth header on purpose: the endpoint is public
		return testRestTemplate.getForEntity(URL, EntityExists.class, email);
	}

	@Test
	public void existingAdminEmailIsTaken() {
		ResponseEntity<EntityExists> response = check("admin@lylac-one.com");
		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertNotNull(response.getBody());
		assertTrue(response.getBody().isExists());
	}

	@Test
	public void emailIsTrimmedAndLowerCased() {
		ResponseEntity<EntityExists> response = check("  Admin@Lylac-One.COM ");
		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertTrue(response.getBody().isExists());
	}

	@Test
	public void unknownEmailIsAvailable() {
		ResponseEntity<EntityExists> response = check("nobody-here@example.com");
		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertFalse(response.getBody().isExists());
	}

	@Test
	public void malformedEmailIsRejected() {
		ResponseEntity<String> response = testRestTemplate.getForEntity(URL, String.class, "not-an-email");
		assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
	}
}
