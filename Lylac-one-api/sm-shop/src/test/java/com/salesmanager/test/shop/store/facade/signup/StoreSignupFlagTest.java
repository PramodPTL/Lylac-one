package com.salesmanager.test.shop.store.facade.signup;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;

import com.salesmanager.shop.store.facade.signup.StoreSignupFacadeImpl;

class StoreSignupFlagTest {

	@Test
	void signupIsClosedUnlessThePropertyOpensIt() {
		assertEquals(false, enabled(new MockEnvironment()));
		assertEquals(true, enabled(new MockEnvironment().withProperty("lylac.signup.enabled", "true")));
	}

	private Object enabled(MockEnvironment environment) {
		return ReflectionTestUtils.getField(
				new StoreSignupFacadeImpl(null, null, null, null, null, null, null, null, null, null, environment),
				"enabled");
	}
}
