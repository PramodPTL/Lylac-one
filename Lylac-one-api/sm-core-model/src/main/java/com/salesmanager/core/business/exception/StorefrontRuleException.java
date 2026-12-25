package com.salesmanager.core.business.exception;

/**
 * A storefront step the rules refuse (storefront plan R4 and R5). The reason says which answer the
 * API gives: NOT_FOUND for something that is not the caller's, CONFLICT for a state that forbids it,
 * INVALID for a value, TOO_MANY for a limit. The code is a stable name the screens turn into words.
 */
public class StorefrontRuleException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public enum Reason {
		NOT_FOUND, CONFLICT, INVALID, TOO_MANY
	}

	private final Reason reason;
	private final String errorCode;

	public StorefrontRuleException(Reason reason, String errorCode, String message) {
		super(message);
		this.reason = reason;
		this.errorCode = errorCode;
	}

	public Reason getReason() {
		return reason;
	}

	public String getErrorCode() {
		return errorCode;
	}
}
