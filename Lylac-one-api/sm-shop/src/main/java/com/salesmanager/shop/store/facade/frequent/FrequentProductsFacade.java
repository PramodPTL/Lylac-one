package com.salesmanager.shop.store.facade.frequent;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.EnumSet;
import java.util.List;

import org.springframework.stereotype.Component;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.repositories.order.orderproduct.OrderProductRepository;
import com.salesmanager.core.business.services.catalog.product.ProductService;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.orderstatus.OrderStatus;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.mapper.catalog.product.ReadableProductMapper;
import com.salesmanager.shop.model.customer.frequent.ReadableFrequentProduct;
import com.salesmanager.shop.store.api.exception.RestApiException;
import com.salesmanager.shop.store.api.exception.ServiceRuntimeException;
import com.salesmanager.shop.store.controller.pharmacy.PharmacyProductFacade;
import com.salesmanager.shop.store.facade.product.ProductVisibility;

/**
 * "Buy again" (customer frontend 6.5): the products the signed-in customer ordered most at the
 * request store in the last 12 months, leaving out cancelled and refunded orders, as the store sells
 * them now. Only published products are returned. Only the caller's own orders at this store count.
 */
@Component
public class FrequentProductsFacade {

	public static final int DEFAULT_COUNT = 8;
	public static final int MAX_COUNT = 20;
	/** How far back orders count. */
	public static final int MONTHS = 12;
	private static final EnumSet<OrderStatus> NOT_COUNTED = EnumSet.of(OrderStatus.CANCELED, OrderStatus.REFUNDED);

	private final OrderProductRepository orderProducts;
	private final ProductService products;
	private final ReadableProductMapper productMapper;
	private final PharmacyProductFacade pharmacy;

	public FrequentProductsFacade(OrderProductRepository orderProducts, ProductService products,
			ReadableProductMapper productMapper, PharmacyProductFacade pharmacy) {
		this.orderProducts = orderProducts;
		this.products = products;
		this.productMapper = productMapper;
		this.pharmacy = pharmacy;
	}

	public List<ReadableFrequentProduct> frequent(Customer customer, MerchantStore store, Language language, int count) {
		if (count < 1 || count > MAX_COUNT) {
			throw new RestApiException("count must be between 1 and " + MAX_COUNT);
		}
		Date since = Date.from(ZonedDateTime.now(ZoneId.systemDefault()).minusMonths(MONTHS).toInstant());
		Date now = new Date();
		Language lang = language != null ? language : store.getDefaultLanguage();
		List<ReadableFrequentProduct> result = new ArrayList<>();
		for (Object[] row : orderProducts.frequentSkus(customer.getId(), store.getId(), since, NOT_COUNTED)) {
			if (result.size() >= count) {
				break;
			}
			Product product = bySku((String) row[0], store);
			// Products no longer sold here (gone, unpublished or another store's) are left out.
			if (product == null || !ProductVisibility.isPublishedIn(product, store, now)) {
				continue;
			}
			ReadableFrequentProduct item = new ReadableFrequentProduct();
			item.setProduct(pharmacy.attach(productMapper.convert(product, store, lang)));
			item.setTimesOrdered(((Number) row[1]).longValue());
			Date last = (Date) row[2];
			// The purchase date is a DATE column, read as java.sql.Date, which has no instant.
			item.setLastOrdered(last == null ? null
					: last instanceof java.sql.Date day ? day.toLocalDate().toString()
							: LocalDate.ofInstant(Instant.ofEpochMilli(last.getTime()), ZoneId.systemDefault()).toString());
			result.add(item);
		}
		return result;
	}

	private Product bySku(String sku, MerchantStore store) {
		try {
			return sku == null ? null : products.getBySku(sku, store);
		} catch (ServiceException e) {
			throw new ServiceRuntimeException(e);
		}
	}
}
