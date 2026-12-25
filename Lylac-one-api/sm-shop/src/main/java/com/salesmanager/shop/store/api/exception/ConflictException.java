package com.salesmanager.shop.store.api.exception;

/** Answered as 409: the request clashes with existing data, for example a sign-in name that is already taken. */
public class ConflictException extends ServiceRuntimeException {

  private static final long serialVersionUID = 1L;

  public ConflictException(String message) {
    super("409", message);
  }

  /** A 409 with a code the caller can act on, such as OFFER_USED_UP (storefront plan §11.4). */
  public ConflictException(String errorCode, String message) {
    super(errorCode, message);
  }
}
