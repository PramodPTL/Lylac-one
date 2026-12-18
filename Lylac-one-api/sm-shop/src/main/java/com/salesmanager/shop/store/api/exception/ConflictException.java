package com.salesmanager.shop.store.api.exception;

/** Answered as 409: the request clashes with existing data, for example a sign-in name that is already taken. */
public class ConflictException extends ServiceRuntimeException {

  private static final long serialVersionUID = 1L;

  public ConflictException(String message) {
    super("409", message);
  }
}
