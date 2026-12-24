package com.salesmanager.shop.store.controller.order.facade;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.catalog.pricing.PricingService;
import com.salesmanager.core.business.services.order.OrderService;
import com.salesmanager.core.business.services.shipping.delivery.DeliveryUnavailableException;
import com.salesmanager.core.business.services.shipping.delivery.StoreDeliveryPricing;
import com.salesmanager.core.business.services.shipping.delivery.StoreDeliveryPricing.Method;
import com.salesmanager.core.business.services.shipping.delivery.StoreDeliveryPricing.Quote;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.OrderSummary;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.core.model.shipping.ShippingSummary;
import com.salesmanager.core.model.shoppingcart.ShoppingCart;
import com.salesmanager.core.model.storefront.StoreDeliveryConfig;
import com.salesmanager.core.model.storefront.StoreDeliveryZone;
import com.salesmanager.shop.model.order.delivery.ReadableDeliveryOption;
import com.salesmanager.shop.model.order.delivery.ReadableDeliveryOptions;

import jakarta.inject.Inject;

/**
 * Delivery and pickup priced from the store's own delivery settings (ADR 0020): the options a
 * customer sees for a cart, and the delivery line that checkout adds to the order. A store with no
 * delivery settings is left as it was.
 */
@Component
public class StoreDeliveryFacade {

	/** The shipping module code an order gets when the store priced its own delivery. */
	public static final String MODULE = "storedelivery";
	/** The order attribute that tells the pharmacy whether to deliver or to hand the order over. */
	public static final String ATTRIBUTE = "deliveryMethod";

	@Inject
	private OrderService orderService;

	@Inject
	private PricingService pricingService;

	/** The method a checkout chose and the delivery line for it; {@code summary} is null for pickup. */
	public record Choice(Method method, ShippingSummary summary) {
	}

	public boolean configured(MerchantStore store) {
		return StoreDeliveryPricing.configured(store.getDeliveryConfig());
	}

	/** Delivery and pickup for this cart, for the customer to choose from. */
	public ReadableDeliveryOptions options(MerchantStore store, ShoppingCart cart, String postalCode,
			Language language) throws ServiceException {
		ReadableDeliveryOptions options = new ReadableDeliveryOptions();
		StoreDeliveryConfig config = store.getDeliveryConfig();
		if (!StoreDeliveryPricing.configured(config)) {
			return options;
		}
		OrderSummary items = new OrderSummary();
		items.setProducts(new ArrayList<>(cart.getLineItems()));
		BigDecimal subTotal = orderService.caculateOrderTotal(items, store, language).getSubTotal();

		options.setConfigured(true);
		options.setSubTotal(subTotal);
		for (Method method : Method.values()) {
			Quote quote = StoreDeliveryPricing.quote(config, zones(store), method, postalCode, subTotal);
			options.getOptions().add(readable(quote, config, postalCode, store));
		}
		return options;
	}

	/**
	 * The delivery line for an order being placed. Throws {@link DeliveryUnavailableException}, with
	 * words for the customer, when the chosen method cannot be used for this order.
	 */
	public Choice choose(MerchantStore store, String method, Customer customer, BigDecimal subTotal)
			throws ServiceException {
		return choose(store, method, postalCode(customer), subTotal);
	}

	/**
	 * The delivery line for an order going to the given PIN code (a saved address chosen at
	 * checkout, ADR 0041).
	 */
	public Choice choose(MerchantStore store, String method, String postalCode, BigDecimal subTotal)
			throws ServiceException {
		StoreDeliveryConfig config = store.getDeliveryConfig();
		Method chosen = Method.parse(method)
				.orElseThrow(() -> new DeliveryUnavailableException("Choose delivery or pickup."));
		Quote quote = StoreDeliveryPricing.quote(config, zones(store), chosen, postalCode, subTotal);
		if (!quote.available()) {
			throw new DeliveryUnavailableException(message(quote, config, postalCode, store));
		}
		if (chosen == Method.PICKUP) {
			return new Choice(chosen, null);
		}
		ShippingSummary summary = new ShippingSummary();
		summary.setShippingQuote(true);
		summary.setShipping(quote.charge());
		summary.setFreeShipping(quote.free());
		summary.setHandling(BigDecimal.ZERO);
		summary.setTaxOnShipping(false);
		summary.setShippingModule(MODULE);
		summary.setShippingOption(quote.zoneName() != null ? "Delivery to " + quote.zoneName() : "Delivery");
		summary.setShippingOptionCode(chosen.name());
		return new Choice(chosen, summary);
	}

	/** The PIN code delivery is priced for: the delivery address's, else the billing address's. */
	static String postalCode(Customer customer) {
		if (customer == null) {
			return null;
		}
		if (customer.getDelivery() != null && StringUtils.isNotBlank(customer.getDelivery().getPostalCode())) {
			return customer.getDelivery().getPostalCode();
		}
		return customer.getBilling() != null ? customer.getBilling().getPostalCode() : null;
	}

	private static Collection<StoreDeliveryZone> zones(MerchantStore store) {
		return store.getDeliveryZones() == null ? List.of() : store.getDeliveryZones();
	}

	private ReadableDeliveryOption readable(Quote quote, StoreDeliveryConfig config, String postalCode,
			MerchantStore store) throws ServiceException {
		ReadableDeliveryOption option = new ReadableDeliveryOption();
		option.setMethod(quote.method().name());
		option.setAvailable(quote.available());
		if (!quote.available()) {
			option.setMessage(message(quote, config, postalCode, store));
		}
		option.setCharge(quote.charge());
		option.setDisplayCharge(pricingService.getDisplayAmount(quote.charge(), store));
		option.setFree(quote.free());
		option.setMinimumOrder(quote.minimumOrder());
		option.setFreeDeliveryAbove(quote.freeDeliveryAbove());
		if (quote.freeDeliveryAbove() != null) {
			option.setDisplayFreeDeliveryAbove(pricingService.getDisplayAmount(quote.freeDeliveryAbove(), store));
		}
		option.setEstimatedMinutesMin(quote.estimatedMinutesMin());
		option.setEstimatedMinutesMax(quote.estimatedMinutesMax());
		option.setZoneName(quote.zoneName());
		return option;
	}

	/** Why a method cannot be used, in words for the customer. */
	private String message(Quote quote, StoreDeliveryConfig config, String postalCode, MerchantStore store)
			throws ServiceException {
		String collect = config.isPickupEnabled() ? " You can collect the order from the pharmacy instead." : "";
		return switch (quote.problem()) {
		case NO_PICKUP -> "This pharmacy does not offer pickup.";
		case NO_DELIVERY -> "This pharmacy does not deliver." + collect;
		case POSTAL_CODE_NEEDED -> "Enter your PIN code to check delivery.";
		case OUTSIDE_AREA -> "This pharmacy does not deliver to PIN code "
				+ postalCode.trim().toUpperCase(Locale.ROOT) + "." + collect;
		case BELOW_MINIMUM -> "This pharmacy delivers orders of "
				+ pricingService.getDisplayAmount(quote.minimumOrder(), store) + " or more." + collect;
		};
	}
}
