package com.salesmanager.shop.store.security;

import java.util.Map;
import java.util.Objects;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import com.salesmanager.shop.store.security.user.JWTUser;

/**
 * Issues and checks customer tokens, signed with the customer secret (ADR 0015).
 *
 * <p>Audit SEC-03: each token carries the customer's token version (claim {@value #CLAIM_TOKEN_VERSION}),
 * and a token whose version is not the customer's current one is refused, on every request and on
 * refresh. A password change or a sign-out raises the version, so every older token stops working.
 * A token with no version claim counts as version 0, the version every account starts with.
 */
@Component
public class CustomerTokenUtil extends JWTTokenUtil {

  private static final long serialVersionUID = 1L;

  static final String AUDIENCE = "lylac-customer";

  static final String CLAIM_TOKEN_VERSION = "tv";

  public CustomerTokenUtil(JwtSecrets secrets) {
    super(secrets.customerSecret(), AUDIENCE);
  }

  @Override
  public String generateToken(UserDetails userDetails) {
    return generateToken(userDetails, Map.of(CLAIM_TOKEN_VERSION, currentVersion(userDetails)));
  }

  @Override
  public Boolean validateToken(String token, UserDetails userDetails) {
    return super.validateToken(token, userDetails) && hasCurrentVersion(token, userDetails);
  }

  /** True when the token carries the customer's current token version. */
  public boolean hasCurrentVersion(String token, UserDetails userDetails) {
    Number claimed = getClaimFromToken(token, claims -> claims.get(CLAIM_TOKEN_VERSION, Number.class));
    return Objects.equals(claimed == null ? 0 : claimed.intValue(), currentVersion(userDetails));
  }

  private static int currentVersion(UserDetails userDetails) {
    Integer version = userDetails instanceof JWTUser user ? user.getTokenVersion() : null;
    return version == null ? 0 : version;
  }
}
