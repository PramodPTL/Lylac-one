package com.lylac.erp.common.error;

/** Body of every ERP error response. */
public record ErpErrorResponse(int status, String code, String message) {
}
