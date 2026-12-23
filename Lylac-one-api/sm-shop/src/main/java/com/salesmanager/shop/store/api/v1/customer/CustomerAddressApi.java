package com.salesmanager.shop.store.api.v1.customer;

import java.security.Principal;
import java.util.List;
import java.util.regex.Pattern;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.lang3.StringUtils;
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

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.customer.CustomerAddressService;
import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.business.services.reference.country.CountryService;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.customer.CustomerAddress;
import com.salesmanager.shop.model.customer.address.PersistableCustomerAddress;
import com.salesmanager.shop.model.customer.address.ReadableCustomerAddress;
import com.salesmanager.shop.store.api.exception.ConflictException;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;
import com.salesmanager.shop.store.api.exception.RestApiException;
import com.salesmanager.shop.store.api.exception.UnauthorizedException;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * The signed-in customer's address book (ADR 0041, customer frontend Phase 3b). Accounts work at
 * every store, so the book is the same at every store and takes no store parameter. Every route
 * reads and writes only the caller's own addresses; another customer's id answers 404.
 */
@RestController
@RequestMapping("/api/v1/auth/customer/addresses")
@Tag(name = "Customer address book")
public class CustomerAddressApi {

	static final int CUSTOM_LABEL_MAX = 40;
	private static final Pattern PHONE = Pattern.compile("^\\+?[0-9][0-9 ()-]{6,19}$");
	private static final Pattern INDIA_PIN = Pattern.compile("^[1-9][0-9]{5}$");
	private static final Pattern POSTAL = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9 -]{1,19}$");

	@Inject
	private CustomerAddressService addresses;

	@Inject
	private CustomerService customerService;

	@Inject
	private CountryService countryService;

	@GetMapping
	@Operation(summary = "Lists the signed-in customer's saved addresses, the default first")
	public List<ReadableCustomerAddress> list(HttpServletRequest request) {
		Customer customer = signedIn(request);
		return addresses.list(customer.getId()).stream().map(CustomerAddressApi::readable).toList();
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Adds an address; the first one becomes the default. At most 10.")
	public ReadableCustomerAddress create(@RequestBody PersistableCustomerAddress body, HttpServletRequest request) {
		Customer customer = signedIn(request);
		CustomerAddress values = checked(body);
		try {
			return readable(addresses.create(customer.getId(), values, body.isDefaultAddress()));
		} catch (CustomerAddressService.LimitReached e) {
			throw new ConflictException(e.getMessage());
		}
	}

	@PutMapping("/{id}")
	@Operation(summary = "Replaces one of the signed-in customer's addresses")
	public ReadableCustomerAddress update(@PathVariable Long id, @RequestBody PersistableCustomerAddress body,
			HttpServletRequest request) {
		Customer customer = signedIn(request);
		CustomerAddress values = checked(body);
		try {
			return readable(addresses.update(customer.getId(), id, values));
		} catch (CustomerAddressService.NotFound e) {
			throw new ResourceNotFoundException("Address not found");
		}
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Deletes an address; another becomes the default when it was the default")
	public void delete(@PathVariable Long id, HttpServletRequest request) {
		Customer customer = signedIn(request);
		try {
			addresses.delete(customer.getId(), id);
		} catch (CustomerAddressService.NotFound e) {
			throw new ResourceNotFoundException("Address not found");
		}
	}

	@PutMapping("/{id}/default")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Makes an address the default; the account address follows it")
	public void makeDefault(@PathVariable Long id, HttpServletRequest request) {
		Customer customer = signedIn(request);
		try {
			addresses.setDefault(customer.getId(), id);
		} catch (CustomerAddressService.NotFound e) {
			throw new ResourceNotFoundException("Address not found");
		}
	}

	private Customer signedIn(HttpServletRequest request) {
		Principal principal = request.getUserPrincipal();
		Customer customer = principal == null ? null : customerService.getByNick(principal.getName());
		if (customer == null) {
			throw new UnauthorizedException("Sign in to see your addresses");
		}
		return customer;
	}

	/** Checks the body and returns the values to save; any problem answers 400 with its reason. */
	CustomerAddress checked(PersistableCustomerAddress body) {
		if (body == null) {
			throw new RestApiException("The address is missing");
		}
		CustomerAddress a = new CustomerAddress();
		CustomerAddress.Label label;
		try {
			label = CustomerAddress.Label.valueOf(StringUtils.upperCase(StringUtils.defaultIfBlank(body.getLabel(), "HOME")).trim());
		} catch (IllegalArgumentException e) {
			throw new RestApiException("The label must be HOME, WORK or OTHER");
		}
		a.setLabel(label);
		String custom = StringUtils.trimToNull(body.getCustomLabel());
		if (custom != null) {
			if (label != CustomerAddress.Label.OTHER) {
				throw new RestApiException("A custom name is only for the label OTHER");
			}
			if (custom.length() > CUSTOM_LABEL_MAX) {
				throw new RestApiException("The custom name can be at most " + CUSTOM_LABEL_MAX + " characters");
			}
		}
		a.setCustomLabel(custom);
		a.setFirstName(required(body.getFirstName(), "name", 64));
		a.setLastName(optional(body.getLastName(), "last name", 64));
		String phone = required(body.getPhone(), "phone number", 32);
		if (!PHONE.matcher(phone).matches()) {
			throw new RestApiException("The phone number is not valid");
		}
		a.setPhone(phone);
		a.setAddressLine(required(body.getAddressLine(), "address", 256));
		a.setLandmark(optional(body.getLandmark(), "landmark", 128));
		a.setCity(required(body.getCity(), "city", 100));
		a.setStateProvince(optional(body.getStateProvince(), "state", 100));
		String country = StringUtils.upperCase(required(body.getCountry(), "country", 2));
		if (country.length() != 2 || !knownCountry(country)) {
			throw new RestApiException("The country must be a two-letter country code");
		}
		a.setCountryCode(country);
		String postal = required(body.getPostalCode(), "PIN code", 20);
		if ("IN".equals(country) ? !INDIA_PIN.matcher(postal).matches() : !POSTAL.matcher(postal).matches()) {
			throw new RestApiException("IN".equals(country) ? "The PIN code must be 6 digits" : "The postal code is not valid");
		}
		a.setPostalCode(postal);
		return a;
	}

	private boolean knownCountry(String code) {
		try {
			return countryService.getByCode(code) != null;
		} catch (ServiceException e) {
			return false;
		}
	}

	private static String required(String value, String name, int max) {
		String v = StringUtils.trimToNull(value);
		if (v == null) {
			throw new RestApiException("The " + name + " is required");
		}
		if (v.length() > max) {
			throw new RestApiException("The " + name + " can be at most " + max + " characters");
		}
		return v;
	}

	private static String optional(String value, String name, int max) {
		String v = StringUtils.trimToNull(value);
		if (v != null && v.length() > max) {
			throw new RestApiException("The " + name + " can be at most " + max + " characters");
		}
		return v;
	}

	static ReadableCustomerAddress readable(CustomerAddress a) {
		ReadableCustomerAddress r = new ReadableCustomerAddress();
		r.setId(a.getId());
		r.setLabel(a.getLabel().name());
		r.setCustomLabel(a.getCustomLabel());
		r.setFirstName(a.getFirstName());
		r.setLastName(a.getLastName());
		r.setPhone(a.getPhone());
		r.setAddressLine(a.getAddressLine());
		r.setLandmark(a.getLandmark());
		r.setCity(a.getCity());
		r.setStateProvince(a.getStateProvince());
		r.setCountry(a.getCountryCode());
		r.setPostalCode(a.getPostalCode());
		r.setDefaultAddress(a.isDefaultAddress());
		r.setUpdatedAt(a.getUpdatedAt() == null ? null : a.getUpdatedAt().toString());
		return r;
	}
}
