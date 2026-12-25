package com.salesmanager.shop.model.storefront.review;

import java.io.Serializable;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.ArrayList;
import java.util.List;

/** The pharmacy's reply to a review (storefront plan R4), up to 1,000 characters. */
@JsonIgnoreProperties(ignoreUnknown = true)
public class ReviewReplyRequest implements Serializable {

	private static final long serialVersionUID = 1L;

	private String reply;

	public String getReply() { return reply; }
	public void setReply(String reply) { this.reply = reply; }
}
