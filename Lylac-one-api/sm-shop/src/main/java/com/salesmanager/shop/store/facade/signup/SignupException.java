package com.salesmanager.shop.store.facade.signup;

import org.springframework.http.HttpStatus;

/** Signup failure whose message is safe to show to an anonymous caller. */
public class SignupException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	private final HttpStatus status;

	public SignupException(HttpStatus status, String message) {
		super(message);
		this.status = status;
	}

	public HttpStatus getStatus() {
		return status;
	}
}
