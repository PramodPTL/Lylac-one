package com.salesmanager.shop.model.storefront.review;

import java.io.Serializable;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.ArrayList;
import java.util.List;

/** A report of a review, with the reason (storefront plan R4). */
@JsonIgnoreProperties(ignoreUnknown = true)
public class ReviewReportRequest implements Serializable {

	private static final long serialVersionUID = 1L;

	private String reason;

	public String getReason() { return reason; }
	public void setReason(String reason) { this.reason = reason; }
}
