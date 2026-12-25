package com.salesmanager.shop.model.catalog.product;

import java.io.Serializable;

/**
 * A review as anyone may read it, signed in or not (storefront plan §11.4, problem P1).
 *
 * <p>It carries only what a shopper needs and nothing that identifies or reaches the reviewer:
 * never an email address, phone number, address, sign-in name or last name. Keep it that way; a
 * test fails if any of those fields appears in a public answer.
 */
public class ReadablePublicReview implements Serializable {

  private static final long serialVersionUID = 1L;

  private Long id;
  private Integer rating;
  private String text;
  /** Month the review was written, {@code yyyy-MM}, so the exact day is not exposed. */
  private String month;
  private String firstName;
  /** True when the review is tied to a delivered order at this store (release R4). */
  private boolean verified;
  private boolean edited;
  private String reply;
  private String repliedAt;

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public Integer getRating() {
    return rating;
  }

  public void setRating(Integer rating) {
    this.rating = rating;
  }

  public String getText() {
    return text;
  }

  public void setText(String text) {
    this.text = text;
  }

  public String getMonth() {
    return month;
  }

  public void setMonth(String month) {
    this.month = month;
  }

  public String getFirstName() {
    return firstName;
  }

  public void setFirstName(String firstName) {
    this.firstName = firstName;
  }

  public boolean isVerified() {
    return verified;
  }

  public void setVerified(boolean verified) {
    this.verified = verified;
  }

  public boolean isEdited() {
    return edited;
  }

  public void setEdited(boolean edited) {
    this.edited = edited;
  }

  public String getReply() {
    return reply;
  }

  public void setReply(String reply) {
    this.reply = reply;
  }

  public String getRepliedAt() {
    return repliedAt;
  }

  public void setRepliedAt(String repliedAt) {
    this.repliedAt = repliedAt;
  }
}
