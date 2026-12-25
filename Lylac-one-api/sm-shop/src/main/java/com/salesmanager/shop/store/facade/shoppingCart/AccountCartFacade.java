package com.salesmanager.shop.store.facade.shoppingCart;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.salesmanager.core.business.services.catalog.product.ProductService;
import com.salesmanager.core.business.services.catalog.product.stock.ProductStock;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.business.services.merchant.StoreAvailability;
import com.salesmanager.core.business.services.shoppingcart.AccountCartService;
import com.salesmanager.core.business.services.shoppingcart.ShoppingCartService;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.shoppingcart.ShoppingCart;
import com.salesmanager.core.model.shoppingcart.ShoppingCartAttributeItem;
import com.salesmanager.core.model.shoppingcart.ShoppingCartItem;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.model.catalog.product.attribute.ProductAttribute;
import com.salesmanager.shop.model.shoppingcart.PersistableShoppingCartItem;
import com.salesmanager.shop.model.shoppingcart.ReadableAccountCart;
import com.salesmanager.shop.model.shoppingcart.ReadableClaimedCart;
import com.salesmanager.shop.model.shoppingcart.ReadableShoppingCart;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;
import com.salesmanager.shop.store.api.exception.ServiceRuntimeException;
import com.salesmanager.shop.store.controller.shoppingCart.facade.ShoppingCartFacade;

/**
 * Carts owned by the signed-in customer (ADR 0042, customer frontend Phase 2b): one open cart per
 * customer per pharmacy, read and changed only by its owner, claimed from the device at sign-in.
 */
@Service
public class AccountCartFacade {

	private final AccountCartService accountCarts;
	private final ShoppingCartService shoppingCartService;
	private final ShoppingCartFacade cartFacade;
	private final CartAccess access;
	private final TransactionTemplate transaction;
	private final ProductService products;

	public AccountCartFacade(AccountCartService accountCarts, ShoppingCartService shoppingCartService,
			ShoppingCartFacade cartFacade, CartAccess access,
			@Qualifier("transactionManager") PlatformTransactionManager transactionManager, ProductService products) {
		this.products = products;
		this.accountCarts = accountCarts;
		this.shoppingCartService = shoppingCartService;
		this.cartFacade = cartFacade;
		this.access = access;
		this.transaction = new TransactionTemplate(transactionManager);
	}

	/**
	 * Adds to the caller's open cart at this store (the quantity is added to what the line holds),
	 * or starts one owned by the caller.
	 */
	public ReadableShoppingCart add(Customer customer, PersistableShoppingCartItem item, MerchantStore store, Language language) {
		try {
			Optional<ShoppingCart> open = accountCarts.openCart(customer.getId(), store)
					.flatMap(cart -> accountCarts.peek(store, cart.getShoppingCartCode()));
			if (open.isPresent()) {
				Product product = item.getProduct() == null ? null : products.getBySku(item.getProduct(), store);
				if (product != null) {
					item.setQuantity(quantityOf(open.get(), product.getId()) + item.getQuantity());
				}
				return cartFacade.modifyCart(open.get().getShoppingCartCode(), item, store, language);
			}
			ReadableShoppingCart created = cartFacade.addToCart(item, store, language);
			return claim(customer, store, created.getCode(), language).getCart();
		} catch (RuntimeException e) {
			throw e;
		} catch (Exception e) {
			throw new ServiceRuntimeException(e);
		}
	}

	/**
	 * Takes over an unowned device cart. When the caller already has an open cart at this store, the
	 * device cart's lines are added to it (each capped at the stock) and the device cart is deleted.
	 * Claiming one's own cart again returns it. Another customer's, an ordered, an unknown or another
	 * store's cart answers 404. One customer's claims run one after the other (customer-row lock).
	 */
	public ReadableClaimedCart claim(Customer customer, MerchantStore store, String code, Language language) {
		Claimed claimed = transaction.execute(status -> claimInTransaction(customer, store, code));
		try {
			ReadableClaimedCart result = new ReadableClaimedCart();
			result.setMerged(claimed.merged);
			result.setReduced(claimed.reduced);
			result.setCart(cartFacade.getByCode(claimed.code, store, language));
			return result;
		} catch (Exception e) {
			throw new ServiceRuntimeException(e);
		}
	}

	private record Claimed(String code, boolean merged, List<String> reduced) {
	}

	private Claimed claimInTransaction(Customer customer, MerchantStore store, String code) {
		accountCarts.lockCustomer(customer.getId());
		ShoppingCart device = accountCarts.peek(store, code).orElse(null);
		if (device == null || AccountCartService.ordered(device)) {
			throw new ResourceNotFoundException(CartAccess.NOT_FOUND);
		}
		if (device.getCustomerId() != null) {
			if (device.getCustomerId().equals(customer.getId())) {
				return new Claimed(device.getShoppingCartCode(), false, List.of());
			}
			throw new ResourceNotFoundException(CartAccess.NOT_FOUND);
		}
		// the account's cart with its lines (the open-carts query reads the carts only)
		Optional<ShoppingCart> account = accountCarts.openCart(customer.getId(), store)
				.filter(cart -> !cart.getId().equals(device.getId()))
				.flatMap(cart -> accountCarts.peek(store, cart.getShoppingCartCode()));
		if (account.isEmpty()) {
			if (!accountCarts.takeOwnership(device, customer.getId())) {
				throw new ResourceNotFoundException(CartAccess.NOT_FOUND);
			}
			return new Claimed(device.getShoppingCartCode(), false, List.of());
		}
		// Lock the device cart first, so a guest checkout or another account cannot use it while it is
		// merged (it is not given an owner: a second open cart of the customer would break the
		// one-open-cart rule, which PostgreSQL enforces with a unique index).
		if (!accountCarts.lockUnownedOpen(device)) {
			throw new ResourceNotFoundException(CartAccess.NOT_FOUND);
		}
		ShoppingCart target = account.get();
		List<String> reduced = new ArrayList<>();
		try {
			for (ShoppingCartItem line : device.getLineItems()) {
				if (line.getProductId() == null || line.getQuantity() == null || line.getQuantity() < 1) {
					continue;
				}
				// the cart's lines carry the product id only; the product is looked up at this store
				Product product = products.findOne(line.getProductId(), store);
				if (product == null) {
					reduced.add(String.valueOf(line.getProductId()));
					continue;
				}
				String sku = product.getSku();
				int current = quantityOf(target, product.getId());
				int wanted = current + line.getQuantity();
				int stock = ProductStock.quantity(ProductStock.row(product, store));
				int kept = Math.min(wanted, stock);
				if (kept < wanted) {
					reduced.add(sku);
				}
				if (kept <= current) {
					continue;
				}
				PersistableShoppingCartItem item = new PersistableShoppingCartItem();
				item.setProduct(sku);
				item.setQuantity(kept);
				item.setAttributes(attributes(line));
				cartFacade.modifyCart(target.getShoppingCartCode(), item, store, store.getDefaultLanguage());
				target = accountCarts.peek(store, target.getShoppingCartCode()).orElse(target);
			}
			ShoppingCart toDelete = accountCarts.peek(store, device.getShoppingCartCode()).orElse(null);
			if (toDelete != null) {
				shoppingCartService.delete(toDelete);
			}
		} catch (RuntimeException e) {
			throw e;
		} catch (Exception e) {
			throw new ServiceRuntimeException(e);
		}
		return new Claimed(target.getShoppingCartCode(), true, reduced);
	}

	public ReadableShoppingCart read(Customer customer, MerchantStore store, String code, Language language) {
		access.require(store, code, customer, false);
		return call(() -> cartFacade.getByCode(code, store, language));
	}

	public ReadableShoppingCart modify(Customer customer, MerchantStore store, String code, PersistableShoppingCartItem item,
			Language language) {
		access.require(store, code, customer, true);
		return call(() -> cartFacade.modifyCart(code, item, store, language));
	}

	public ReadableShoppingCart removeLine(Customer customer, MerchantStore store, String code, String sku, Language language) {
		access.require(store, code, customer, true);
		return call(() -> cartFacade.removeShoppingCartItem(code, sku, store, language, true));
	}

	public ReadableShoppingCart promo(Customer customer, MerchantStore store, String code, String promo, Language language) {
		access.require(store, code, customer, true);
		return call(() -> cartFacade.modifyCart(code, promo, store, language));
	}

	public ReadableShoppingCart removePromo(Customer customer, MerchantStore store, String code, Language language) {
		access.require(store, code, customer, true);
		return call(() -> cartFacade.removePromo(code, store, language));
	}

	/** The caller's open carts at visible stores, newest first. */
	public List<ReadableAccountCart> openCarts(Customer customer) {
		List<ReadableAccountCart> result = new ArrayList<>();
		for (ShoppingCart cart : accountCarts.openCarts(customer.getId())) {
			MerchantStore store = cart.getMerchantStore();
			if (StoreAvailability.of(store).isEmpty()) {
				continue;
			}
			ReadableAccountCart r = new ReadableAccountCart();
			r.setCode(cart.getShoppingCartCode());
			r.setStoreCode(store.getCode());
			r.setStoreName(store.getStorename());
			r.setStoreSlug(store.getStoreSlug());
			r.setCurrency(store.getCurrency() == null ? null : store.getCurrency().getCode());
			ShoppingCart full = accountCarts.peek(store, cart.getShoppingCartCode()).orElse(cart);
			r.setItemCount(full.getLineItems() == null ? 0
					: full.getLineItems().stream().mapToInt(line -> line.getQuantity() == null ? 0 : line.getQuantity()).sum());
			r.setUpdated(cart.getAuditSection() == null || cart.getAuditSection().getDateModified() == null ? null
					: cart.getAuditSection().getDateModified().toInstant().toString());
			result.add(r);
		}
		return result;
	}

	private static int quantityOf(ShoppingCart cart, Long productId) {
		if (cart.getLineItems() == null || productId == null) {
			return 0;
		}
		return cart.getLineItems().stream()
				.filter(line -> productId.equals(line.getProductId()))
				.mapToInt(line -> line.getQuantity() == null ? 0 : line.getQuantity())
				.sum();
	}

	private static List<ProductAttribute> attributes(ShoppingCartItem line) {
		List<ProductAttribute> attributes = new ArrayList<>();
		if (line.getAttributes() != null) {
			for (ShoppingCartAttributeItem attribute : line.getAttributes()) {
				ProductAttribute a = new ProductAttribute();
				a.setId(attribute.getProductAttributeId());
				attributes.add(a);
			}
		}
		return attributes;
	}

	private interface Call<T> {
		T run() throws Exception;
	}

	private static <T> T call(Call<T> call) {
		try {
			return call.run();
		} catch (RuntimeException e) {
			throw e;
		} catch (Exception e) {
			throw new ServiceRuntimeException(e);
		}
	}
}
