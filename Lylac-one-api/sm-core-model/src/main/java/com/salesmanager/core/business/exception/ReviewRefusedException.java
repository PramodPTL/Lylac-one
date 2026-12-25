package com.salesmanager.core.business.exception;

/**
 * A review step the rules refuse (storefront plan §9.3). The reason says which answer the API gives:
 * NOT_FOUND for something that is not the caller's, CONFLICT for a state that forbids it (not
 * delivered, already reviewed, edit window over), INVALID for a value (prescription product, text),
 * TOO_MANY for the daily limit. The code is a stable name the storefront turns into words.
 */
public class ReviewRefusedException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public enum Reason {
		NOT_FOUND, CONFLICT, INVALID, TOO_MANY
	}

	private final Reason reason;
	private final String errorCode;

	public ReviewRefusedException(Reason reason, String errorCode, String message) {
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
