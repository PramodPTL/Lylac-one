package com.salesmanager.shop.store.security;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Builds an HS512 token by hand, byte for byte as jjwt 0.8 did: the secret string is
 * Base64-decoded into the HMAC key and the audience is written as one string. Tests use it for
 * tokens jjwt 0.12+ will not sign, such as one signed with the old Shopizer default "aSecret"
 * (too short a key), and for tokens issued before the jjwt update.
 */
public final class HandSignedTokens {

  private HandSignedTokens() {
  }

  public static String hs512(String subject, String audience, String base64Secret, long issuedAtSeconds,
      long expiresAtSeconds) {
    String header = encode("{\"alg\":\"HS512\"}");
    String payload = encode("{\"sub\":\"" + subject + "\",\"aud\":\"" + audience + "\",\"iat\":" + issuedAtSeconds
        + ",\"exp\":" + expiresAtSeconds + "}");
    String signingInput = header + "." + payload;
    try {
      Mac mac = Mac.getInstance("HmacSHA512");
      mac.init(new SecretKeySpec(Base64.getDecoder().decode(base64Secret), "HmacSHA512"));
      byte[] signature = mac.doFinal(signingInput.getBytes(StandardCharsets.US_ASCII));
      return signingInput + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(signature);
    } catch (Exception e) {
      throw new IllegalStateException("Could not sign the test token", e);
    }
  }

  /** The old default-secret admin token the realm tests forge: valid for ten minutes from now. */
  public static String oldDefaultAdminToken() {
    long now = System.currentTimeMillis() / 1000;
    return hs512("admin@lylac-one.com", "api", "aSecret", now, now + 600);
  }

  private static String encode(String json) {
    return Base64.getUrlEncoder().withoutPadding().encodeToString(json.getBytes(StandardCharsets.UTF_8));
  }
}
