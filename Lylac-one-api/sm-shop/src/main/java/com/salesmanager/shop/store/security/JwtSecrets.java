package com.salesmanager.shop.store.security;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

/**
 * Reads and checks the token signing secrets (ADR 0015).
 *
 * <p>Secrets come from the environment ({@value #CUSTOMER_PROPERTY} and {@value #ADMIN_PROPERTY},
 * set from {@code LYLAC_JWT_CUSTOMER_SECRET} and {@code LYLAC_JWT_ADMIN_SECRET} in
 * application.properties). Outside the {@code dev} profile startup fails when a secret is missing,
 * shorter than {@value #MIN_BYTES} bytes, equal to the old committed default, or the same for both
 * roles. Under {@code dev} an unusable secret is replaced by a random one for this run only, so
 * tokens stop working after a restart.
 *
 * <p>Values are read from the Spring {@link Environment}, not with {@code @Value}: the legacy
 * placeholder configurer in sm-core only resolves its own properties files.
 */
@Component
public class JwtSecrets {

  static final String CUSTOMER_PROPERTY = "lylac.jwt.customer-secret";
  static final String ADMIN_PROPERTY = "lylac.jwt.admin-secret";
  static final int MIN_BYTES = 64;
  static final String OLD_DEFAULT = "aSecret";

  private static final Logger LOGGER = LoggerFactory.getLogger(JwtSecrets.class);

  private final byte[] customerSecret;
  private final byte[] adminSecret;

  @Autowired
  public JwtSecrets(Environment environment) {
    this(environment.getProperty(CUSTOMER_PROPERTY, ""),
        environment.getProperty(ADMIN_PROPERTY, ""),
        environment.acceptsProfiles(Profiles.of("dev")));
  }

  JwtSecrets(String customer, String admin, boolean devProfile) {
    this.customerSecret = resolve("customer", CUSTOMER_PROPERTY, customer, devProfile);
    this.adminSecret = resolve("admin", ADMIN_PROPERTY, admin, devProfile);
    if (Arrays.equals(customerSecret, adminSecret)) {
      throw new IllegalStateException(
          "The customer and admin token secrets must be different (ADR 0015).");
    }
  }

  public byte[] customerSecret() {
    return customerSecret.clone();
  }

  public byte[] adminSecret() {
    return adminSecret.clone();
  }

  private static byte[] resolve(String role, String property, String value, boolean devProfile) {
    String problem = problemWith(value);
    if (problem == null) {
      return value.getBytes(StandardCharsets.UTF_8);
    }
    if (!devProfile) {
      throw new IllegalStateException("The " + role + " token secret (" + property + ") " + problem
          + ". Set it to a random value of at least " + MIN_BYTES + " bytes (ADR 0015).");
    }
    LOGGER.warn("The {} token secret ({}) {}; using a random secret for this run only (dev profile). "
        + "Tokens will stop working after a restart.", role, property, problem);
    byte[] random = new byte[MIN_BYTES];
    new SecureRandom().nextBytes(random);
    return random;
  }

  static String problemWith(String value) {
    if (value == null || value.isBlank()) {
      return "is not set";
    }
    if (OLD_DEFAULT.equals(value.trim())) {
      return "is the old committed default";
    }
    if (value.getBytes(StandardCharsets.UTF_8).length < MIN_BYTES) {
      return "is shorter than " + MIN_BYTES + " bytes";
    }
    return null;
  }
}
