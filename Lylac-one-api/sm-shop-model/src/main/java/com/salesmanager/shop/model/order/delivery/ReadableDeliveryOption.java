package com.salesmanager.shop.model.order.delivery;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * One way to get an order from a pharmacy, delivery or pickup, priced for one cart (ADR 0020).
 * When {@code available} is false, {@code message} says why, in words for the customer.
 */
public class ReadableDeliveryOption implements Serializable {

	private static final long serialVersionUID = 1L;

	private String method;
	private boolean available;
	private String message;
	private BigDecimal charge;
	private String displayCharge;
	private boolean free;
	private BigDecimal minimumOrder;
	private BigDecimal freeDeliveryAbove;
	private String displayFreeDeliveryAbove;
	private Integer estimatedMinutesMin;
	private Integer estimatedMinutesMax;
	private String zoneName;

	public String getMethod() {
		return method;
	}

	public void setMethod(String method) {
		this.method = method;
	}

	public boolean isAvailable() {
		return available;
	}

	public void setAvailable(boolean available) {
		this.available = available;
	}

	public String getMessage() {
		return message;
	}

	public void setMessage(String message) {
		this.message = message;
	}

	public BigDecimal getCharge() {
		return charge;
	}

	public void setCharge(BigDecimal charge) {
		this.charge = charge;
	}

	public String getDisplayCharge() {
		return displayCharge;
	}

	public void setDisplayCharge(String displayCharge) {
		this.displayCharge = displayCharge;
	}

	public boolean isFree() {
		return free;
	}

	public void setFree(boolean free) {
		this.free = free;
	}

	public BigDecimal getMinimumOrder() {
		return minimumOrder;
	}

	public void setMinimumOrder(BigDecimal minimumOrder) {
		this.minimumOrder = minimumOrder;
	}

	public BigDecimal getFreeDeliveryAbove() {
		return freeDeliveryAbove;
	}

	public void setFreeDeliveryAbove(BigDecimal freeDeliveryAbove) {
		this.freeDeliveryAbove = freeDeliveryAbove;
	}

	public String getDisplayFreeDeliveryAbove() {
		return displayFreeDeliveryAbove;
	}

	public void setDisplayFreeDeliveryAbove(String displayFreeDeliveryAbove) {
		this.displayFreeDeliveryAbove = displayFreeDeliveryAbove;
	}

	public Integer getEstimatedMinutesMin() {
		return estimatedMinutesMin;
	}

	public void setEstimatedMinutesMin(Integer estimatedMinutesMin) {
		this.estimatedMinutesMin = estimatedMinutesMin;
	}

	public Integer getEstimatedMinutesMax() {
		return estimatedMinutesMax;
	}

	public void setEstimatedMinutesMax(Integer estimatedMinutesMax) {
		this.estimatedMinutesMax = estimatedMinutesMax;
	}

	public String getZoneName() {
		return zoneName;
	}

	public void setZoneName(String zoneName) {
		this.zoneName = zoneName;
	}
}
