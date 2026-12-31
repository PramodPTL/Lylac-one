package com.lylac.erp.common.error;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** Maps errors raised by ERP controllers (and the ERP context interceptor) to JSON responses. */
@RestControllerAdvice(basePackages = "com.lylac.erp")
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ErpExceptionHandler {

	@ExceptionHandler(ErpException.class)
	public ResponseEntity<ErpErrorResponse> erp(ErpException e) {
		return ResponseEntity.status(e.getStatus())
				.body(new ErpErrorResponse(e.getStatus().value(), e.getCode(), e.getMessage(), e.getDetails()));
	}

	@ExceptionHandler({ HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
			IllegalArgumentException.class })
	public ResponseEntity<ErpErrorResponse> badRequest(Exception e) {
		return ResponseEntity.badRequest()
				.body(new ErpErrorResponse(400, "INVALID", "The request is not valid: " + shortMessage(e)));
	}

	@ExceptionHandler(DataIntegrityViolationException.class)
	public ResponseEntity<ErpErrorResponse> integrity(DataIntegrityViolationException e) {
		return ResponseEntity.status(HttpStatus.CONFLICT)
				.body(new ErpErrorResponse(409, "CONSTRAINT", "The change breaks a data rule and was refused"));
	}

	@ExceptionHandler(OptimisticLockingFailureException.class)
	public ResponseEntity<ErpErrorResponse> stale(OptimisticLockingFailureException e) {
		return ResponseEntity.status(HttpStatus.CONFLICT)
				.body(new ErpErrorResponse(409, "STALE", "Someone else changed this record; reload and try again"));
	}

	private static String shortMessage(Exception e) {
		String m = e.getMessage();
		if (m == null) {
			return e.getClass().getSimpleName();
		}
		return m.length() > 200 ? m.substring(0, 200) : m;
	}
}
