package com.salesmanager.shop.store.api.v1.storefront;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.salesmanager.core.business.services.storefront.StorefrontFeatures;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.shop.model.storefront.offer.PersistableOffer;
import com.salesmanager.shop.model.storefront.offer.ReadableOffer;
import com.salesmanager.shop.model.storefront.offer.ReadableOfferList;
import com.salesmanager.shop.model.storefront.offer.ReadablePublicOffer;
import com.salesmanager.shop.store.facade.storefront.OfferFacade;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Store offers (storefront plan R3, §9) and the features the storefront may show (ADR 0044). Offer
 * routes answer 404 while the offers switch is off. Staff routes need ADMIN_STORE for the store in
 * {@code ?store=}.
 */
@RestController
@RequestMapping("/api/v1")
public class StoreOfferApi {

	private final OfferFacade offers;
	private final StorefrontFeatures features;

	public StoreOfferApi(OfferFacade offers, StorefrontFeatures features) {
		this.offers = offers;
		this.features = features;
	}

	/** Which switched features are on, so the storefront and admin hide what is off. */
	@GetMapping("/storefront/features")
	@Operation(summary = "Which storefront features are switched on")
	public Map<String, Boolean> features() {
		return Map.of("offers", features.offers(), "reviews", features.reviews(), "articles", features.articles(),
				"analytics", features.analytics());
	}

	@GetMapping("/store/offers")
	@Operation(summary = "The store's live offers with their terms")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")) })
	public List<ReadablePublicOffer> live(@Parameter(hidden = true) MerchantStore merchantStore) {
		return offers.live(merchantStore);
	}

	@GetMapping("/private/offers")
	@Operation(summary = "The store's offers, newest first")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")) })
	public ReadableOfferList list(@RequestParam(required = false) String status,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int count,
			@Parameter(hidden = true) MerchantStore merchantStore) {
		return offers.list(merchantStore, status, page, count);
	}

	@GetMapping("/private/offers/{id}")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")) })
	public ReadableOffer get(@PathVariable Long id, @Parameter(hidden = true) MerchantStore merchantStore) {
		return offers.get(merchantStore, id);
	}

	@PostMapping("/private/offers")
	@ResponseStatus(HttpStatus.CREATED)
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")) })
	public ReadableOffer create(@RequestBody PersistableOffer body, @Parameter(hidden = true) MerchantStore merchantStore) {
		return offers.create(merchantStore, body);
	}

	@PutMapping("/private/offers/{id}")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")) })
	public ReadableOffer update(@PathVariable Long id, @RequestBody PersistableOffer body,
			@Parameter(hidden = true) MerchantStore merchantStore) {
		return offers.update(merchantStore, id, body);
	}
}
