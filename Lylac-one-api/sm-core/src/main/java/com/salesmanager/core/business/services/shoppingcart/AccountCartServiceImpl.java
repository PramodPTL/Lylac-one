package com.salesmanager.core.business.services.shoppingcart;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.salesmanager.core.business.repositories.customer.CustomerRepository;
import com.salesmanager.core.business.repositories.shoppingcart.ShoppingCartRepository;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.shoppingcart.ShoppingCart;

@Service("accountCartService")
public class AccountCartServiceImpl implements AccountCartService {

	private final ShoppingCartRepository carts;
	private final CustomerRepository customers;

	public AccountCartServiceImpl(ShoppingCartRepository carts, CustomerRepository customers) {
		this.carts = carts;
		this.customers = customers;
	}

	@Override
	@Transactional(readOnly = true)
	public Optional<ShoppingCart> peek(MerchantStore store, String code) {
		if (store == null || store.getId() == null || code == null || code.isBlank()) {
			return Optional.empty();
		}
		return Optional.ofNullable(carts.findByCode(store.getId(), code));
	}

	@Override
	@Transactional(readOnly = true)
	public Optional<ShoppingCart> peekById(MerchantStore store, Long id) {
		if (store == null || store.getId() == null || id == null) {
			return Optional.empty();
		}
		return Optional.ofNullable(carts.findById(store.getId(), id));
	}

	@Override
	@Transactional(readOnly = true)
	public Optional<ShoppingCart> openCart(Long customerId, MerchantStore store) {
		return carts.findOpenByCustomer(customerId).stream()
				.filter(cart -> cart.getMerchantStore().getId().equals(store.getId()))
				.findFirst();
	}

	@Override
	@Transactional(readOnly = true)
	public List<ShoppingCart> openCarts(Long customerId) {
		return carts.findOpenByCustomer(customerId);
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void lockCustomer(Long customerId) {
		if (customers.lockById(customerId).isEmpty()) {
			throw new IllegalArgumentException("No customer " + customerId);
		}
	}

	@Override
	@Transactional
	public boolean takeOwnership(ShoppingCart cart, Long customerId) {
		return carts.takeOwnership(cart.getId(), customerId) == 1;
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public boolean lockUnownedOpen(ShoppingCart cart) {
		return carts.lockUnownedOpen(cart.getId()).isPresent();
	}
}
