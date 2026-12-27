package com.salesmanager.core.model.order;

import com.salesmanager.core.model.common.Criteria;

public class OrderCriteria extends Criteria {
	
	private String customerName = null;
	private String customerPhone = null;
	private String status = null;
	private Long id = null;
	private String paymentMethod;
	private Long customerId;
	private String email;
	/** Lylac-One (ADR 0050): sort field; null keeps the order number. */
	private OrderListSort sort;
	/** Lylac-One (ADR 0050): placed on or after this instant (inclusive). */
	private java.util.Date placedFrom;
	/** Lylac-One (ADR 0050): placed before this instant (exclusive). */
	private java.util.Date placedBefore;
	public OrderListSort getSort() {
		return sort;
	}
	public void setSort(OrderListSort sort) {
		this.sort = sort;
	}
	public java.util.Date getPlacedFrom() {
		return placedFrom;
	}
	public void setPlacedFrom(java.util.Date placedFrom) {
		this.placedFrom = placedFrom;
	}
	public java.util.Date getPlacedBefore() {
		return placedBefore;
	}
	public void setPlacedBefore(java.util.Date placedBefore) {
		this.placedBefore = placedBefore;
	}
	public void setPaymentMethod(String paymentMethod) {
		this.paymentMethod = paymentMethod;
	}
	public String getPaymentMethod() {
		return paymentMethod;
	}
	public void setCustomerName(String customerName) {
		this.customerName = customerName;
	}
	public String getCustomerName() {
		return customerName;
	}
    public Long getCustomerId()
    {
        return customerId;
    }
    public void setCustomerId( Long customerId )
    {
        this.customerId = customerId;
    }
	public String getCustomerPhone() {
		return customerPhone;
	}
	public void setCustomerPhone(String customerPhone) {
		this.customerPhone = customerPhone;
	}
	public String getStatus() {
		return status;
	}
	public void setStatus(String status) {
		this.status = status;
	}
	public Long getId() {
		return id;
	}
	public void setId(Long id) {
		this.id = id;
	}
	public String getEmail() {
		return email;
	}
	public void setEmail(String email) {
		this.email = email;
	}
   
	
	
	

}
