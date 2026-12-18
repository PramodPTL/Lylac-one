package com.salesmanager.shop.store.security;

import java.io.Serializable;

import jakarta.validation.constraints.NotEmpty;

/**
 * Body for setting a new password from a reset link (plan module 2.5). The reset token in the
 * URL proves who the customer is, so no username or current password is needed. Before this,
 * the endpoint took {@link PasswordRequest}, whose validation required both, so the reset page
 * could not succeed without sending made-up values.
 */
public class NewPasswordRequest implements Serializable {

  private static final long serialVersionUID = 1L;

  @NotEmpty(message = "{message.password.required}")
  private String password;

  @NotEmpty(message = "{message.password.required}")
  private String repeatPassword;

  public String getPassword() {
    return password;
  }

  public void setPassword(String password) {
    this.password = password;
  }

  public String getRepeatPassword() {
    return repeatPassword;
  }

  public void setRepeatPassword(String repeatPassword) {
    this.repeatPassword = repeatPassword;
  }
}
