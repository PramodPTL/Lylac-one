package com.salesmanager.test.shop.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.shop.store.api.exception.ConstraintException;
import com.salesmanager.shop.store.api.exception.ErrorEntity;
import com.salesmanager.shop.store.api.exception.GenericRuntimeException;
import com.salesmanager.shop.store.api.exception.RestErrorHandler;
import com.salesmanager.shop.store.api.exception.ServiceRuntimeException;

/** What an API error tells the caller (system audit BE-4). */
class RestErrorHandlerTest {

  private static final String SECRET = "could not execute statement [insert into SALESMANAGER.USERS]";

  private final RestErrorHandler handler = new RestErrorHandler();

  @Test
  void anUnexpectedErrorDoesNotRepeatItsOwnText() {
    // Without a cause the handler itself used to fail.
    assertResponse(handler.handleUnexpected(new IllegalStateException(SECRET)), HttpStatus.INTERNAL_SERVER_ERROR,
        "Something went wrong. Please try again.");
  }

  @Test
  void aWrappedErrorKeepsTheMessageWrittenForTheCallerOnly() {
    ErrorEntity error = handler.handleServiceException(
        new ServiceRuntimeException("Cannot save the user", new RuntimeException(SECRET)));
    assertEquals("Cannot save the user", error.getMessage());

    error = handler.handleServiceException(new ServiceRuntimeException(new RuntimeException(SECRET)));
    assertEquals("The request could not be completed", error.getMessage());

    error = handler.handleServiceException(new ServiceRuntimeException(
        new ServiceException(ServiceException.EXCEPTION_VALIDATION, "The order cannot move to DELIVERED")));
    assertEquals("The order cannot move to DELIVERED", error.getMessage());
  }

  @Test
  void aRejectedRequestKeepsItsStatus() {
    assertEquals(HttpStatus.METHOD_NOT_ALLOWED,
        handler.handleUnexpected(new HttpRequestMethodNotSupportedException(HttpMethod.PATCH.name())).getStatusCode());
    assertResponse(handler.handleUnexpected(new AccessDeniedException(SECRET)), HttpStatus.FORBIDDEN, "Not allowed");
  }

  @Test
  void theCodeOfAGenericErrorIsItsStatus() {
    assertResponse(handler.handleGeneric(new GenericRuntimeException("412", "Order not found")),
        HttpStatus.PRECONDITION_FAILED, "Order not found");
    assertResponse(handler.handleGeneric(new ConstraintException("Already used")), HttpStatus.CONFLICT, "Already used");
    assertResponse(handler.handleGeneric(new GenericRuntimeException(new RuntimeException(SECRET))),
        HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong. Please try again.");
  }

  private static void assertResponse(ResponseEntity<ErrorEntity> response, HttpStatus status, String message) {
    assertEquals(status, response.getStatusCode());
    assertEquals(message, response.getBody().getMessage());
  }
}
