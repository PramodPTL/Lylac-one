package com.salesmanager.shop.model.storefront.review;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** One product of a delivered order: whether it can still be reviewed, and the customer's review if written. */
public class ReadableOrderProductReview implements Serializable {

	private static final long serialVersionUID = 1L;

	private Long productId;
	private String sku;
	private String name;
	private boolean canReview;
	private com.salesmanager.shop.model.catalog.product.ReadablePublicReview review;

	public Long getProductId() { return productId; }
	public void setProductId(Long productId) { this.productId = productId; }
	public String getSku() { return sku; }
	public void setSku(String sku) { this.sku = sku; }
	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public boolean isCanReview() { return canReview; }
	public void setCanReview(boolean canReview) { this.canReview = canReview; }
	public com.salesmanager.shop.model.catalog.product.ReadablePublicReview getReview() { return review; }
	public void setReview(com.salesmanager.shop.model.catalog.product.ReadablePublicReview review) { this.review = review; }
}
