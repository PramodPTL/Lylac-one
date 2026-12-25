package com.salesmanager.shop.model.storefront.article;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** A reviewer's approval of an article. */
@JsonIgnoreProperties(ignoreUnknown = true)
public class ArticleApprovalRequest implements Serializable {

	private static final long serialVersionUID = 1L;

	private Long reviewerId;

	public Long getReviewerId() { return reviewerId; }
	public void setReviewerId(Long reviewerId) { this.reviewerId = reviewerId; }
}
