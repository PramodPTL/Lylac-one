package com.salesmanager.shop.store.facade.storefront;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import com.salesmanager.core.business.services.shoppingcart.ShoppingCartService;
import com.salesmanager.core.business.services.storefront.offer.StoreOfferService;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.shoppingcart.ShoppingCart;
import com.salesmanager.shop.model.storefront.offer.ReadableCartOffer;
import com.salesmanager.shop.store.api.exception.FeatureOffException;
import com.salesmanager.shop.store.api.exception.GenericRuntimeException;
import com.salesmanager.shop.store.api.exception.ServiceRuntimeException;

/**
 * An offer code on a cart (storefront plan §8.8 and §11.2): checked before it is stored, so a code
 * that does not work is refused with its reason and nothing is kept (P4). At most 20 tries per cart
 * in 15 minutes against guessing. A stored code is worked out again each time the cart is read.
 * While the offers switch is off the routes answer 404 and a stored code changes nothing.
 */
@Component
public class CartOfferFacade {

	static final int MAX_TRIES = 20;
	static final Duration WINDOW = Duration.ofMinutes(15);

	private record Window(Instant start, int tries) {
	}

	private final StoreOfferService offers;
	private final ShoppingCartService carts;
	private final Map<String, Window> tries = new ConcurrentHashMap<>();
	private final Clock clock = Clock.systemUTC();

	public CartOfferFacade(StoreOfferService offers, ShoppingCartService carts) {
		this.offers = offers;
		this.carts = carts;
	}

	public boolean enabled() {
		return offers.enabled();
	}

	/** Checks the code against the cart now; stores it only when it works. */
	public void apply(MerchantStore store, ShoppingCart cart, String code) throws Exception {
		if (!offers.enabled()) {
			throw new FeatureOffException();
		}
		countTry(store.getCode() + "|" + cart.getShoppingCartCode());
		StoreOfferService.Evaluation e = offers.evaluate(store, StringUtils.trimToEmpty(code),
				offers.lines(cart.getLineItems()), cart.getCustomerId(), Instant.now());
		if (!e.valid()) {
			throw new ServiceRuntimeException(e.errorCode(), e.message());
		}
		cart.setPromoCode(e.offer().getCode());
		cart.setPromoAdded(new Date());
		carts.save(cart);
	}

	public void remove(MerchantStore store, ShoppingCart cart) throws Exception {
		if (!offers.enabled()) {
			throw new FeatureOffException();
		}
		cart.setPromoCode(null);
		cart.setPromoAdded(null);
		carts.save(cart);
	}

	/** What the cart's code gives now, or null without a code or while the switch is off. */
	public ReadableCartOffer readable(MerchantStore store, ShoppingCart cart) {
		if (!offers.enabled() || cart == null || StringUtils.isBlank(cart.getPromoCode())) {
			return null;
		}
		StoreOfferService.Evaluation e = offers.evaluate(store, cart.getPromoCode(), offers.lines(cart.getLineItems()),
				cart.getCustomerId(), Instant.now());
		String title = e.offer() == null ? null : e.offer().getTitle();
		if (e.valid()) {
			return new ReadableCartOffer(e.offer().getCode(), title, e.application().total(), true, null, null, null);
		}
		return new ReadableCartOffer(cart.getPromoCode(), title, null, false, e.errorCode(), e.message(), e.amountToUnlock());
	}

	private void countTry(String key) {
		Instant now = clock.instant();
		if (tries.size() > 10_000) {
			tries.values().removeIf(w -> !now.isBefore(w.start().plus(WINDOW)));
		}
		Window w = tries.compute(key, (k, old) -> old == null || !now.isBefore(old.start().plus(WINDOW))
				? new Window(now, 1) : new Window(old.start(), Math.min(old.tries(), MAX_TRIES) + 1));
		if (w.tries() > MAX_TRIES) {
			throw new GenericRuntimeException("429", "Too many codes tried on this cart. Please try again later.");
		}
	}
}
