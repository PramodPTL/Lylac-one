package com.salesmanager.shop.store.api.v1.customer;

import java.security.Principal;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.shop.model.customer.notification.PersistableCommunicationPreferences;
import com.salesmanager.shop.model.customer.notification.ReadableCommunicationPreferences;
import com.salesmanager.shop.model.customer.notification.ReadableOrderEventList;
import com.salesmanager.shop.store.api.exception.UnauthorizedException;
import com.salesmanager.shop.store.facade.notification.CustomerNotificationFacade;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * The signed-in customer's order updates and promotional e-mail choices (customer frontend Phase
 * 5b). The customer comes from the token only: no route takes a customer or order id.
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Customer notifications")
public class CustomerNotificationApi {

	private final CustomerNotificationFacade notifications;
	private final CustomerService customerService;

	public CustomerNotificationApi(CustomerNotificationFacade notifications, CustomerService customerService) {
		this.notifications = notifications;
		this.customerService = customerService;
	}

	@GetMapping("/auth/customer/order-events")
	@Operation(summary = "Every status change of the caller's orders in the last 90 days, newest first")
	public ReadableOrderEventList orderEvents(@RequestParam(value = "page", defaultValue = "0") int page,
			@RequestParam(value = "count", defaultValue = "20") int count, Principal principal) {
		return notifications.orderEvents(customer(principal), page, count);
	}

	@GetMapping("/auth/customer/preferences")
	@Operation(summary = "The caller's promotional e-mail choices: Lylac-One and each pharmacy they used; off unless set")
	public ReadableCommunicationPreferences preferences(Principal principal) {
		return notifications.preferences(customer(principal));
	}

	@PutMapping("/auth/customer/preferences")
	@Operation(summary = "Replaces the caller's promotional e-mail choices with the consent version shown")
	public ReadableCommunicationPreferences savePreferences(@RequestBody PersistableCommunicationPreferences body,
			Principal principal) {
		return notifications.savePreferences(customer(principal), body);
	}

	private Customer customer(Principal principal) {
		Customer customer = principal == null ? null : customerService.getByNick(principal.getName());
		if (customer == null) {
			throw new UnauthorizedException("Customer not authorized");
		}
		return customer;
	}
}
