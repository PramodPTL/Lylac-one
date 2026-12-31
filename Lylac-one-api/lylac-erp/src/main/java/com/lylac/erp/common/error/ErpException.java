package com.lylac.erp.common.error;

import java.util.Map;

import org.springframework.http.HttpStatus;

/** Base of the errors ERP code throws; ErpExceptionHandler maps each to its HTTP status. */
public class ErpException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	private final HttpStatus status;
	private final String code;
	private final transient Map<String, Object> details;

	public ErpException(HttpStatus status, String code, String message) {
		this(status, code, message, null);
	}

	/** {@code details} go into the response beside the message, for a screen to act on (such as a unit to show). */
	public ErpException(HttpStatus status, String code, String message, Map<String, Object> details) {
		super(message);
		this.status = status;
		this.code = code;
		this.details = details;
	}

	public HttpStatus getStatus() {
		return status;
	}

	public String getCode() {
		return code;
	}

	public Map<String, Object> getDetails() {
		return details;
	}

	/** 404: also used when a record belongs to another business or branch, so its existence is not revealed. */
	public static ErpException notFound(String what) {
		return new ErpException(HttpStatus.NOT_FOUND, "NOT_FOUND", what + " not found");
	}

	public static ErpException forbidden(String message) {
		return new ErpException(HttpStatus.FORBIDDEN, "FORBIDDEN", message);
	}

	public static ErpException featureDisabled(String feature) {
		return new ErpException(HttpStatus.FORBIDDEN, "FEATURE_DISABLED",
				"The feature " + feature + " is not in this business's plan");
	}

	public static ErpException invalid(String message) {
		return new ErpException(HttpStatus.BAD_REQUEST, "INVALID", message);
	}

	public static ErpException conflict(String code, String message) {
		return new ErpException(HttpStatus.CONFLICT, code, message);
	}

	public static ErpException conflict(String code, String message, Map<String, Object> details) {
		return new ErpException(HttpStatus.CONFLICT, code, message, details);
	}
}
