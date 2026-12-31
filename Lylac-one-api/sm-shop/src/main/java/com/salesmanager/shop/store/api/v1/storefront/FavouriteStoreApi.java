package com.salesmanager.shop.store.api.v1.storefront;

import java.security.Principal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.shop.model.storefront.directory.ReadableDirectoryStore;
import com.salesmanager.shop.store.api.exception.UnauthorizedException;
import com.salesmanager.shop.store.facade.storefront.FavouriteStoreFacade;

import io.swagger.v3.oas.annotations.Operation;

/** The signed-in customer's favourite pharmacies, at most 100 (brand site plan, module 6.6). */
@RestController
@RequestMapping("/api/v1/auth/customer/favourite-stores")
public class FavouriteStoreApi {

	private final FavouriteStoreFacade favourites;
	private final CustomerService customers;

	public FavouriteStoreApi(FavouriteStoreFacade favourites, CustomerService customers) {
		this.favourites = favourites;
		this.customers = customers;
	}

	@GetMapping
	@Operation(summary = "The signed-in customer's favourite pharmacies, newest first")
	public List<ReadableDirectoryStore> list(Principal principal) {
		return favourites.list(customer(principal));
	}

	@PutMapping("/{pharmacy}")
	@Operation(summary = "Adds a pharmacy by its code (201 added, 204 already there)")
	public ResponseEntity<Void> add(@PathVariable String pharmacy, Principal principal) {
		return ResponseEntity.status(favourites.add(customer(principal), pharmacy) ? HttpStatus.CREATED : HttpStatus.NO_CONTENT).build();
	}

	@DeleteMapping("/{pharmacy}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Removes a pharmacy (also when it is not there)")
	public void remove(@PathVariable String pharmacy, Principal principal) {
		favourites.remove(customer(principal), pharmacy);
	}

	private Customer customer(Principal principal) {
		Customer customer = principal == null ? null : customers.getByNick(principal.getName());
		if (customer == null) {
			throw new UnauthorizedException("Customer not authorized");
		}
		return customer;
	}
}
