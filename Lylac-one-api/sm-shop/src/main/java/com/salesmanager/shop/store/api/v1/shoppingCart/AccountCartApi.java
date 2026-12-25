package com.salesmanager.shop.store.api.v1.shoppingCart;

import java.security.Principal;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.model.shoppingcart.PersistableShoppingCartItem;
import com.salesmanager.shop.model.shoppingcart.ReadableAccountCart;
import com.salesmanager.shop.model.shoppingcart.ReadableClaimedCart;
import com.salesmanager.shop.model.shoppingcart.ReadableShoppingCart;
import com.salesmanager.shop.store.api.exception.RestApiException;
import com.salesmanager.shop.store.api.exception.UnauthorizedException;
import com.salesmanager.shop.store.facade.shoppingCart.AccountCartFacade;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * The signed-in customer's carts (ADR 0042, customer frontend Phase 2b). Only {@code /api/v1/auth/**}
 * knows the caller, so owned carts are read and changed here; the public cart routes reach unowned
 * carts only. Each route works on the cart of the request's {@code ?store=}.
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Account carts")
public class AccountCartApi {

	private final AccountCartFacade carts;
	private final CustomerService customerService;

	public AccountCartApi(AccountCartFacade carts, CustomerService customerService) {
		this.carts = carts;
		this.customerService = customerService;
	}

	@GetMapping("/auth/customer/carts")
	@Operation(summary = "The signed-in customer's open carts, one per pharmacy, newest first")
	public List<ReadableAccountCart> openCarts(Principal principal) {
		return carts.openCarts(customer(principal));
	}

	@PostMapping("/auth/cart")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Adds to the caller's open cart at this store, or starts one owned by the caller")
	public ReadableShoppingCart add(@Valid @RequestBody PersistableShoppingCartItem item,
			@Parameter(hidden = true) MerchantStore store, @Parameter(hidden = true) Language language, Principal principal) {
		requireQuantity(item, 1);
		return carts.add(customer(principal), item, store, language);
	}

	@GetMapping("/auth/cart/{code}")
	@Operation(summary = "Reads the caller's cart, or an unowned one")
	public ReadableShoppingCart read(@PathVariable String code, @Parameter(hidden = true) MerchantStore store,
			@Parameter(hidden = true) Language language, Principal principal) {
		return carts.read(customer(principal), store, code, language);
	}

	@PutMapping("/auth/cart/{code}")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Sets a line's quantity (0 removes it)")
	public ReadableShoppingCart modify(@PathVariable String code, @Valid @RequestBody PersistableShoppingCartItem item,
			@Parameter(hidden = true) MerchantStore store, @Parameter(hidden = true) Language language, Principal principal) {
		requireQuantity(item, 0);
		return carts.modify(customer(principal), store, code, item, language);
	}

	@DeleteMapping("/auth/cart/{code}/product/{sku}")
	@Operation(summary = "Removes a line; answers the cart, or nothing when it is now empty")
	public ReadableShoppingCart removeLine(@PathVariable String code, @PathVariable String sku,
			@Parameter(hidden = true) MerchantStore store, @Parameter(hidden = true) Language language, Principal principal) {
		return carts.removeLine(customer(principal), store, code, sku, language);
	}

	@PostMapping("/auth/cart/{code}/promo/{promo}")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Applies a promo code")
	public ReadableShoppingCart promo(@PathVariable String code, @PathVariable String promo,
			@Parameter(hidden = true) MerchantStore store, @Parameter(hidden = true) Language language, Principal principal) {
		return carts.promo(customer(principal), store, code, promo, language);
	}

	@org.springframework.web.bind.annotation.DeleteMapping("/auth/cart/{code}/promo")
	@Operation(summary = "Removes the offer code (storefront plan R3)")
	public ReadableShoppingCart removePromo(@PathVariable String code, @Parameter(hidden = true) MerchantStore store,
			@Parameter(hidden = true) Language language, Principal principal) {
		return carts.removePromo(customer(principal), store, code, language);
	}

	@PostMapping("/auth/cart/{code}/claim")
	@Operation(summary = "Takes over an unowned device cart, merging it into the caller's open cart at this store")
	public ReadableClaimedCart claim(@PathVariable String code, @Parameter(hidden = true) MerchantStore store,
			@Parameter(hidden = true) Language language, Principal principal) {
		return carts.claim(customer(principal), store, code, language);
	}

	private Customer customer(Principal principal) {
		Customer customer = principal == null ? null : customerService.getByNick(principal.getName());
		if (customer == null) {
			throw new UnauthorizedException("Customer not authorized");
		}
		return customer;
	}

	/** A negative quantity would lower the order total (system audit BE-1). */
	private static void requireQuantity(PersistableShoppingCartItem item, int minimum) {
		if (item.getQuantity() < minimum) {
			throw new RestApiException("400", "Quantity must be " + minimum + " or more");
		}
	}
}
