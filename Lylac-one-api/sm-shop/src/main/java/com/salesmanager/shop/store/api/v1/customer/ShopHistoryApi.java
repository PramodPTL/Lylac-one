package com.salesmanager.shop.store.api.v1.customer;

import java.security.Principal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.shop.model.customer.shophistory.ReadableShopCard;
import com.salesmanager.shop.model.customer.shophistory.ReadableShopHistory;
import com.salesmanager.shop.model.customer.shophistory.ShopInteractionRequest;
import com.salesmanager.shop.model.entity.ReadableEntityList;
import com.salesmanager.shop.store.api.exception.UnauthorizedException;
import com.salesmanager.shop.store.facade.shophistory.ShopHistoryFacade;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Recently visited shops (ADR 0025). History spans all of a customer's stores, so no endpoint
 * here takes a store argument: the {@code ?store=} the storefront adds to every call is ignored.
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Recently visited shops api")
public class ShopHistoryApi {

	private final ShopHistoryFacade shopHistoryFacade;
	private final CustomerService customerService;

	public ShopHistoryApi(ShopHistoryFacade shopHistoryFacade, CustomerService customerService) {
		this.shopHistoryFacade = shopHistoryFacade;
		this.customerService = customerService;
	}

	@PostMapping("/auth/customer/shop-history/interactions")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Records that the signed-in customer viewed a product or added one to a cart")
	public void track(@RequestBody ShopInteractionRequest interaction, Principal principal) {
		shopHistoryFacade.track(customer(principal), interaction);
	}

	@GetMapping("/auth/customer/shop-history")
	@Operation(summary = "Lists the signed-in customer's recently visited shops, newest first")
	public ReadableEntityList<ReadableShopHistory> list(@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "5") int count, Principal principal) {
		return shopHistoryFacade.list(customer(principal), page, count);
	}

	@GetMapping("/shop-history/stores")
	@Operation(summary = "Public cards of the shops with these codes, for a guest's device history")
	public List<ReadableShopCard> cards(@RequestParam(required = false) List<String> codes) {
		return shopHistoryFacade.cards(codes);
	}

	private Customer customer(Principal principal) {
		Customer customer = principal == null ? null : customerService.getByNick(principal.getName());
		if (customer == null) {
			throw new UnauthorizedException("Customer not authorized");
		}
		return customer;
	}
}
