package com.salesmanager.shop.model.storefront.review;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** A review as the pharmacy's staff and Lylac-One see it: the first name and the order number only, never contact details (storefront plan §11.3). */
public class ReadableStaffReview implements Serializable {

	private static final long serialVersionUID = 1L;

	private Long id;
	private String kind;
	private Integer rating;
	private String text;
	private String firstName;
	private Long orderId;
	private String productName;
	private String status;
	private String reply;
	private String repliedAt;
	private String createdAt;
	private boolean edited;
	private long reports;
	private String storeCode;

	public Long getId() { return id; }
	public void setId(Long id) { this.id = id; }
	public String getKind() { return kind; }
	public void setKind(String kind) { this.kind = kind; }
	public Integer getRating() { return rating; }
	public void setRating(Integer rating) { this.rating = rating; }
	public String getText() { return text; }
	public void setText(String text) { this.text = text; }
	public String getFirstName() { return firstName; }
	public void setFirstName(String firstName) { this.firstName = firstName; }
	public Long getOrderId() { return orderId; }
	public void setOrderId(Long orderId) { this.orderId = orderId; }
	public String getProductName() { return productName; }
	public void setProductName(String productName) { this.productName = productName; }
	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
	public String getReply() { return reply; }
	public void setReply(String reply) { this.reply = reply; }
	public String getRepliedAt() { return repliedAt; }
	public void setRepliedAt(String repliedAt) { this.repliedAt = repliedAt; }
	public String getCreatedAt() { return createdAt; }
	public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
	public boolean isEdited() { return edited; }
	public void setEdited(boolean edited) { this.edited = edited; }
	public long getReports() { return reports; }
	public void setReports(long reports) { this.reports = reports; }
	public String getStoreCode() { return storeCode; }
	public void setStoreCode(String storeCode) { this.storeCode = storeCode; }
}
