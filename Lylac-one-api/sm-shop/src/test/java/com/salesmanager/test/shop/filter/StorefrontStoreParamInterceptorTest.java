package com.salesmanager.test.shop.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import com.salesmanager.shop.store.api.exception.RestApiException;
import com.salesmanager.shop.store.api.filter.StorefrontStoreParamInterceptor;

public class StorefrontStoreParamInterceptorTest {

	private final StorefrontStoreParamInterceptor interceptor = new StorefrontStoreParamInterceptor();

	@Test
	public void allowsRequestWithStoreParam() {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/products");
		request.setParameter("store", "PHARMA1");

		assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), new Object()));
	}

	@Test
	public void rejectsRequestWithoutStoreParam() {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/products");

		try {
			interceptor.preHandle(request, new MockHttpServletResponse(), new Object());
			throw new AssertionError("Expected RestApiException");
		} catch (RestApiException e) {
			assertEquals(StorefrontStoreParamInterceptor.ERROR_CODE, e.getErrorCode());
			assertEquals(StorefrontStoreParamInterceptor.ERROR_MESSAGE, e.getErrorMessage());
		}
	}

	@Test
	public void rejectsRequestWithBlankStoreParam() {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/search");
		request.setParameter("store", "  ");

		assertThrows(RestApiException.class,
				() -> interceptor.preHandle(request, new MockHttpServletResponse(), new Object()));
	}

	@Test
	public void allowsCorsPreflight() {
		MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", "/api/v1/products");

		assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), new Object()));
	}

}
