package com.salesmanager.core.business.services.customer;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.salesmanager.core.business.repositories.customer.CustomerAddressRepository;
import com.salesmanager.core.business.repositories.customer.CustomerRepository;
import com.salesmanager.core.business.repositories.reference.country.CountryRepository;
import com.salesmanager.core.model.common.Billing;
import com.salesmanager.core.model.common.Delivery;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.customer.CustomerAddress;
import com.salesmanager.core.model.reference.country.Country;

/**
 * The address book and its mirror (ADR 0041). Only this service writes both the book and the
 * customer's embedded address, always in one transaction.
 */
@Service("customerAddressService")
public class CustomerAddressServiceImpl implements CustomerAddressService {

	private final CustomerAddressRepository addresses;
	private final CustomerRepository customers;
	private final CountryRepository countries;

	public CustomerAddressServiceImpl(CustomerAddressRepository addresses, CustomerRepository customers,
			CountryRepository countries) {
		this.addresses = addresses;
		this.customers = customers;
		this.countries = countries;
	}

	@Override
	@Transactional(readOnly = true)
	public List<CustomerAddress> list(Long customerId) {
		return addresses.findByOwner(customerId);
	}

	@Override
	@Transactional(readOnly = true)
	public Optional<CustomerAddress> get(Long customerId, Long id) {
		return id == null ? Optional.empty() : addresses.findByOwnerAndId(customerId, id);
	}

	@Override
	@Transactional
	public CustomerAddress create(Long customerId, CustomerAddress values, boolean makeDefault) {
		Customer customer = lockCustomer(customerId);
		List<CustomerAddress> book = addresses.findByOwner(customerId);
		if (book.size() >= MAX_ADDRESSES) {
			throw new LimitReached();
		}
		CustomerAddress a = new CustomerAddress();
		a.setCustomerId(customerId);
		copy(values, a);
		Instant now = now();
		a.setCreatedAt(now);
		a.setUpdatedAt(now);
		boolean becomesDefault = makeDefault || book.isEmpty();
		if (becomesDefault) {
			clearDefault(book);
		}
		a.setDefaultAddress(becomesDefault);
		a = addresses.saveAndFlush(a);
		if (becomesDefault) {
			mirror(customer, a);
		}
		return a;
	}

	@Override
	@Transactional
	public CustomerAddress update(Long customerId, Long id, CustomerAddress values) {
		Customer customer = lockCustomer(customerId);
		CustomerAddress a = addresses.findByOwnerAndId(customerId, id).orElseThrow(() -> new NotFound(id));
		copy(values, a);
		a.setUpdatedAt(now());
		a = addresses.saveAndFlush(a);
		if (a.isDefaultAddress()) {
			mirror(customer, a);
		}
		return a;
	}

	@Override
	@Transactional
	public void delete(Long customerId, Long id) {
		Customer customer = lockCustomer(customerId);
		CustomerAddress a = addresses.findByOwnerAndId(customerId, id).orElseThrow(() -> new NotFound(id));
		boolean wasDefault = a.isDefaultAddress();
		addresses.delete(a);
		addresses.flush();
		if (wasDefault) {
			// the most recently changed remaining address takes over; with none left, the embedded
			// address stays as it is (orders keep their own copies)
			List<CustomerAddress> rest = addresses.findByOwner(customerId);
			if (!rest.isEmpty()) {
				CustomerAddress next = rest.get(0);
				next.setDefaultAddress(true);
				addresses.saveAndFlush(next);
				mirror(customer, next);
			}
		}
	}

	@Override
	@Transactional
	public void setDefault(Long customerId, Long id) {
		Customer customer = lockCustomer(customerId);
		CustomerAddress a = addresses.findByOwnerAndId(customerId, id).orElseThrow(() -> new NotFound(id));
		if (!a.isDefaultAddress()) {
			clearDefault(addresses.findByOwner(customerId));
			a.setDefaultAddress(true);
			a.setUpdatedAt(now());
			addresses.saveAndFlush(a);
		}
		mirror(customer, a);
	}

	@Override
	@Transactional
	public void syncDefaultFromCustomer(Long customerId) {
		Customer customer = lockCustomer(customerId);
		Delivery d = customer.getDelivery();
		Billing b = customer.getBilling();
		String street = d != null && StringUtils.isNotBlank(d.getAddress()) ? d.getAddress() : b == null ? null : b.getAddress();
		String city = d != null && StringUtils.isNotBlank(d.getCity()) ? d.getCity() : b == null ? null : b.getCity();
		String postcode = d != null && StringUtils.isNotBlank(d.getPostalCode()) ? d.getPostalCode()
				: b == null ? null : b.getPostalCode();
		Country country = d != null && d.getCountry() != null ? d.getCountry() : b == null ? null : b.getCountry();
		if (StringUtils.isAnyBlank(street, city, postcode) || country == null
				|| StringUtils.length(country.getIsoCode()) != 2) {
			return;
		}
		List<CustomerAddress> book = addresses.findByOwner(customerId);
		CustomerAddress a = book.stream().filter(CustomerAddress::isDefaultAddress).findFirst().orElse(null);
		Instant now = now();
		if (a == null) {
			if (book.size() >= MAX_ADDRESSES) {
				return;
			}
			a = new CustomerAddress();
			a.setCustomerId(customerId);
			a.setLabel(CustomerAddress.Label.HOME);
			a.setCreatedAt(now);
			a.setDefaultAddress(true);
		}
		if (!street.equals(a.getAddressLine())) {
			a.setLandmark(null);
		}
		a.setFirstName(firstNonBlank(d == null ? null : d.getFirstName(), b == null ? null : b.getFirstName(), ""));
		a.setLastName(firstNonBlank(d == null ? null : d.getLastName(), b == null ? null : b.getLastName(), null));
		a.setPhone(firstNonBlank(d == null ? null : d.getTelephone(), b == null ? null : b.getTelephone(), null));
		a.setAddressLine(street);
		a.setCity(city);
		a.setStateProvince(firstNonBlank(d == null ? null : d.getState(), b == null ? null : b.getState(), null));
		a.setPostalCode(postcode);
		a.setCountryCode(country.getIsoCode().toUpperCase());
		a.setUpdatedAt(now);
		addresses.saveAndFlush(a);
	}

	@Override
	@Transactional
	public void deleteAll(Long customerId) {
		addresses.deleteByCustomerId(customerId);
	}

	/**
	 * The customer row, locked for this transaction, so that two address changes of one customer
	 * run one after the other and the "one default" rule holds.
	 */
	private Customer lockCustomer(Long customerId) {
		if (customers.lockForAddressChange(customerId).isEmpty()) {
			throw new NotFound(customerId);
		}
		return customers.findById(customerId).orElseThrow(() -> new NotFound(customerId));
	}

	private void clearDefault(List<CustomerAddress> book) {
		for (CustomerAddress other : book) {
			if (other.isDefaultAddress()) {
				other.setDefaultAddress(false);
				addresses.saveAndFlush(other);
			}
		}
	}

	/** Copies the default address into the customer's embedded delivery and billing address. */
	private void mirror(Customer customer, CustomerAddress a) {
		Country country = countries.findByIsoCode(a.getCountryCode());
		Delivery d = customer.getDelivery() == null ? new Delivery() : customer.getDelivery();
		d.setFirstName(a.getFirstName());
		d.setLastName(a.getLastName());
		d.setTelephone(a.getPhone());
		d.setAddress(a.getAddressLine());
		d.setCity(a.getCity());
		d.setState(a.getStateProvince());
		d.setPostalCode(a.getPostalCode());
		d.setCountry(country);
		d.setZone(null);
		customer.setDelivery(d);
		Billing b = customer.getBilling() == null ? new Billing() : customer.getBilling();
		// the billing name and phone are the account's own; they are filled only when empty
		b.setFirstName(firstNonBlank(b.getFirstName(), a.getFirstName(), ""));
		b.setLastName(firstNonBlank(b.getLastName(), a.getLastName(), ""));
		b.setTelephone(firstNonBlank(b.getTelephone(), a.getPhone(), null));
		b.setAddress(a.getAddressLine());
		b.setCity(a.getCity());
		b.setState(a.getStateProvince());
		b.setPostalCode(a.getPostalCode());
		if (country != null) {
			b.setCountry(country);
		}
		b.setZone(null);
		customer.setBilling(b);
		customers.save(customer);
	}

	private static void copy(CustomerAddress from, CustomerAddress to) {
		to.setLabel(from.getLabel() == null ? CustomerAddress.Label.HOME : from.getLabel());
		to.setCustomLabel(to.getLabel() == CustomerAddress.Label.OTHER ? StringUtils.trimToNull(from.getCustomLabel()) : null);
		to.setFirstName(StringUtils.trimToEmpty(from.getFirstName()));
		to.setLastName(StringUtils.trimToNull(from.getLastName()));
		to.setPhone(StringUtils.trimToNull(from.getPhone()));
		to.setAddressLine(StringUtils.trimToEmpty(from.getAddressLine()));
		to.setLandmark(StringUtils.trimToNull(from.getLandmark()));
		to.setCity(StringUtils.trimToEmpty(from.getCity()));
		to.setStateProvince(StringUtils.trimToNull(from.getStateProvince()));
		to.setCountryCode(StringUtils.upperCase(StringUtils.trimToEmpty(from.getCountryCode())));
		to.setPostalCode(StringUtils.trimToEmpty(from.getPostalCode()));
	}

	private static String firstNonBlank(String a, String b, String fallback) {
		return StringUtils.isNotBlank(a) ? a.trim() : StringUtils.isNotBlank(b) ? b.trim() : fallback;
	}

	private static Instant now() {
		return Instant.now().truncatedTo(ChronoUnit.MICROS);
	}
}
