package com.salesmanager.shop.model.storefront.review;

import java.io.Serializable;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.ArrayList;
import java.util.List;

/** Lylac-One's decision on a review: PUBLISHED or HIDDEN, with a reason (storefront plan R4). */
@JsonIgnoreProperties(ignoreUnknown = true)
public class ReviewDecisionRequest implements Serializable {

	private static final long serialVersionUID = 1L;

	private String status;
	private String reason;

	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
	public String getReason() { return reason; }
	public void setReason(String reason) { this.reason = reason; }
}
