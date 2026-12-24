package com.salesmanager.core.business.services.shoppingcart;

import java.util.List;
import java.util.Optional;

import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.shoppingcart.ShoppingCart;

/**
 * Carts owned by the signed-in customer (ADR 0042, customer frontend Phase 2b). Every read here is
 * free of side effects: unlike {@code ShoppingCartService.getByCode}, nothing deletes, reprices or
 * saves a cart, so a refused request never changes one.
 */
public interface AccountCartService {

	/** Whether a cart has been ordered; an open cart has no order id, or one not above 0 (as {@code claimForOrder} reads it). */
	static boolean ordered(ShoppingCart cart) {
		return cart.getOrderId() != null && cart.getOrderId() > 0;
	}

	/** The cart with this code at this store, read without side effects. */
	Optional<ShoppingCart> peek(MerchantStore store, String code);

	/** The cart with this id at this store, read without side effects. */
	Optional<ShoppingCart> peekById(MerchantStore store, Long id);

	/** The customer's open cart at this store, if any (the newest when the data holds more than one). */
	Optional<ShoppingCart> openCart(Long customerId, MerchantStore store);

	/** The customer's open carts at every store, newest first. */
	List<ShoppingCart> openCarts(Long customerId);

	/** Locks the customer's row until the transaction ends, so that one customer's claims run one after the other. */
	void lockCustomer(Long customerId);

	/**
	 * Gives an unowned open cart to the customer. Returns false when the cart is no longer unowned
	 * and open (another request took or ordered it first).
	 */
	boolean takeOwnership(ShoppingCart cart, Long customerId);

	/**
	 * Locks an unowned open cart until the transaction ends, so that no checkout or other claim uses
	 * it while it is merged; false when it is owned, ordered or gone.
	 */
	boolean lockUnownedOpen(ShoppingCart cart);
}
