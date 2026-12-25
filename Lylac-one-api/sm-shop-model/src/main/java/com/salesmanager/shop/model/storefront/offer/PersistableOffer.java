package com.salesmanager.shop.model.storefront.offer;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * An offer as the pharmacy saves it (storefront plan §11.4): code 3 to 20 capital letters and
 * digits, title up to 80 characters, terms up to 500, kind PERCENT or FLAT, dates as India time
 * {@code yyyy-MM-dd'T'HH:mm} (the end minute included), and status ACTIVE or ENDED.
 */
public class PersistableOffer {

	private String code;
	private String title;
	private String terms;
	private String kind;
	private BigDecimal value;
	private BigDecimal minOrder;
	private BigDecimal maxDiscount;
	private String startsAt;
	private String endsAt;
	private Integer totalLimit;
	private Integer customerLimit;
	private List<Long> categoryIds = new ArrayList<>();
	private String status;

	public String getCode() { return code; }
	public void setCode(String code) { this.code = code; }
	public String getTitle() { return title; }
	public void setTitle(String title) { this.title = title; }
	public String getTerms() { return terms; }
	public void setTerms(String terms) { this.terms = terms; }
	public String getKind() { return kind; }
	public void setKind(String kind) { this.kind = kind; }
	public BigDecimal getValue() { return value; }
	public void setValue(BigDecimal value) { this.value = value; }
	public BigDecimal getMinOrder() { return minOrder; }
	public void setMinOrder(BigDecimal minOrder) { this.minOrder = minOrder; }
	public BigDecimal getMaxDiscount() { return maxDiscount; }
	public void setMaxDiscount(BigDecimal maxDiscount) { this.maxDiscount = maxDiscount; }
	public String getStartsAt() { return startsAt; }
	public void setStartsAt(String startsAt) { this.startsAt = startsAt; }
	public String getEndsAt() { return endsAt; }
	public void setEndsAt(String endsAt) { this.endsAt = endsAt; }
	public Integer getTotalLimit() { return totalLimit; }
	public void setTotalLimit(Integer totalLimit) { this.totalLimit = totalLimit; }
	public Integer getCustomerLimit() { return customerLimit; }
	public void setCustomerLimit(Integer customerLimit) { this.customerLimit = customerLimit; }
	public List<Long> getCategoryIds() { return categoryIds; }
	public void setCategoryIds(List<Long> categoryIds) { this.categoryIds = categoryIds; }
	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
}
