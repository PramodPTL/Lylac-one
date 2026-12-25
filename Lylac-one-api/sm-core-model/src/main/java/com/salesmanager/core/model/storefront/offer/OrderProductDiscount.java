package com.salesmanager.core.model.storefront.offer;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * The offer discount on one order line, in rupees, for that line's whole quantity (storefront plan
 * §9.2). Kept beside Shopizer's ORDER_PRODUCT, which stays unchanged; the GST invoice reads it.
 * The lines' amounts add up exactly to the order's discount.
 */
@Entity
@Table(name = "ORDER_PRODUCT_DISCOUNT", schema = "lylac_storefront")
public class OrderProductDiscount {

	@Id
	@Column(name = "ORDER_PRODUCT_ID")
	private Long orderProductId;

	@Column(name = "OFFER_ID", nullable = false)
	private Long offerId;

	@Column(name = "AMOUNT", nullable = false, precision = 12, scale = 2)
	private BigDecimal amount;

	public OrderProductDiscount() {
	}

	public OrderProductDiscount(Long orderProductId, Long offerId, BigDecimal amount) {
		this.orderProductId = orderProductId;
		this.offerId = offerId;
		this.amount = amount;
	}

	public Long getOrderProductId() { return orderProductId; }
	public Long getOfferId() { return offerId; }
	public BigDecimal getAmount() { return amount; }
}
