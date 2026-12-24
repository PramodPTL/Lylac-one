package com.salesmanager.core.business.services.customer;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.salesmanager.core.business.repositories.customer.CustomerRepository;
import com.salesmanager.core.business.repositories.customer.CustomerSavedProductRepository;
import com.salesmanager.core.model.customer.CustomerSavedProduct;
import com.salesmanager.core.model.customer.CustomerSavedProduct.ListType;

@Service("customerSavedProductService")
public class CustomerSavedProductServiceImpl implements CustomerSavedProductService {

	private final CustomerSavedProductRepository saved;
	private final CustomerRepository customers;

	public CustomerSavedProductServiceImpl(CustomerSavedProductRepository saved, CustomerRepository customers) {
		this.saved = saved;
		this.customers = customers;
	}

	@Override
	@Transactional(readOnly = true)
	public List<CustomerSavedProduct> list(Long customerId, ListType list) {
		return saved.findByOwner(customerId, list);
	}

	@Override
	@Transactional
	public boolean save(Long customerId, ListType list, Long productId, Integer merchantId, String sku, int quantity) {
		// One customer's adds run one after the other, so the limit and the unique key hold.
		if (customers.lockById(customerId).isEmpty()) {
			throw new IllegalArgumentException("No customer " + customerId);
		}
		int qty = Math.max(1, Math.min(999, quantity));
		Optional<CustomerSavedProduct> existing = saved.findByOwnerAndProduct(customerId, list, productId);
		if (existing.isPresent()) {
			if (list == ListType.SAVED_FOR_LATER && existing.get().getQuantity() != qty) {
				existing.get().setQuantity(qty);
				saved.saveAndFlush(existing.get());
			}
			return false;
		}
		if (saved.countByOwner(customerId, list) >= MAX_PER_LIST) {
			throw new ListFull();
		}
		CustomerSavedProduct row = new CustomerSavedProduct();
		row.setCustomerId(customerId);
		row.setListType(list);
		row.setProductId(productId);
		row.setMerchantId(merchantId);
		row.setSku(sku);
		row.setQuantity(list == ListType.SAVED_FOR_LATER ? qty : 1);
		row.setCreatedAt(Instant.now().truncatedTo(ChronoUnit.MICROS));
		saved.saveAndFlush(row);
		return true;
	}

	@Override
	@Transactional
	public void remove(Long customerId, ListType list, Long productId) {
		saved.deleteByOwnerAndProduct(customerId, list, productId);
	}

	@Override
	@Transactional
	public void deleteAll(Long customerId) {
		saved.deleteByCustomerId(customerId);
	}
}
