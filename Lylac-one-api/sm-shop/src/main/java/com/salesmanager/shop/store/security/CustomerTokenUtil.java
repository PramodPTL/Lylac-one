package com.salesmanager.shop.store.security;

import org.springframework.stereotype.Component;

/** Issues and checks customer tokens, signed with the customer secret (ADR 0015). */
@Component
public class CustomerTokenUtil extends JWTTokenUtil {

  private static final long serialVersionUID = 1L;

  static final String AUDIENCE = "lylac-customer";

  public CustomerTokenUtil(JwtSecrets secrets) {
    super(secrets.customerSecret(), AUDIENCE);
  }
}
