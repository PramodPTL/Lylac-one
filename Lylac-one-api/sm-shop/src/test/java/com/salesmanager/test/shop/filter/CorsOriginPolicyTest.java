package com.salesmanager.test.shop.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import com.lylac.erp.common.context.ErpContextResolver;
import com.salesmanager.shop.filter.CorsOriginPolicy;

public class CorsOriginPolicyTest {

	private final CorsOriginPolicy policy =
			new CorsOriginPolicy(" https://shop.example.in/ , https://admin.example.in ");

	@Test
	public void allowsListedOriginsIgnoringCaseAndTrailingSlash() {
		assertTrue(policy.isAllowed("https://shop.example.in"));
		assertTrue(policy.isAllowed("HTTPS://Admin.Example.in/"));
	}

	@Test
	public void rejectsOtherBlankAndWildcardOrigins() {
		assertFalse(policy.isAllowed("https://evil.example.com"));
		assertFalse(policy.isAllowed("https://shop.example.in.evil.com"));
		assertFalse(policy.isAllowed(null));
		assertFalse(policy.isAllowed(" "));
		assertFalse(policy.isAllowed("*"));
	}

	@Test
	public void emptyConfigurationAllowsNothing() {
		CorsOriginPolicy empty = new CorsOriginPolicy("");
		assertFalse(empty.isAllowed("http://localhost:3000"));
		assertTrue(empty.getAllowedOrigins().isEmpty());
	}

	@Test
	public void allowedOriginGetsCorsHeadersWithCredentials() {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/products");
		request.addHeader("Origin", "https://shop.example.in");
		MockHttpServletResponse response = new MockHttpServletResponse();

		policy.apply(request, response);

		assertEquals("https://shop.example.in", response.getHeader("Access-Control-Allow-Origin"));
		assertEquals("true", response.getHeader("Access-Control-Allow-Credentials"));
		assertEquals("Origin", response.getHeader("Vary"));
	}

	/** Without it the browser blocks every ERP call of the admin once a branch is chosen. */
	@Test
	public void allowedOriginMaySendTheErpBranchHeader() {
		MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", "/api/v1/private/erp/context");
		request.addHeader("Origin", "https://admin.example.in");
		MockHttpServletResponse response = new MockHttpServletResponse();

		policy.apply(request, response);

		assertTrue(Arrays.asList(response.getHeader("Access-Control-Allow-Headers").split(",\\s*"))
				.contains(ErpContextResolver.BRANCH_HEADER));
	}

	@Test
	public void otherOriginGetsNoCorsHeaders() {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/products");
		request.addHeader("Origin", "https://evil.example.com");
		MockHttpServletResponse response = new MockHttpServletResponse();

		policy.apply(request, response);

		assertNull(response.getHeader("Access-Control-Allow-Origin"));
		assertNull(response.getHeader("Access-Control-Allow-Credentials"));
	}

	@Test
	public void varyIsAddedOnceWhenAppliedTwice() {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/products");
		request.addHeader("Origin", "https://shop.example.in");
		MockHttpServletResponse response = new MockHttpServletResponse();

		policy.apply(request, response);
		policy.apply(request, response);

		assertEquals(1, response.getHeaders("Vary").size());
	}
}
