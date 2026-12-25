package com.salesmanager.shop.store.api.v1.shoppingCart;

import com.salesmanager.shop.store.api.exception.RestApiException;
import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

import java.util.Arrays;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;

import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.model.shoppingcart.PersistableShoppingCartItem;
import com.salesmanager.shop.model.shoppingcart.ReadableShoppingCart;
import com.salesmanager.shop.store.api.exception.OperationNotAllowedException;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;
import com.salesmanager.shop.store.api.exception.ServiceRuntimeException;
import com.salesmanager.shop.store.controller.shoppingCart.facade.ShoppingCartFacade;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * REST controller for managing Shopping Carts.
 * 
 * <p>Provides endpoints to create, read, update, and delete shopping carts and their items. 
 * Supports both anonymous (guest) carts via codes and authenticated customer carts.</p>
 * 
 * <p>Integrates with ShoppingCartFacade for cart operations and CustomerService 
 * to handle authenticated user contexts.</p>
 */
@Controller
@RequestMapping("/api/v1")
@Tag(name = "Shopping cart api")
public class ShoppingCartApi {

	@Inject
	private ShoppingCartFacade shoppingCartFacade;

	/** Public routes reach unowned carts only (ADR 0042, Phase 2 plan section B.1). */
	@Inject
	private com.salesmanager.shop.store.facade.shoppingCart.CartAccess cartAccess;

	private static final Logger LOGGER = LoggerFactory.getLogger(ShoppingCartApi.class);

	/**
	 * Adds a product to the shopping cart. 
	 * If no cart exists in the request context, a new cart ID will be generated.
	 * 
	 * @param shoppingCartItem The item to add
	 * @param merchantStore The resolved store context
	 * @param language The resolved language context
	 * @return The updated readable shopping cart
	 */
	@ResponseStatus(HttpStatus.CREATED)
	@PostMapping(value = "/cart")
	@Operation(summary = "Add product to shopping cart when no cart exists, this will create a new cart id", description = "No customer ID in scope. Add to cart for non authenticated users, as simple as {\"product\":1232,\"quantity\":1}")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
	public @ResponseBody ReadableShoppingCart addToCart(
			@Valid @RequestBody PersistableShoppingCartItem shoppingCartItem,
			@Parameter(hidden = true) MerchantStore merchantStore,
			@Parameter(hidden = true) Language language) {
		requireQuantity(shoppingCartItem, 1);
		return shoppingCartFacade.addToCart(shoppingCartItem, merchantStore, language);
	}

	/**
	 * Modifies an existing shopping cart (e.g., updating quantities or adding new items).
	 * 
	 * @param code The unique code of the shopping cart
	 * @param shoppingCartItem The cart item modifications
	 * @param merchantStore The resolved store context
	 * @param language The resolved language context
	 * @param response The HTTP response
	 * @return The updated readable shopping cart
	 */
	@PutMapping(value = "/cart/{code}")
	@Operation(summary = "Add to an existing shopping cart or modify an item quantity", description = "No customer ID in scope. Modify cart for non authenticated users, as simple as {\"product\":1232,\"quantity\":0} for instance will remove item 1234 from cart")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
	public ResponseEntity<ReadableShoppingCart> modifyCart(
			@PathVariable String code,
			@Valid @RequestBody PersistableShoppingCartItem shoppingCartItem, 
			@Parameter(hidden = true) MerchantStore merchantStore,
			@Parameter(hidden = true) Language language, 
			HttpServletResponse response) {

		requireQuantity(shoppingCartItem, 0); // 0 removes the line
		cartAccess.publicCart(merchantStore, code, true);
		try {
			ReadableShoppingCart cart = shoppingCartFacade.modifyCart(code, shoppingCartItem, merchantStore, language);

			if (cart == null) {
				return new ResponseEntity<>(HttpStatus.NOT_FOUND);
			}

			return new ResponseEntity<>(cart, HttpStatus.CREATED);

		} catch (Exception e) {
			if(e instanceof ResourceNotFoundException) {
				throw (ResourceNotFoundException)e;
			} else {
				throw new ServiceRuntimeException(e);
			}

		} 
	}

	/** Takes the offer code off a guest cart (storefront plan R3); 404 while offers are off. */
	@org.springframework.web.bind.annotation.DeleteMapping(value = "/cart/{code}/promo")
	@org.springframework.web.bind.annotation.ResponseBody
	@Operation(summary = "Removes the offer code from a cart")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
	public ReadableShoppingCart removePromo(@PathVariable String code, @Parameter(hidden = true) MerchantStore merchantStore,
			@Parameter(hidden = true) Language language) {
		cartAccess.publicCart(merchantStore, code, true);
		try {
			return shoppingCartFacade.removePromo(code, merchantStore, language);
		} catch (com.salesmanager.shop.store.api.exception.GenericRuntimeException e) {
			throw e;
		} catch (Exception e) {
			throw new ServiceRuntimeException(e);
		}
	}
	

	@PostMapping(value = "/cart/{code}/promo/{promo}")
	@Operation(summary = "Add promo / coupon to an existing cart")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
	public ResponseEntity<ReadableShoppingCart> modifyCart(
			@PathVariable String code,//shopping cart code
			@PathVariable String promo,
			@Parameter(hidden = true) MerchantStore merchantStore,
			@Parameter(hidden = true) Language language, 
			HttpServletResponse response) {

		cartAccess.publicCart(merchantStore, code, true);
		try {
			ReadableShoppingCart cart = shoppingCartFacade.modifyCart(code, promo, merchantStore, language);

			if (cart == null) {
				return new ResponseEntity<>(HttpStatus.NOT_FOUND);
			}

			return new ResponseEntity<>(cart, HttpStatus.CREATED);

		} catch (com.salesmanager.shop.store.api.exception.GenericRuntimeException e) {
			// a refused code keeps its reason (400 with errorCode), 404 while offers are off, 429 (R3)
			throw e;
		} catch (Exception e) {
			throw new ServiceRuntimeException(e);
		}
	}


	@PostMapping(value = "/cart/{code}/multi", consumes = { "application/json" }, produces = { "application/json" })
	@Operation(summary = "Add to an existing shopping cart or modify an item quantity", description = "No customer ID in scope. Modify cart for non authenticated users, as simple as {\"product\":1232,\"quantity\":0} for instance will remove item 1234 from cart")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
	public ResponseEntity<ReadableShoppingCart> modifyCart(
			@PathVariable String code,
			@Valid @RequestBody PersistableShoppingCartItem[] shoppingCartItems, 
			@Parameter(hidden = true) MerchantStore merchantStore,
			@Parameter(hidden = true) Language language) {

		Arrays.stream(shoppingCartItems).forEach(item -> requireQuantity(item, 0));
		cartAccess.publicCart(merchantStore, code, true);
		try {
			ReadableShoppingCart cart = shoppingCartFacade.modifyCartMulti(code, Arrays.asList(shoppingCartItems),
					merchantStore, language);

			return new ResponseEntity<>(cart, HttpStatus.CREATED);

		} catch (Exception e) {
			if(e instanceof ResourceNotFoundException) {
				throw (ResourceNotFoundException)e;
			} else {
				throw new ServiceRuntimeException(e);
			}

		}
	}

	@ResponseStatus(HttpStatus.OK)
	@RequestMapping(value = "/cart/{code}", method = RequestMethod.GET)
	@Operation(summary = "Get a chopping cart by code")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
	public @ResponseBody ReadableShoppingCart getByCode(@PathVariable String code,
			@Parameter(hidden = true) MerchantStore merchantStore, @Parameter(hidden = true) Language language, HttpServletResponse response) {

		// An ordered cart may still be read, so the client can forget it.
		cartAccess.publicCart(merchantStore, code, false);
		try {
	
			ReadableShoppingCart cart = shoppingCartFacade.getByCode(code, merchantStore, language);

			if (cart == null) {
				response.sendError(404, "No ShoppingCart found for customer code : " + code);
				return null;
			}

			return cart;

		} catch (Exception e) {
			if(e instanceof ResourceNotFoundException) {
				throw (ResourceNotFoundException)e;
			} else {
				throw new ServiceRuntimeException(e);
			}

		}
	}

	@Deprecated
	@ResponseStatus(HttpStatus.CREATED)
	@RequestMapping(value = "/customers/{id}/cart", method = RequestMethod.POST)
	@Operation(summary = "Add product to a specific customer shopping cart")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
	public @ResponseBody ReadableShoppingCart addToCart(@PathVariable Long id,
			@Valid @RequestBody PersistableShoppingCartItem shoppingCartItem, @Parameter(hidden = true) MerchantStore merchantStore,
			@Parameter(hidden = true) Language language, HttpServletResponse response) {
		
		throw new OperationNotAllowedException("API is no more supported. Authenticate customer first then get customer cart");

	}

	/*
	 * GET /api/v1/auth/customer/{id}/cart and GET /api/v1/auth/customer/cart?cart= were removed in
	 * customer frontend release 0. They picked the customer's first open cart of any store, merged
	 * carts in a way that duplicated or dropped lines, did not check the merged cart's state, and
	 * changed data on a GET (customer frontend Phase 2 plan, section B.2). No client called them.
	 * Phase 2b replaces them with owned-cart routes and a claim call.
	 */

	@DeleteMapping(value = "/cart/{code}/product/{sku}", produces = { APPLICATION_JSON_VALUE })
	@Operation(summary = "Remove a product from a specific cart", description = "If body set to true returns remaining cart in body, empty cart gives empty body. If body set to false no body ")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")),
			@Parameter(name = "body", in = ParameterIn.QUERY, schema = @Schema(type = "boolean", defaultValue = "false")) })
	public ResponseEntity<ReadableShoppingCart> deleteCartItem(@PathVariable("code") String cartCode,
			@PathVariable("sku") String sku, 
			@Parameter(hidden = true) MerchantStore merchantStore, @Parameter(hidden = true) Language language,
			@RequestParam(defaultValue = "false") boolean body) throws Exception {

		cartAccess.publicCart(merchantStore, cartCode, true);
		ReadableShoppingCart updatedCart = shoppingCartFacade.removeShoppingCartItem(cartCode, sku, merchantStore,
				language, body);
		if (body) {
			return new ResponseEntity<>(updatedCart, HttpStatus.OK);
		}
		return new ResponseEntity<>(updatedCart, HttpStatus.NO_CONTENT);
	}

	/** A negative quantity would lower the order total (system audit BE-1). */
	private static void requireQuantity(PersistableShoppingCartItem item, int minimum) {
		if (item.getQuantity() < minimum) {
			throw new RestApiException("400", "Quantity must be " + minimum + " or more");
		}
	}

}
