package com.salesmanager.core.business.modules.order.total;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import com.salesmanager.core.business.constants.Constants;
import com.salesmanager.core.business.services.storefront.offer.StoreOfferService;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.OrderSummary;
import com.salesmanager.core.model.order.OrderTotal;
import com.salesmanager.core.model.order.OrderTotalType;
import com.salesmanager.core.model.shoppingcart.ShoppingCartItem;
import com.salesmanager.core.model.storefront.offer.OfferApplication;
import com.salesmanager.core.modules.order.total.OrderTotalPostProcessorModule;

/**
 * The pharmacy's offer code in the order total (storefront plan §9.2): replaces the demo
 * {@code PromoCodeCalculatorModule} and its single expired code (P5). The interface works line by
 * line, so the offer is worked out once per summary, kept on it, and each line reads its own share.
 * Off while the offers switch is off (ADR 0044): a stored code then changes nothing.
 */
@Component
public class StoreOfferModule implements OrderTotalPostProcessorModule {

	/** Marks a summary whose code was worked out and gave nothing. */
	private static final OfferApplication NONE = new OfferApplication(null, null, null, Map.of(), BigDecimal.ZERO);

	private final StoreOfferService offers;
	private String name = "storeOffer";
	private String code = "storeOffer";

	public StoreOfferModule(StoreOfferService offers) {
		this.offers = offers;
	}

	@Override
	public OrderTotal caculateProductPiceVariation(OrderSummary summary, ShoppingCartItem item, Product product,
			Customer customer, MerchantStore store) throws Exception {
		if (!offers.enabled() || StringUtils.isBlank(summary.getPromoCode()) || item == null) {
			return null;
		}
		OfferApplication application = summary.getOfferApplication();
		if (application == null) {
			Long customerId = customer != null && !customer.isAnonymous() && customer.getId() != null ? customer.getId()
					: summary.getOfferCustomerId();
			StoreOfferService.Evaluation evaluation = offers.evaluate(store, summary.getPromoCode(),
					offers.lines(summary.getProducts()), customerId, Instant.now());
			application = evaluation.valid() ? evaluation.application() : NONE;
			summary.setOfferApplication(application);
		}
		BigDecimal amount = application.discountBySku().get(item.getSku());
		if (amount == null || amount.signum() <= 0) {
			return null;
		}
		OrderTotal total = new OrderTotal();
		total.setModule(code);
		total.setOrderTotalCode(Constants.OT_DISCOUNT_TITLE);
		total.setOrderTotalType(OrderTotalType.SUBTOTAL);
		total.setTitle(Constants.OT_SUBTOTAL_MODULE_CODE);
		total.setText(application.code());
		total.setValue(amount);
		return total;
	}

	/** The offer worked out for the summary, or null when there is none. */
	public static OfferApplication applied(OrderSummary summary) {
		OfferApplication a = summary.getOfferApplication();
		return a == null || a.offerId() == null ? null : a;
	}

	@Override
	public String getName() {
		return name;
	}

	@Override
	public void setName(String name) {
		this.name = name;
	}

	@Override
	public String getCode() {
		return code;
	}

	@Override
	public void setCode(String code) {
		this.code = code;
	}
}
