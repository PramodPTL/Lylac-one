package com.lylac.erp.common.error;

import org.springframework.http.HttpStatus;

/** Base of the errors ERP code throws; ErpExceptionHandler maps each to its HTTP status. */
public class ErpException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	private final HttpStatus status;
	private final String code;

	public ErpException(HttpStatus status, String code, String message) {
		super(message);
		this.status = status;
		this.code = code;
	}

	public HttpStatus getStatus() {
		return status;
	}

	public String getCode() {
		return code;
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
}
