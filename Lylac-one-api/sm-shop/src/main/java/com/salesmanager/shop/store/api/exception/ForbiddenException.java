package com.salesmanager.shop.store.api.exception;

/** Answered as 403: the caller is signed in but may not do this. */
public class ForbiddenException extends ServiceRuntimeException {

  private static final long serialVersionUID = 1L;

  public ForbiddenException(String message) {
    super("403", message);
  }
}
