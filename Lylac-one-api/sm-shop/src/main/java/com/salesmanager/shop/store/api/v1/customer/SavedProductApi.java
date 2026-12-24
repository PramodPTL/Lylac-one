package com.salesmanager.shop.store.api.v1.customer;

import java.security.Principal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.model.customer.saved.ReadableSavedProduct;
import com.salesmanager.shop.model.customer.saved.SavedProductImport;
import com.salesmanager.shop.model.customer.saved.SavedProductImportResult;
import com.salesmanager.shop.store.api.exception.UnauthorizedException;
import com.salesmanager.shop.store.facade.saved.SavedProductFacade;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * The signed-in customer's saved lists (ADR 0042, customer frontend Phase 2a): the wishlist and
 * saved for later, each at most 100 products, the same at every store. Reading ignores the
 * {@code ?store=} the storefront adds to every call; {@code pharmacy} narrows the list to one store.
 * Adding takes the product's own store as {@code ?store=}.
 */
@RestController
@RequestMapping("/api/v1/auth/customer/saved-products")
@Tag(name = "Customer saved products")
public class SavedProductApi {

	private final SavedProductFacade facade;
	private final CustomerService customerService;

	public SavedProductApi(SavedProductFacade facade, CustomerService customerService) {
		this.facade = facade;
		this.customerService = customerService;
	}

	@GetMapping
	@Operation(summary = "The signed-in customer's list, newest first")
	public List<ReadableSavedProduct> list(@RequestParam(defaultValue = "WISHLIST") String list,
			@RequestParam(required = false) String pharmacy, @Parameter(hidden = true) Language language,
			Principal principal) {
		return facade.list(customer(principal), SavedProductFacade.listType(list), pharmacy, language);
	}

	@PutMapping("/{list}/{productId}")
	@Operation(summary = "Saves a product of the store named by ?store= (201 added, 204 already saved)")
	public ResponseEntity<Void> save(@PathVariable String list, @PathVariable Long productId,
			@RequestParam String store, @RequestParam(required = false) Integer quantity, Principal principal) {
		boolean added = facade.save(customer(principal), SavedProductFacade.listType(list), productId, store, quantity);
		return ResponseEntity.status(added ? HttpStatus.CREATED : HttpStatus.NO_CONTENT).build();
	}

	@DeleteMapping("/{list}/{productId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Removes a product from the list (also when it is not there)")
	public void remove(@PathVariable String list, @PathVariable Long productId, Principal principal) {
		facade.remove(customer(principal), SavedProductFacade.listType(list), productId);
	}

	@PostMapping("/import")
	@Operation(summary = "Imports the device's list once at sign-in, at most 100 products")
	public SavedProductImportResult importList(@RequestBody SavedProductImport body, Principal principal) {
		return facade.importList(customer(principal), body);
	}

	private Customer customer(Principal principal) {
		Customer customer = principal == null ? null : customerService.getByNick(principal.getName());
		if (customer == null) {
			throw new UnauthorizedException("Customer not authorized");
		}
		return customer;
	}
}
