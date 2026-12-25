package com.salesmanager.shop.model.storefront.review;

import java.io.Serializable;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.ArrayList;
import java.util.List;

/** A customer's review of a pharmacy for one delivered order (storefront plan R4): 1 to 5 stars and optional words. */
@JsonIgnoreProperties(ignoreUnknown = true)
public class PersistableStoreReview implements Serializable {

	private static final long serialVersionUID = 1L;

	private Integer rating;
	private String body;

	public Integer getRating() { return rating; }
	public void setRating(Integer rating) { this.rating = rating; }
	public String getBody() { return body; }
	public void setBody(String body) { this.body = body; }
}
