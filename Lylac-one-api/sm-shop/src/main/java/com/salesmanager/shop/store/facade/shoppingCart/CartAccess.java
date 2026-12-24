package com.salesmanager.shop.store.facade.shoppingCart;

import org.springframework.stereotype.Component;

import com.salesmanager.core.business.services.shoppingcart.AccountCartService;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.shoppingcart.ShoppingCart;
import com.salesmanager.shop.store.api.exception.ConflictException;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;

/**
 * The one access rule for every route that takes a cart code or id (ADR 0042, customer frontend
 * Phase 2 plan section B.1). Checked first, with a read that changes nothing:
 * <ol>
 * <li>the cart exists at the request's store;</li>
 * <li>it has no owner, or the caller owns it (public routes have no caller, so they reach unowned
 * carts only);</li>
 * <li>writes, pricing and checkout need an open cart (409 otherwise).</li>
 * </ol>
 * "No such cart", "another customer's" and "another store's" answer the same 404.
 */
@Component
public class CartAccess {

	static final String NOT_FOUND = "Cart not found";
	static final String ORDERED = "This cart has already been ordered";

	private final AccountCartService carts;

	public CartAccess(AccountCartService carts) {
		this.carts = carts;
	}

	/** For a public route: the cart must have no owner. */
	public ShoppingCart publicCart(MerchantStore store, String code, boolean needsOpen) {
		return require(store, code, null, needsOpen);
	}

	public ShoppingCart require(MerchantStore store, String code, Customer caller, boolean needsOpen) {
		return check(carts.peek(store, code).orElse(null), caller, needsOpen);
	}

	public ShoppingCart requireById(MerchantStore store, Long id, Customer caller, boolean needsOpen) {
		return check(carts.peekById(store, id).orElse(null), caller, needsOpen);
	}

	static ShoppingCart check(ShoppingCart cart, Customer caller, boolean needsOpen) {
		if (cart == null || !mayUse(cart, caller)) {
			throw new ResourceNotFoundException(NOT_FOUND);
		}
		if (needsOpen && AccountCartService.ordered(cart)) {
			throw new ConflictException(ORDERED);
		}
		return cart;
	}

	static boolean mayUse(ShoppingCart cart, Customer caller) {
		if (cart.getCustomerId() == null) {
			return true;
		}
		return caller != null && caller.getId() != null && cart.getCustomerId().equals(caller.getId());
	}
}
