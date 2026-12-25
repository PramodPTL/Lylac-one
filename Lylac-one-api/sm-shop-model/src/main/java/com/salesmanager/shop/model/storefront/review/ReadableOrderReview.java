package com.salesmanager.shop.model.storefront.review;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** What a customer can review for one order (storefront plan §11.2): the pharmacy and the non-prescription products, with the reviews already written. */
public class ReadableOrderReview implements Serializable {

	private static final long serialVersionUID = 1L;

	private boolean canReview;
	private com.salesmanager.shop.model.catalog.product.ReadablePublicReview existing;
	private boolean editable;
	private List<ReadableOrderProductReview> products = new ArrayList<>();

	public boolean isCanReview() { return canReview; }
	public void setCanReview(boolean canReview) { this.canReview = canReview; }
	public com.salesmanager.shop.model.catalog.product.ReadablePublicReview getExisting() { return existing; }
	public void setExisting(com.salesmanager.shop.model.catalog.product.ReadablePublicReview existing) { this.existing = existing; }
	public boolean isEditable() { return editable; }
	public void setEditable(boolean editable) { this.editable = editable; }
	public List<ReadableOrderProductReview> getProducts() { return products; }
	public void setProducts(List<ReadableOrderProductReview> products) { this.products = products; }
}
