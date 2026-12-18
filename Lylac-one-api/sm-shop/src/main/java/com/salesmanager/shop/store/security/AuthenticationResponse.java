package com.salesmanager.shop.store.security;

import java.io.Serializable;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.salesmanager.shop.model.entity.Entity;

public class AuthenticationResponse extends Entity implements Serializable {
  public AuthenticationResponse() {}

  /**
   *
   */
  private static final long serialVersionUID = 1L;
  private String token;

  public AuthenticationResponse(Long userId, String token) {
    this.token = token;
    super.setId(userId);
  }

  public String getToken() {
    return token;
  }

  /**
   * Cookie session only (ADR 0024): the token is in the httpOnly cookie, not in {@link #getToken()},
   * and calls that change data send this in {@code X-CSRF-Token}.
   */
  @JsonInclude(JsonInclude.Include.NON_NULL)
  private String csrfToken;

  /** Cookie session only: when the session ends, in epoch milliseconds. */
  @JsonInclude(JsonInclude.Include.NON_NULL)
  private Long expires;

  public String getCsrfToken() {
    return csrfToken;
  }

  public void setCsrfToken(String csrfToken) {
    this.csrfToken = csrfToken;
  }

  public Long getExpires() {
    return expires;
  }

  public void setExpires(Long expires) {
    this.expires = expires;
  }

}
