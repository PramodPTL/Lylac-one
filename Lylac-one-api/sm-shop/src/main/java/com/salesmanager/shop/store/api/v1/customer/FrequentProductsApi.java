package com.salesmanager.shop.store.api.v1.customer;

import java.security.Principal;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.model.customer.frequent.ReadableFrequentProduct;
import com.salesmanager.shop.store.api.exception.UnauthorizedException;
import com.salesmanager.shop.store.facade.frequent.FrequentProductsFacade;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

/** "Buy again" at a pharmacy (customer frontend 6.5): from the caller's own orders at the request store only. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Customer frequent products")
public class FrequentProductsApi {

	private final FrequentProductsFacade frequent;
	private final CustomerService customerService;

	public FrequentProductsApi(FrequentProductsFacade frequent, CustomerService customerService) {
		this.frequent = frequent;
		this.customerService = customerService;
	}

	@GetMapping("/auth/customer/frequent-products")
	@Operation(summary = "The products the caller ordered most at ?store= in the last 12 months, as sold now")
	public List<ReadableFrequentProduct> frequent(@RequestParam(value = "count", defaultValue = "8") int count,
			@Parameter(hidden = true) MerchantStore store, @Parameter(hidden = true) Language language, Principal principal) {
		Customer customer = principal == null ? null : customerService.getByNick(principal.getName());
		if (customer == null) {
			throw new UnauthorizedException("Customer not authorized");
		}
		return frequent.frequent(customer, store, language, count);
	}
}
