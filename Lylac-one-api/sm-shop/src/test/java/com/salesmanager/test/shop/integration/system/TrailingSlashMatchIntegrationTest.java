package com.salesmanager.test.shop.integration.system;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.OK;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * B5 (Spring Framework 7 removed trailing-slash matching): "/path/" is still handled by the "/path"
 * mapping (TrailingSlashMatchHandlerMapping), and the store-param guard and the security chains treat
 * "/path/" as before.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class TrailingSlashMatchIntegrationTest extends ServicesTestSupport {

	@Test
	public void trailingSlashReachesTheSameHandler() {
		assertEquals(OK, testRestTemplate.getForEntity("/api/v1/products?store=DEFAULT", String.class).getStatusCode());
		assertEquals(OK, testRestTemplate.getForEntity("/api/v1/products/?store=DEFAULT", String.class).getStatusCode());
	}

	@Test
	public void storeParamGuardStillAppliesWithTrailingSlash() {
		assertEquals(BAD_REQUEST, testRestTemplate.getForEntity("/api/v1/products", String.class).getStatusCode());
		assertEquals(BAD_REQUEST, testRestTemplate.getForEntity("/api/v1/products/", String.class).getStatusCode());
	}

	@Test
	public void privateApiStillNeedsATokenWithTrailingSlash() {
		assertEquals(UNAUTHORIZED, testRestTemplate.getForEntity("/api/v1/private/products?store=DEFAULT", String.class).getStatusCode());
		assertEquals(UNAUTHORIZED, testRestTemplate.getForEntity("/api/v1/private/products/?store=DEFAULT", String.class).getStatusCode());
	}

}
