package com.salesmanager.shop.store.facade.storefront;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import com.salesmanager.core.business.exception.ReviewRefusedException;
import com.salesmanager.core.business.exception.StorefrontRuleException;
import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.catalog.product.ProductService;
import com.salesmanager.core.business.services.catalog.product.review.ProductReviewService;
import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.storefront.StorefrontFeatures;
import com.salesmanager.core.business.services.storefront.review.ReviewSummary;
import com.salesmanager.core.business.services.storefront.review.StoreReviewService;
import com.salesmanager.core.business.services.storefront.review.StoreReviewService.Kind;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.review.ProductReview;
import com.salesmanager.core.model.catalog.product.review.ProductReviewDescription;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.order.orderstatus.OrderStatus;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.core.model.storefront.review.ProductReviewDetail;
import com.salesmanager.core.model.storefront.review.ReviewStatus;
import com.salesmanager.core.model.storefront.review.StoreReview;
import com.salesmanager.shop.mapper.catalog.product.ReadablePublicReviewMapper;
import com.salesmanager.shop.model.catalog.product.ReadablePublicReview;
import com.salesmanager.shop.model.storefront.review.PersistableCustomerProductReview;
import com.salesmanager.shop.model.storefront.review.PersistableStoreReview;
import com.salesmanager.shop.model.storefront.review.ReadableOrderProductReview;
import com.salesmanager.shop.model.storefront.review.ReadableOrderReview;
import com.salesmanager.shop.model.storefront.review.ReadableReviewSummary;
import com.salesmanager.shop.model.storefront.review.ReadableStaffReview;
import com.salesmanager.shop.model.storefront.review.ReadableStaffReviewList;
import com.salesmanager.shop.model.storefront.review.ReadableStoreReviewList;
import com.salesmanager.shop.store.api.exception.FeatureOffException;

/**
 * Reviews for the API (storefront plan R4, §9.3 and §11; ADR 0046). Public views carry the rating,
 * the words, the month, the first name, "verified", "edited" and the pharmacy's reply only; staff
 * views add the order number and status, never contact details. Everything answers 404 while the
 * reviews switch is off (ADR 0044).
 */
@Component
public class StoreReviewFacade {

	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneId.of("Asia/Kolkata"));
	private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyy-MM").withZone(ZoneId.of("Asia/Kolkata"));
	private static final int MAX_PAGE = 50;

	private final StoreReviewService reviews;
	private final StorefrontFeatures features;
	private final CustomerService customers;
	private final ProductService products;
	private final ProductReviewService productReviews;
	private final MerchantStoreService stores;

	public StoreReviewFacade(StoreReviewService reviews, StorefrontFeatures features, CustomerService customers,
			ProductService products, ProductReviewService productReviews, MerchantStoreService stores) {
		this.reviews = reviews;
		this.features = features;
		this.customers = customers;
		this.products = products;
		this.productReviews = productReviews;
		this.stores = stores;
	}

	public boolean on() {
		return features.reviews();
	}

	public void requireOn() {
		if (!features.reviews()) {
			throw new FeatureOffException();
		}
	}

	private static PageRequest page(int page, int count) {
		return PageRequest.of(Math.max(0, page), Math.min(Math.max(1, count), MAX_PAGE));
	}

	// ----- public -----

	public ReadableStoreReviewList storeReviews(MerchantStore store, Integer rating, int page, int count) {
		requireOn();
		if (rating != null && (rating < 1 || rating > 5)) {
			rating = null;
		}
		Page<StoreReview> found = reviews.storeReviews(store, ReviewStatus.PUBLISHED, rating, page(page, count));
		ReadableStoreReviewList list = new ReadableStoreReviewList();
		list.setSummary(summary(reviews.summary(store)));
		found.forEach(review -> list.getReviews().add(publicView(review)));
		list.setRecordsTotal(found.getTotalElements());
		list.setTotalPages(found.getTotalPages());
		return list;
	}

	private static ReadableReviewSummary summary(ReviewSummary summary) {
		ReadableReviewSummary readable = new ReadableReviewSummary();
		readable.setAverage(summary.average());
		readable.setCount(summary.count());
		readable.setStars(new ArrayList<>(Arrays.stream(summary.stars()).boxed().toList()));
		return readable;
	}

	private String firstName(Long customerId) {
		if (customerId == null) {
			return null;
		}
		Customer customer = customers.getById(customerId);
		return ReadablePublicReviewMapper.firstName(customer);
	}

	private static String day(Instant instant) {
		return instant == null ? null : DAY.format(instant);
	}

	ReadablePublicReview publicView(StoreReview review) {
		ReadablePublicReview view = new ReadablePublicReview();
		view.setId(review.getId());
		view.setRating(review.getRating());
		view.setText(review.getBody());
		view.setMonth(MONTH.format(review.getCreatedAt()));
		view.setFirstName(firstName(review.getCustomerId()));
		view.setVerified(true);
		view.setEdited(review.getEditedAt() != null);
		view.setReply(review.getReply());
		view.setRepliedAt(day(review.getRepliedAt()));
		return view;
	}

	/** The public view of a product review that has a delivered order behind it. */
	public ReadablePublicReview publicView(ProductReview review, ProductReviewDetail detail, Language language) {
		ReadablePublicReview view = new ReadablePublicReview();
		view.setId(review.getId());
		view.setRating(review.getReviewRating() == null ? null : (int) Math.round(review.getReviewRating()));
		view.setText(text(review, language));
		view.setMonth(MONTH.format(detail.getCreatedAt()));
		view.setFirstName(ReadablePublicReviewMapper.firstName(review.getCustomer()));
		view.setVerified(true);
		view.setEdited(detail.getEditedAt() != null);
		view.setReply(detail.getReply());
		view.setRepliedAt(day(detail.getRepliedAt()));
		return view;
	}

	private static String text(ProductReview review, Language language) {
		String chosen = null;
		for (ProductReviewDescription description : review.getDescriptions()) {
			if (chosen == null || (language != null && description.getLanguage() != null
					&& language.getId().equals(description.getLanguage().getId()))) {
				chosen = description.getDescription();
			}
		}
		return chosen == null || chosen.isBlank() ? null : chosen;
	}

	/** A product's published reviews from delivered orders, newest first (§9.3: old ones are not shown). */
	public List<ReadablePublicReview> productReviews(Product product, Language language) {
		List<ProductReview> all = productReviews.getByProduct(product);
		Map<Long, ProductReviewDetail> details = reviews.details(all.stream().map(ProductReview::getId).toList());
		List<ReadablePublicReview> result = new ArrayList<>();
		all.stream()
				.filter(review -> details.containsKey(review.getId())
						&& details.get(review.getId()).getStatus() == ReviewStatus.PUBLISHED)
				.sorted((a, b) -> details.get(b.getId()).getCreatedAt().compareTo(details.get(a.getId()).getCreatedAt()))
				.forEach(review -> result.add(publicView(review, details.get(review.getId()), language)));
		return result;
	}

	// ----- the customer -----

	public ReadablePublicReview writeStoreReview(MerchantStore store, Customer customer, Long orderId,
			PersistableStoreReview body) {
		requireOn();
		return publicView(reviews.writeStoreReview(store, customer.getId(), orderId, body.getRating(), body.getBody()));
	}

	public ReadablePublicReview editStoreReview(MerchantStore store, Customer customer, Long orderId,
			PersistableStoreReview body) {
		requireOn();
		return publicView(reviews.editStoreReview(store, customer.getId(), orderId, body.getRating(), body.getBody()));
	}

	public void deleteStoreReview(MerchantStore store, Customer customer, Long orderId) {
		requireOn();
		reviews.deleteStoreReview(store, customer.getId(), orderId);
	}

	public ReadablePublicReview writeProductReview(MerchantStore store, Language language, Customer customer,
			Long productId, PersistableCustomerProductReview body) throws ServiceException {
		requireOn();
		Product product = productId == null ? null : products.getById(productId);
		if (product == null || product.getMerchantStore() == null
				|| !store.getId().equals(product.getMerchantStore().getId())) {
			throw new ReviewRefusedException(StorefrontRuleException.Reason.NOT_FOUND, "PRODUCT_NOT_FOUND", "Product not found.");
		}
		ProductReview review = reviews.writeProductReview(store, language, customer.getId(), product, body.getOrderId(),
				body.getRating(), body.getDescription());
		ProductReview stored = productReviews.getById(review.getId());
		return publicView(stored, reviews.details(List.of(stored.getId())).get(stored.getId()), language);
	}

	public ReadablePublicReview editProductReview(MerchantStore store, Language language, Customer customer,
			Long productId, Long reviewId, PersistableCustomerProductReview body) throws ServiceException {
		requireOn();
		ProductReview review = reviews.editProductReview(store, language, customer.getId(), productId, reviewId,
				body.getRating(), body.getDescription());
		return publicView(review, reviews.details(List.of(review.getId())).get(review.getId()), language);
	}

	public void deleteProductReview(MerchantStore store, Customer customer, Long productId, Long reviewId)
			throws ServiceException {
		requireOn();
		reviews.deleteProductReview(store, customer.getId(), productId, reviewId);
	}

	public void report(MerchantStore store, String kind, Long id, Customer customer, Long userId, String reason)
			throws ServiceException {
		requireOn();
		reviews.report(store, Kind.of(kind), id, customer == null ? null : customer.getId(), userId, reason);
	}

	/** What this order lets its customer review (added to the order page; null while reviews are off). */
	public ReadableOrderReview orderReview(MerchantStore store, Order order, Language language) throws ServiceException {
		if (!features.reviews() || order == null || order.getCustomerId() == null) {
			return null;
		}
		boolean delivered = order.getStatus() == OrderStatus.DELIVERED;
		ReadableOrderReview view = new ReadableOrderReview();
		Optional<StoreReview> existing = reviews.storeReviewOf(order.getId());
		existing.ifPresent(review -> {
			view.setExisting(publicView(review));
			view.setEditable(review.getCreatedAt().plus(StoreReviewService.EDIT_WINDOW).isAfter(Instant.now()));
		});
		view.setCanReview(delivered && existing.isEmpty());
		if (!delivered) {
			return view;
		}
		for (Product product : reviews.reviewableProducts(store, order).values()) {
			ReadableOrderProductReview line = new ReadableOrderProductReview();
			line.setProductId(product.getId());
			line.setSku(product.getSku());
			line.setName(product.getProductDescription() == null ? product.getSku() : product.getProductDescription().getName());
			ProductReview mine = productReviews.getByProductAndCustomer(product.getId(), order.getCustomerId());
			if (mine != null) {
				ProductReviewDetail detail = reviews.details(List.of(mine.getId())).get(mine.getId());
				if (detail != null) {
					line.setReview(publicView(mine, detail, language));
				}
			}
			line.setCanReview(mine == null);
			view.getProducts().add(line);
		}
		return view;
	}

	// ----- the pharmacy's staff -----

	public ReadableStaffReviewList staffList(MerchantStore store, String kind, String status, int page, int count,
			Language language) throws ServiceException {
		requireOn();
		ReviewStatus wanted = status(status);
		ReadableStaffReviewList list = new ReadableStaffReviewList();
		if (Kind.of(kind == null ? "store" : kind) == Kind.STORE) {
			Page<StoreReview> found = reviews.storeReviews(store, wanted, null, page(page, count));
			found.forEach(review -> list.getReviews().add(staffView(review, store)));
			list.setRecordsTotal(found.getTotalElements());
			list.setTotalPages(found.getTotalPages());
		} else {
			Page<ProductReviewDetail> found = reviews.productReviewDetails(store, wanted, page(page, count));
			for (ProductReviewDetail detail : found) {
				list.getReviews().add(staffView(detail, language));
			}
			list.setRecordsTotal(found.getTotalElements());
			list.setTotalPages(found.getTotalPages());
		}
		return list;
	}

	public void reply(MerchantStore store, String kind, Long id, String reply) {
		requireOn();
		reviews.reply(store, Kind.of(kind), id, reply);
	}

	// ----- Lylac-One -----

	public ReadableStaffReviewList platformList(String kind, String status, int page, int count, Language language)
			throws ServiceException {
		requireOn();
		ReviewStatus wanted = status(status == null ? "REPORTED" : status);
		if (wanted == null) {
			wanted = ReviewStatus.REPORTED;
		}
		ReadableStaffReviewList list = new ReadableStaffReviewList();
		if (Kind.of(kind == null ? "store" : kind) == Kind.STORE) {
			Page<StoreReview> found = reviews.storeReviewsWithStatus(wanted, page(page, count));
			for (StoreReview review : found) {
				list.getReviews().add(staffView(review, stores.getById(review.getMerchantId())));
			}
			list.setRecordsTotal(found.getTotalElements());
			list.setTotalPages(found.getTotalPages());
		} else {
			Page<ProductReviewDetail> found = reviews.productReviewsWithStatus(wanted, page(page, count));
			for (ProductReviewDetail detail : found) {
				list.getReviews().add(staffView(detail, language));
			}
			list.setRecordsTotal(found.getTotalElements());
			list.setTotalPages(found.getTotalPages());
		}
		return list;
	}

	public void decide(String kind, Long id, String status, String reason, String decidedBy) throws ServiceException {
		requireOn();
		ReviewStatus decided = status(status);
		if (decided == null) {
			throw new ReviewRefusedException(StorefrontRuleException.Reason.INVALID, "REVIEW_STATUS", "Choose published or hidden.");
		}
		reviews.decide(Kind.of(kind), id, decided, reason, decidedBy);
	}

	private static ReviewStatus status(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		try {
			return ReviewStatus.valueOf(value.trim().toUpperCase());
		} catch (IllegalArgumentException e) {
			throw new ReviewRefusedException(StorefrontRuleException.Reason.INVALID, "REVIEW_STATUS", "Unknown review status.");
		}
	}

	private ReadableStaffReview staffView(StoreReview review, MerchantStore store) {
		ReadableStaffReview view = new ReadableStaffReview();
		view.setId(review.getId());
		view.setKind("store");
		view.setRating(review.getRating());
		view.setText(review.getBody());
		view.setFirstName(firstName(review.getCustomerId()));
		view.setOrderId(review.getOrderId());
		view.setStatus(review.getStatus().name());
		view.setReply(review.getReply());
		view.setRepliedAt(day(review.getRepliedAt()));
		view.setCreatedAt(day(review.getCreatedAt()));
		view.setEdited(review.getEditedAt() != null);
		view.setReports(reviews.reportCount(Kind.STORE, review.getId()));
		view.setStoreCode(store == null ? null : store.getCode());
		return view;
	}

	private ReadableStaffReview staffView(ProductReviewDetail detail, Language language) {
		ProductReview review = productReviews.getById(detail.getReviewId());
		ReadableStaffReview view = new ReadableStaffReview();
		view.setId(detail.getReviewId());
		view.setKind("product");
		view.setRating(review.getReviewRating() == null ? null : (int) Math.round(review.getReviewRating()));
		view.setText(text(review, language));
		view.setFirstName(ReadablePublicReviewMapper.firstName(review.getCustomer()));
		view.setOrderId(detail.getOrderId());
		Product product = review.getProduct();
		view.setProductName(product.getProductDescription() == null ? product.getSku() : product.getProductDescription().getName());
		view.setStatus(detail.getStatus().name());
		view.setReply(detail.getReply());
		view.setRepliedAt(day(detail.getRepliedAt()));
		view.setCreatedAt(day(detail.getCreatedAt()));
		view.setEdited(detail.getEditedAt() != null);
		view.setReports(reviews.reportCount(Kind.PRODUCT, detail.getReviewId()));
		view.setStoreCode(product.getMerchantStore() == null ? null : product.getMerchantStore().getCode());
		return view;
	}

}
