package com.salesmanager.shop.model.storefront.review;

import java.io.Serializable;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.ArrayList;
import java.util.List;

/** A customer's review of a product from one of their delivered orders (storefront plan R4). */
@JsonIgnoreProperties(ignoreUnknown = true)
public class PersistableCustomerProductReview implements Serializable {

	private static final long serialVersionUID = 1L;

	private Integer rating;
	private String description;
	private Long orderId;

	public Integer getRating() { return rating; }
	public void setRating(Integer rating) { this.rating = rating; }
	public String getDescription() { return description; }
	public void setDescription(String description) { this.description = description; }
	public Long getOrderId() { return orderId; }
	public void setOrderId(Long orderId) { this.orderId = orderId; }
}
