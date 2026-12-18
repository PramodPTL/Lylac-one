package com.salesmanager.shop.store.security;

import org.springframework.stereotype.Component;

/** Issues and checks admin tokens, signed with the admin secret (ADR 0015). */
@Component
public class AdminTokenUtil extends JWTTokenUtil {

  private static final long serialVersionUID = 1L;

  static final String AUDIENCE = "lylac-admin";

  public AdminTokenUtil(JwtSecrets secrets) {
    super(secrets.adminSecret(), AUDIENCE);
  }
}
