package com.salesmanager.shop.store.api.v1.customer;

import org.apache.commons.lang3.StringUtils;
import com.salesmanager.shop.store.api.ListParams;
import com.salesmanager.core.model.customer.CustomerListSort;
import com.salesmanager.core.model.common.CriteriaOrderBy;
import java.security.Principal;
import java.util.List;
import java.util.Optional;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.customer.CustomerCriteria;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.constants.Constants;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.model.customer.ReadableCustomer;
import com.salesmanager.shop.populator.customer.ReadableCustomerList;
import com.salesmanager.shop.store.api.exception.ForbiddenException;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;
import com.salesmanager.shop.store.api.exception.ServiceRuntimeException;
import com.salesmanager.shop.store.api.exception.UnauthorizedException;
import com.salesmanager.shop.store.controller.customer.facade.CustomerFacade;
import com.salesmanager.shop.store.controller.user.facade.UserFacade;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping(value = "/api/v1")
@Tag(name = "Customer management resource (Customer Management Api)")
public class CustomerApi {

	private static final Logger LOGGER = LoggerFactory.getLogger(CustomerApi.class);

	@Inject
	private CustomerFacade customerFacade;
	
    @Autowired
    private UserFacade userFacade;

	/** Create new customer for a given MerchantStore */
	@PostMapping("/private/customer")
	@Operation(summary = "Creates a customer", description = "Requires administration access")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")) })
	public ReadableCustomer create(@Parameter(hidden = true) MerchantStore merchantStore, @Parameter(hidden = true) Language language,
			@Valid @RequestBody PersistableCustomer customer) {
		return customerFacade.create(customer, merchantStore, language);

	}

	@PutMapping("/private/customer/{id}")
	@Operation(summary = "Updates a customer", description = "Requires a platform administrator (SUPERADMIN)")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")) })
	public PersistableCustomer update(@PathVariable Long id, @Parameter(hidden = true) MerchantStore merchantStore,
			@Valid @RequestBody PersistableCustomer customer) {

		requirePlatformAdmin();
		customer.setId(id);
		return customerFacade.update(customer, merchantStore);
	}

	@PatchMapping("/private/customer/{id}/address")
	@Operation(summary = "Updates a customer", description = "Requires a platform administrator (SUPERADMIN)")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")) })
	public void updateAddress(@PathVariable Long id, @Parameter(hidden = true) MerchantStore merchantStore,
			@RequestBody PersistableCustomer customer) {

		requirePlatformAdmin();
		customer.setId(id);
		customerFacade.updateAddress(customer, merchantStore);
	}

	@DeleteMapping("/private/customer/{id}")
	@Operation(summary = "Deletes a customer", description = "Requires a platform administrator (SUPERADMIN)")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")) })
	public void delete(@PathVariable Long id, @Parameter(hidden = true) MerchantStore merchantStore) {
		
		requirePlatformAdmin();
		customerFacade.deleteById(id, merchantStore);
	}

	/**
	 * One account serves every store (ADR 0017), so changing or deleting it affects other
	 * stores too. Only a platform administrator may do it; a store admin gets 403.
	 */
	private void requirePlatformAdmin() {
		String authenticatedUser = userFacade.authenticatedUser();
		if (authenticatedUser == null) {
			throw new UnauthorizedException();
		}
		try {
			userFacade.authorizedGroup(authenticatedUser, List.of(Constants.GROUP_SUPERADMIN));
		} catch (UnauthorizedException notSuperadmin) {
			throw new ForbiddenException("Only a platform administrator can change or delete a customer account");
		}
	}

	/**
	 * Get all customers
	 *
	 * @param start
	 * @param count
	 * @param request
	 * @return
	 * @throws Exception
	 */
	@GetMapping("/private/customers")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
	public ReadableCustomerList list(@RequestParam(value = "page", required = false) Integer page,
			@RequestParam(value = "count", required = false) Integer count,
			@RequestParam(value = "size", required = false) Integer size,
			@RequestParam(value = "q", required = false) String q,
			@RequestParam(value = "email", required = false) String email,
			@RequestParam(value = "sort", required = false) String sort,
			@RequestParam(value = "direction", required = false) String direction,
			@Parameter(hidden = true) MerchantStore merchantStore,
			@Parameter(hidden = true) Language language) {
		// Lylac-One (ADR 0050): page is a page number (from 0) and count its size, 1 to 200 (default
		// 20); it used to be a row offset, with the row count reported as totalPages.
		int rows = ListParams.count(count, size, 20);
		int pageNumber = ListParams.page(page);
		CustomerCriteria customerCriteria = new CustomerCriteria();
		customerCriteria.setStartIndex(pageNumber * rows);
		customerCriteria.setMaxCount(rows);
		customerCriteria.setQuery(StringUtils.trimToNull(q));
		customerCriteria.setEmail(StringUtils.trimToNull(email));
		customerCriteria.setSort(ListParams.sort(sort, CustomerListSort.class, null));
		customerCriteria.setOrderBy(ListParams.direction(direction, CriteriaOrderBy.DESC));
		ReadableCustomerList list = customerFacade.getListByStore(merchantStore, customerCriteria, language);
		list.setTotalPages(ListParams.totalPages(list.getRecordsTotal(), rows));
		return list;
	}

	private CustomerCriteria createCustomerCriteria(Integer start, Integer count) {
		CustomerCriteria customerCriteria = new CustomerCriteria();
		Optional.ofNullable(start).ifPresent(customerCriteria::setStartIndex);
		Optional.ofNullable(count).ifPresent(customerCriteria::setMaxCount);
		return customerCriteria;
	}

	@GetMapping("/private/customer/{id}")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
	public ReadableCustomer get(@PathVariable Long id, @Parameter(hidden = true) MerchantStore merchantStore,
			@Parameter(hidden = true) Language language) {
		return customerFacade.getCustomerById(id, merchantStore, language);
	}

	/**
	 * Get logged in customer profile
	 * 
	 * @param merchantStore
	 * @param language
	 * @param request
	 * @return
	 */
	@GetMapping({ "/private/customer/profile", "/auth/customer/profile" })
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
	public ReadableCustomer getAuthUser(@Parameter(hidden = true) MerchantStore merchantStore, @Parameter(hidden = true) Language language,
			HttpServletRequest request) {
		Principal principal = request.getUserPrincipal();
		String userName = principal.getName();
		return customerFacade.getCustomerByNick(userName, merchantStore, language);
	}

	@PatchMapping("/auth/customer/address")
	@Operation(summary = "Updates a loged in customer address", description = "Requires authentication")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")) })
	public void updateAuthUserAddress(@Parameter(hidden = true) MerchantStore merchantStore, @RequestBody PersistableCustomer customer,
			HttpServletRequest request) {
		Principal principal = request.getUserPrincipal();
		String userName = principal.getName();

		customerFacade.updateAddress(userName, customer, merchantStore);

	}

	@PatchMapping("/auth/customer/")
	@Operation(summary = "Updates a loged in customer profile", description = "Requires authentication")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")) })
	public PersistableCustomer update(@Parameter(hidden = true) MerchantStore merchantStore,
			@Valid @RequestBody PersistableCustomer customer, HttpServletRequest request) {

		Principal principal = request.getUserPrincipal();
		String userName = principal.getName();

		return customerFacade.update(userName, customer, merchantStore);
	}
	
	@DeleteMapping("/auth/customer/")
	@Operation(summary = "Deletes a loged in customer profile", description = "Requires authentication")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")) })
	public void delete(@Parameter(hidden = true) MerchantStore merchantStore, @Parameter(hidden = true) Language language,
			HttpServletRequest request) {

		Principal principal = request.getUserPrincipal();
		String userName = principal.getName();
		
		Customer customer;
		try {
			customer = customerFacade.getCustomerByUserName(userName, merchantStore);
			if(customer == null) {
				throw new ResourceNotFoundException("Customer [" + userName + "] not found");
			}
			customerFacade.delete(customer);
		} catch (Exception e) {
			throw new ServiceRuntimeException("An error occured while deleting customer ["+userName+"]");
		}
		

	}

}
