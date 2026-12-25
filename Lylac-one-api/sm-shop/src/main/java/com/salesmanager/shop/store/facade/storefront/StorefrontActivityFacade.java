package com.salesmanager.shop.store.facade.storefront;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.salesmanager.core.business.exception.StorefrontRuleException;
import com.salesmanager.core.business.exception.StorefrontRuleException.Reason;
import com.salesmanager.core.business.services.catalog.product.ProductService;
import com.salesmanager.core.business.services.storefront.StorefrontFeatures;
import com.salesmanager.core.business.services.storefront.analytics.StorefrontActivityService;
import com.salesmanager.core.business.services.storefront.analytics.StorefrontActivityService.Count;
import com.salesmanager.core.business.services.storefront.analytics.StorefrontActivityService.EventInput;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.description.ProductDescription;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.model.storefront.analytics.PersistableStorefrontEvents;
import com.salesmanager.shop.model.storefront.analytics.ReadableStorefrontActivity;
import com.salesmanager.shop.store.api.exception.FeatureOffException;

/** Storefront counters (storefront plan R6, ADR 0048): taking events and showing a pharmacy its activity. */
@Component
public class StorefrontActivityFacade {

	private static final int TOP = 10;

	private final StorefrontActivityService activity;
	private final StorefrontFeatures features;
	private final ProductService products;

	public StorefrontActivityFacade(StorefrontActivityService activity, StorefrontFeatures features, ProductService products) {
		this.activity = activity;
		this.features = features;
		this.products = products;
	}

	public void requireOn() {
		if (!features.analytics()) {
			throw new FeatureOffException();
		}
	}

	public int record(MerchantStore store, PersistableStorefrontEvents body) {
		requireOn();
		if (body == null) {
			throw new StorefrontRuleException(Reason.INVALID, "EVENT_UNKNOWN", "Send a list of events.");
		}
		Set<String> unknown = body.getUnknownFields();
		if (!unknown.isEmpty()) {
			throw new StorefrontRuleException(Reason.INVALID, "EVENT_FIELD",
					"Only event and target are taken; leave out " + String.join(", ", unknown) + ".");
		}
		List<EventInput> events = new ArrayList<>();
		if (body.getEvents() != null) {
			for (PersistableStorefrontEvents.Event event : body.getEvents()) {
				if (event == null) {
					throw new StorefrontRuleException(Reason.INVALID, "EVENT_UNKNOWN", "Unknown event.");
				}
				events.add(new EventInput(event.getEvent(), event.getTarget()));
			}
		}
		return activity.record(store.getId(), events);
	}

	public ReadableStorefrontActivity activity(MerchantStore store, int days, Language language) {
		requireOn();
		int span = Math.max(1, Math.min(StorefrontActivityService.MAX_DAYS, days));
		ReadableStorefrontActivity view = new ReadableStorefrontActivity();
		view.setDays(span);
		view.setTo(StorefrontActivityService.today().toString());
		view.setFrom(StorefrontActivityService.today().minusDays(span - 1L).toString());
		Map<String, ReadableStorefrontActivity.Section> sections = new LinkedHashMap<>();
		Map<Long, ReadableStorefrontActivity.ProductCount> productCounts = new LinkedHashMap<>();
		Map<String, ReadableStorefrontActivity.OfferCount> offers = new LinkedHashMap<>();
		for (Count count : activity.counts(store.getId(), span)) {
			switch (count.event()) {
				case "SECTION_SEEN" -> section(sections, count.targetId()).setSeen(count.count());
				case "BANNER_CLICK" -> section(sections, count.targetId()).setClicks(count.count());
				case "PRODUCT_VIEW" -> product(productCounts, count.targetId()).setViews(count.count());
				case "ADD_TO_CART" -> product(productCounts, count.targetId()).setAddedToCart(count.count());
				case "SEARCH" -> {
					view.getSearches().setTotal(view.getSearches().getTotal() + count.count());
					if (!count.targetId().isEmpty()) {
						ReadableStorefrontActivity.TermCount term = new ReadableStorefrontActivity.TermCount();
						term.setTerm(count.targetId());
						term.setCount(count.count());
						view.getSearches().getTerms().add(term);
					}
				}
				case "SEARCH_NO_RESULT" -> view.getSearches().setNoResult(view.getSearches().getNoResult() + count.count());
				case "OFFER_COPIED" -> offer(offers, count.targetId()).setCopied(count.count());
				case "OFFER_APPLIED" -> offer(offers, count.targetId()).setApplied(count.count());
				case "CHECKOUT_STARTED" -> view.setCheckoutsStarted(view.getCheckoutsStarted() + count.count());
				default -> {
					// an event this page does not show
				}
			}
		}
		view.setSections(new ArrayList<>(sections.values()).subList(0, Math.min(TOP * 2, sections.size())));
		List<ReadableStorefrontActivity.ProductCount> top = new ArrayList<>(productCounts.values());
		top.sort((a, b) -> Long.compare(b.getViews() + b.getAddedToCart(), a.getViews() + a.getAddedToCart()));
		top = new ArrayList<>(top.subList(0, Math.min(TOP, top.size())));
		for (ReadableStorefrontActivity.ProductCount count : top) {
			Product product = products.findOne(count.getProductId(), store);
			count.setName(product == null ? null : name(product, language));
		}
		view.setProducts(top);
		view.getSearches().setTerms(new ArrayList<>(view.getSearches().getTerms().subList(0,
				Math.min(TOP, view.getSearches().getTerms().size()))));
		view.setOffers(new ArrayList<>(offers.values()));
		return view;
	}

	private static String name(Product product, Language language) {
		if (product.getDescriptions() != null) {
			for (ProductDescription description : product.getDescriptions()) {
				if (language != null && description.getLanguage() != null
						&& language.getId().equals(description.getLanguage().getId())) {
					return description.getName();
				}
			}
		}
		ProductDescription any = product.getProductDescription();
		return any == null ? product.getSku() : any.getName();
	}

	private static ReadableStorefrontActivity.Section section(Map<String, ReadableStorefrontActivity.Section> map, String id) {
		return map.computeIfAbsent(id, key -> {
			ReadableStorefrontActivity.Section section = new ReadableStorefrontActivity.Section();
			section.setSection(key);
			return section;
		});
	}

	private static ReadableStorefrontActivity.ProductCount product(Map<Long, ReadableStorefrontActivity.ProductCount> map, String id) {
		return map.computeIfAbsent(Long.valueOf(id), key -> {
			ReadableStorefrontActivity.ProductCount product = new ReadableStorefrontActivity.ProductCount();
			product.setProductId(key);
			return product;
		});
	}

	private static ReadableStorefrontActivity.OfferCount offer(Map<String, ReadableStorefrontActivity.OfferCount> map, String code) {
		return map.computeIfAbsent(code, key -> {
			ReadableStorefrontActivity.OfferCount offer = new ReadableStorefrontActivity.OfferCount();
			offer.setCode(key);
			return offer;
		});
	}
}
