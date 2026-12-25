package com.salesmanager.core.model.order;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import com.salesmanager.core.model.shipping.ShippingSummary;
import com.salesmanager.core.model.shoppingcart.ShoppingCartItem;


/**
 * This object is used as input object for many services
 * such as order total calculation and tax calculation
 * @author Carl Samson
 *
 */
public class OrderSummary implements Serializable {
	
	
	/**
	 * 
	 */
	private static final long serialVersionUID = 1L;
	private OrderSummaryType orderSummaryType = OrderSummaryType.ORDERTOTAL;
	private ShippingSummary shippingSummary;
	private String promoCode;
	private List<ShoppingCartItem> products = new ArrayList<ShoppingCartItem>();

	public void setProducts(List<ShoppingCartItem> products) {
		this.products = products;
	}
	public List<ShoppingCartItem> getProducts() {
		return products;
	}
	public void setShippingSummary(ShippingSummary shippingSummary) {
		this.shippingSummary = shippingSummary;
	}
	public ShippingSummary getShippingSummary() {
		return shippingSummary;
	}
	public OrderSummaryType getOrderSummaryType() {
		return orderSummaryType;
	}
	public void setOrderSummaryType(OrderSummaryType orderSummaryType) {
		this.orderSummaryType = orderSummaryType;
	}
	public String getPromoCode() {
		return promoCode;
	}
	public void setPromoCode(String promoCode) {
		this.promoCode = promoCode;
	}


	/** The offer worked out for these lines, when the cart holds a valid code (storefront plan R3). */
	private transient com.salesmanager.core.model.storefront.offer.OfferApplication offerApplication;

	public com.salesmanager.core.model.storefront.offer.OfferApplication getOfferApplication() {
		return offerApplication;
	}

	public void setOfferApplication(com.salesmanager.core.model.storefront.offer.OfferApplication offerApplication) {
		this.offerApplication = offerApplication;
	}

	/** The cart owner's customer id, for an offer limited per customer when no customer is passed. */
	private transient Long offerCustomerId;

	public Long getOfferCustomerId() {
		return offerCustomerId;
	}

	public void setOfferCustomerId(Long offerCustomerId) {
		this.offerCustomerId = offerCustomerId;
	}
}
