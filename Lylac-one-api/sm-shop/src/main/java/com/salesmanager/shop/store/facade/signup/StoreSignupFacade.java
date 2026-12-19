package com.salesmanager.shop.store.facade.signup;

import com.salesmanager.shop.model.marketplace.ReadableStoreSignup;
import com.salesmanager.shop.model.marketplace.SignupStore;

/** Public pharmacy registration: one store, its owner user and the link between them. */
public interface StoreSignupFacade {

	/**
	 * Creates the store and its owner in one transaction.
	 *
	 * @throws SignupException when signup is disabled, the request is rejected or it fails
	 */
	ReadableStoreSignup signup(SignupStore request);

	/** True when an admin user already uses the email as login name. */
	boolean isEmailRegistered(String email);
}
