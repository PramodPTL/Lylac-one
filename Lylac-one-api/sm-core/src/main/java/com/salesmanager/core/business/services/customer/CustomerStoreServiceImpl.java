package com.salesmanager.core.business.services.customer;

import jakarta.inject.Inject;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.salesmanager.core.business.repositories.customer.CustomerStoreRepository;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.customer.CustomerStore;
import com.salesmanager.core.model.customer.CustomerStore.LinkSource;
import com.salesmanager.core.model.customer.CustomerStoreId;
import com.salesmanager.core.model.merchant.MerchantStore;

@Service("customerStoreService")
public class CustomerStoreServiceImpl implements CustomerStoreService {

	@Inject
	private CustomerStoreRepository customerStoreRepository;

	@Override
	// Its own transaction, so a lost race with another request for the same link cannot roll
	// back the sign-in, registration or order that asked for it.
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void link(Customer customer, MerchantStore store, LinkSource source) {
		if (customer == null || customer.getId() == null || store == null || store.getId() == null) {
			return;
		}
		CustomerStoreId id = new CustomerStoreId(customer.getId(), store.getId());
		if (customerStoreRepository.existsById(id)) {
			return;
		}
		try {
			customerStoreRepository.saveAndFlush(new CustomerStore(customer.getId(), store.getId(), source));
		} catch (DataIntegrityViolationException alreadyLinked) {
			// Another request created the same link first; the link exists, which is all we need.
		}
	}

	@Override
	public boolean isLinked(Customer customer, MerchantStore store) {
		if (customer == null || customer.getId() == null || store == null || store.getId() == null) {
			return false;
		}
		return customerStoreRepository.existsById(new CustomerStoreId(customer.getId(), store.getId()));
	}
}
