package com.lylac.erp.common.error;

import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Body of every ERP error response; {@code details} only when the error carries facts a screen acts on. */
public record ErpErrorResponse(int status, String code, String message,
		@JsonInclude(JsonInclude.Include.NON_NULL) Map<String, Object> details) {

	public ErpErrorResponse(int status, String code, String message) {
		this(status, code, message, null);
	}
}
