package com.salesmanager.shop.store.security;

import java.util.Map;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

/**
 * Issues and checks admin tokens, signed with the admin secret (ADR 0015). Each admin token names
 * the admin's store in the claim {@value #STORE_CLAIM} (ADR 0024).
 */
@Component
public class AdminTokenUtil extends JWTTokenUtil {

  private static final long serialVersionUID = 1L;

  static final String AUDIENCE = "lylac-admin";

  public static final String STORE_CLAIM = "store";

  public AdminTokenUtil(JwtSecrets secrets) {
    super(secrets.adminSecret(), AUDIENCE);
  }

  /** An admin token for a user of the given store. */
  public String generateToken(UserDetails userDetails, String storeCode) {
    return generateToken(userDetails, Map.of(STORE_CLAIM, storeCode));
  }

  /** The store the token was issued for, or null for a token without one. */
  public String getStoreFromToken(String token) {
    return getClaimFromToken(token, claims -> claims.get(STORE_CLAIM, String.class));
  }
}
