package com.salesmanager.core.business.services.storefront.directory;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.salesmanager.core.business.repositories.catalog.product.ProductRepository;
import com.salesmanager.core.business.repositories.storefront.directory.StoreDirectoryRepository;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.storefront.directory.StoreDirectoryListing;

/**
 * Which pharmacies agreed to be listed on Lylac-One's own pages, and what those pages may show of
 * them (brand site plan, modules 6.1, 6.2 and 8.1). It changes nothing else: the pharmacies near a
 * customer (nearbyStore) do not depend on it.
 */
@Service
public class StoreDirectoryService {

	public enum ProductOrder {
		NAME, NEWEST
	}

	/** A city and the number of listed pharmacies in it. */
	public record City(String name, long pharmacies) {
	}

	private final StoreDirectoryRepository directory;
	private final ProductRepository products;

	public StoreDirectoryService(StoreDirectoryRepository directory, ProductRepository products) {
		this.directory = directory;
		this.products = products;
	}

	@Transactional(readOnly = true)
	public Optional<StoreDirectoryListing> listing(MerchantStore store) {
		return directory.findById(store.getId());
	}

	/** Lists the pharmacy or takes it off; a repeated yes keeps the first date and name. */
	@Transactional
	public Optional<StoreDirectoryListing> setListed(MerchantStore store, boolean listed, String user) {
		Optional<StoreDirectoryListing> now = directory.findById(store.getId());
		if (listed == now.isPresent()) {
			return now;
		}
		if (!listed) {
			directory.delete(now.get());
			return Optional.empty();
		}
		return Optional.of(directory.saveAndFlush(new StoreDirectoryListing(store.getId(), Instant.now().truncatedTo(ChronoUnit.SECONDS), user)));
	}

	/** One page of the listed pharmacies' products that need no prescription and are published. */
	@Transactional(readOnly = true)
	public Page<Product> products(String query, ProductOrder order, int page, int count) {
		PageRequest request = PageRequest.of(page, count);
		String name = contains(query);
		Date now = new Date();
		Page<Long> ids = order == ProductOrder.NEWEST ? directory.newestProducts(name, now, request)
				: directory.productsByName(name, now, request);
		if (ids.isEmpty()) {
			return new PageImpl<>(List.of(), request, ids.getTotalElements());
		}
		Map<Long, Product> found = new HashMap<>();
		products.getProductsListByIds(new LinkedHashSet<>(ids.getContent())).forEach(p -> found.put(p.getId(), p));
		return new PageImpl<>(ids.stream().map(found::get).filter(Objects::nonNull).toList(), request, ids.getTotalElements());
	}

	/** One page of the listed pharmacies, by name; a blank city means every city. */
	@Transactional(readOnly = true)
	public Page<MerchantStore> stores(String city, String query, int page, int count) {
		return directory.stores(city == null ? "" : city.trim().toLowerCase(Locale.ROOT), contains(query), PageRequest.of(page, count));
	}

	@Transactional(readOnly = true)
	public List<City> cities() {
		return directory.cities().stream().map(row -> new City((String) row[0], (Long) row[1])).toList();
	}

	/** A LIKE pattern for "contains", in which the caller's % and _ are plain characters. */
	static String contains(String text) {
		String plain = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
		return "%" + plain.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
	}
}
