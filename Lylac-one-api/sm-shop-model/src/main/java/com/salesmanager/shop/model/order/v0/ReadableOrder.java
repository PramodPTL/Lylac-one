package com.salesmanager.shop.model.order.v0;

import com.salesmanager.core.model.reference.currency.Currency;
import com.salesmanager.shop.model.customer.ReadableBilling;
import com.salesmanager.shop.model.customer.ReadableCustomer;
import com.salesmanager.shop.model.customer.ReadableDelivery;
import com.salesmanager.shop.model.customer.address.Address;
import com.salesmanager.shop.model.order.OrderEntity;
import com.salesmanager.shop.model.order.ReadableOrderProduct;
import com.salesmanager.shop.model.order.total.OrderTotal;
import com.salesmanager.shop.model.store.ReadableMerchantStore;

import java.io.Serializable;
import java.util.List;

import com.salesmanager.shop.model.order.history.ReadableOrderStep;
import java.util.ArrayList;

@Deprecated
public class ReadableOrder extends OrderEntity implements Serializable {

	/**
	 * 
	 */
	private static final long serialVersionUID = 1L;
	private ReadableCustomer customer;
	private List<ReadableOrderProduct> products;
	private Currency currencyModel;
	
	private ReadableBilling billing;
	private ReadableDelivery delivery;
	private ReadableMerchantStore store;
	/** The steps the order reached, oldest first (ADR 0020). */
	private List<ReadableOrderStep> statusHistory = new ArrayList<>();
	/** The steps the order may move to next; empty once it is finished. */
	private List<String> nextStatuses = new ArrayList<>();
	/**
	 * The GST invoice (customer frontend Phase 4, 4.2), on the customer's order detail only: null
	 * when the store does not issue invoices online (not on the ERP), unavailable until issued.
	 */
	private com.salesmanager.shop.model.order.ReadableOrderDocument invoice;
	/** The credit note of an invoiced order that was cancelled (N3); null when there is none. */
	private com.salesmanager.shop.model.order.ReadableOrderDocument creditNote;

	public com.salesmanager.shop.model.order.ReadableOrderDocument getInvoice() {
		return invoice;
	}
	public void setInvoice(com.salesmanager.shop.model.order.ReadableOrderDocument invoice) {
		this.invoice = invoice;
	}
	public com.salesmanager.shop.model.order.ReadableOrderDocument getCreditNote() {
		return creditNote;
	}
	public void setCreditNote(com.salesmanager.shop.model.order.ReadableOrderDocument creditNote) {
		this.creditNote = creditNote;
	}

	public List<ReadableOrderStep> getStatusHistory() {
		return statusHistory;
	}
	public void setStatusHistory(List<ReadableOrderStep> statusHistory) {
		this.statusHistory = statusHistory;
	}
	public List<String> getNextStatuses() {
		return nextStatuses;
	}
	public void setNextStatuses(List<String> nextStatuses) {
		this.nextStatuses = nextStatuses;
	}
	
	
	
	public void setCustomer(ReadableCustomer customer) {
		this.customer = customer;
	}
	public ReadableCustomer getCustomer() {
		return customer;
	}
	public OrderTotal getTotal() {
		return total;
	}
	public void setTotal(OrderTotal total) {
		this.total = total;
	}
	public OrderTotal getTax() {
		return tax;
	}
	public void setTax(OrderTotal tax) {
		this.tax = tax;
	}
	public OrderTotal getShipping() {
		return shipping;
	}
	public void setShipping(OrderTotal shipping) {
		this.shipping = shipping;
	}

	public List<ReadableOrderProduct> getProducts() {
		return products;
	}
	public void setProducts(List<ReadableOrderProduct> products) {
		this.products = products;
	}

	//public Currency getCurrencyModel() {
	//	return currencyModel;
	//}
	public void setCurrencyModel(Currency currencyModel) {
		this.currencyModel = currencyModel;
	}

	public ReadableBilling getBilling() {
		return billing;
	}
	public void setBilling(ReadableBilling billing) {
		this.billing = billing;
	}

	public Address getDelivery() {
		return delivery;
	}
	public void setDelivery(ReadableDelivery delivery) {
		this.delivery = delivery;
	}

	public ReadableMerchantStore getStore() {
		return store;
	}
	public void setStore(ReadableMerchantStore store) {
		this.store = store;
	}

	private OrderTotal total;
	private OrderTotal tax;
	private OrderTotal shipping;


	/** The offer the order used (storefront plan R3); null without one. */
	private com.salesmanager.shop.model.storefront.offer.ReadableOrderOffer offer;

	public com.salesmanager.shop.model.storefront.offer.ReadableOrderOffer getOffer() {
		return offer;
	}

	public void setOffer(com.salesmanager.shop.model.storefront.offer.ReadableOrderOffer offer) {
		this.offer = offer;
	}

	/** What can be reviewed for this order (storefront plan R4); null while reviews are off. */
	private com.salesmanager.shop.model.storefront.review.ReadableOrderReview review;

	public com.salesmanager.shop.model.storefront.review.ReadableOrderReview getReview() {
		return review;
	}

	public void setReview(com.salesmanager.shop.model.storefront.review.ReadableOrderReview review) {
		this.review = review;
	}
}
