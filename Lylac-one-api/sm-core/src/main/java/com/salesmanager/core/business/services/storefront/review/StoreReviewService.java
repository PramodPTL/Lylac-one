package com.salesmanager.core.business.services.storefront.review;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.salesmanager.core.business.exception.ReviewRefusedException;
import com.salesmanager.core.business.exception.StorefrontRuleException.Reason;
import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.repositories.storefront.review.ProductReviewDetailRepository;
import com.salesmanager.core.business.repositories.storefront.review.ReviewModerationRepository;
import com.salesmanager.core.business.repositories.storefront.review.ReviewReportRepository;
import com.salesmanager.core.business.repositories.storefront.review.StoreReviewRepository;
import com.salesmanager.core.business.services.catalog.product.ProductService;
import com.salesmanager.core.business.services.catalog.product.review.ProductReviewService;
import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.business.services.order.OrderService;
import com.salesmanager.core.business.services.storefront.PromotionGuard;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.review.ProductReview;
import com.salesmanager.core.model.catalog.product.review.ProductReviewDescription;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.order.orderproduct.OrderProduct;
import com.salesmanager.core.model.order.orderstatus.OrderStatus;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.core.model.storefront.review.ProductReviewDetail;
import com.salesmanager.core.model.storefront.review.ReviewModeration;
import com.salesmanager.core.model.storefront.review.ReviewReport;
import com.salesmanager.core.model.storefront.review.ReviewStatus;
import com.salesmanager.core.model.storefront.review.StoreReview;

/**
 * Reviews from delivered orders (storefront plan R4, §9.3; ADR 0046). A customer reviews the
 * pharmacy once per delivered order and each non-prescription product of it once; edits for 30
 * days; deletes at any time. Reviews show at once (S5); three customer reports hide one until
 * Lylac-One decides; the pharmacy replies and reports but never deletes. Averages are worked out
 * from the published rows after every change.
 */
@Service
public class StoreReviewService {

	public static final Duration EDIT_WINDOW = Duration.ofDays(30);
	public static final int WRITES_PER_DAY = 10;
	public static final int REPORTS_TO_HIDE = 3;

	private final StoreReviewRepository storeReviews;
	private final ProductReviewDetailRepository details;
	private final ReviewReportRepository reports;
	private final ReviewModerationRepository moderation;
	private final ProductReviewService productReviews;
	private final ProductService products;
	private final CustomerService customers;
	private final OrderService orders;
	private final PromotionGuard guard;

	public StoreReviewService(StoreReviewRepository storeReviews, ProductReviewDetailRepository details,
			ReviewReportRepository reports, ReviewModerationRepository moderation, ProductReviewService productReviews,
			ProductService products, CustomerService customers, OrderService orders, PromotionGuard guard) {
		this.storeReviews = storeReviews;
		this.details = details;
		this.reports = reports;
		this.moderation = moderation;
		this.productReviews = productReviews;
		this.products = products;
		this.customers = customers;
		this.orders = orders;
		this.guard = guard;
	}

	// ----- the customer's order -----

	/** The customer's own order at this store, else "not found", whatever the order's real owner. */
	@Transactional(readOnly = true)
	public Order ownOrder(MerchantStore store, Long customerId, Long orderId) {
		Order order = orderId == null ? null : orders.getOrder(orderId, store);
		if (order == null || customerId == null || !customerId.equals(order.getCustomerId())
				|| order.getMerchant() == null || !store.getId().equals(order.getMerchant().getId())) {
			throw new ReviewRefusedException(Reason.NOT_FOUND, "ORDER_NOT_FOUND", "Order not found.");
		}
		return order;
	}

	private static void delivered(Order order) {
		if (order.getStatus() != OrderStatus.DELIVERED) {
			throw new ReviewRefusedException(Reason.CONFLICT, "REVIEW_NOT_DELIVERED",
					"You can review an order once it has been delivered.");
		}
	}

	private void withinDailyLimit(Long customerId) {
		Instant since = Instant.now().minus(Duration.ofDays(1));
		long writes = storeReviews.writesSince(customerId, since) + details.writesSince(customerId, since);
		if (writes >= WRITES_PER_DAY) {
			throw new ReviewRefusedException(Reason.TOO_MANY, "REVIEW_DAILY_LIMIT",
					"You have written " + WRITES_PER_DAY + " reviews today. Please try again tomorrow.");
		}
	}

	private static void rating(Integer rating) {
		if (rating == null || rating < 1 || rating > 5) {
			throw new ReviewRefusedException(Reason.INVALID, "REVIEW_RATING", "Choose from 1 to 5 stars.");
		}
	}

	private static void editable(Instant createdAt) {
		if (createdAt.plus(EDIT_WINDOW).isBefore(Instant.now())) {
			throw new ReviewRefusedException(Reason.CONFLICT, "REVIEW_EDIT_CLOSED",
					"A review can be changed for 30 days after it was written. You can still delete it.");
		}
	}

	// ----- pharmacy reviews -----

	@Transactional
	public StoreReview writeStoreReview(MerchantStore store, Long customerId, Long orderId, Integer stars, String body) {
		Order order = ownOrder(store, customerId, orderId);
		delivered(order);
		rating(stars);
		String text = ReviewText.review(body);
		if (storeReviews.findByOrderId(order.getId()).isPresent()) {
			throw new ReviewRefusedException(Reason.CONFLICT, "REVIEW_EXISTS", "You have already reviewed this order.");
		}
		withinDailyLimit(customerId);
		StoreReview review = new StoreReview();
		review.setMerchantId(store.getId());
		review.setCustomerId(customerId);
		review.setOrderId(order.getId());
		review.setRating(stars);
		review.setBody(text);
		review.setCreatedAt(Instant.now());
		try {
			return storeReviews.saveAndFlush(review);
		} catch (DataIntegrityViolationException raced) {
			throw new ReviewRefusedException(Reason.CONFLICT, "REVIEW_EXISTS", "You have already reviewed this order.");
		}
	}

	private StoreReview ownStoreReview(MerchantStore store, Long customerId, Long orderId) {
		Order order = ownOrder(store, customerId, orderId);
		return storeReviews.findByOrderId(order.getId())
				.filter(r -> customerId.equals(r.getCustomerId()))
				.orElseThrow(() -> new ReviewRefusedException(Reason.NOT_FOUND, "REVIEW_NOT_FOUND", "Review not found."));
	}

	@Transactional
	public StoreReview editStoreReview(MerchantStore store, Long customerId, Long orderId, Integer stars, String body) {
		StoreReview review = ownStoreReview(store, customerId, orderId);
		editable(review.getCreatedAt());
		rating(stars);
		String text = ReviewText.review(body);
		withinDailyLimit(customerId);
		review.setRating(stars);
		review.setBody(text);
		review.setEditedAt(Instant.now());
		return storeReviews.save(review);
	}

	@Transactional
	public void deleteStoreReview(MerchantStore store, Long customerId, Long orderId) {
		StoreReview review = ownStoreReview(store, customerId, orderId);
		reports.deleteByStoreReviewId(review.getId());
		storeReviews.delete(review);
	}

	@Transactional(readOnly = true)
	public Optional<StoreReview> storeReviewOf(Long orderId) {
		return storeReviews.findByOrderId(orderId);
	}

	@Transactional(readOnly = true)
	public ReviewSummary summary(MerchantStore store) {
		return ReviewSummary.of(storeReviews.findByMerchantIdAndStatusOrderByCreatedAtDesc(store.getId(),
				ReviewStatus.PUBLISHED));
	}

	// ----- product reviews -----

	/** The order lines a review may be written for: products of this store the guard allows. */
	@Transactional(readOnly = true)
	public Map<String, Product> reviewableProducts(MerchantStore store, Order order) throws ServiceException {
		Map<String, Product> bySku = new java.util.LinkedHashMap<>();
		for (OrderProduct line : order.getOrderProducts()) {
			if (line.getSku() == null || bySku.containsKey(line.getSku())) {
				continue;
			}
			Product product = products.getBySku(line.getSku(), store, store.getDefaultLanguage());
			if (product != null) {
				bySku.put(line.getSku(), product);
			}
		}
		Set<Long> allowed = guard.promotable(bySku.values().stream().map(Product::getId).toList());
		bySku.values().removeIf(product -> !allowed.contains(product.getId()));
		return bySku;
	}

	private static boolean holds(Order order, Product product) {
		return order.getOrderProducts().stream().anyMatch(line -> Objects.equals(line.getSku(), product.getSku()));
	}

	@Transactional
	public ProductReview writeProductReview(MerchantStore store, Language language, Long customerId, Product product,
			Long orderId, Integer stars, String body) throws ServiceException {
		Order order = ownOrder(store, customerId, orderId);
		delivered(order);
		if (!holds(order, product)) {
			throw new ReviewRefusedException(Reason.INVALID, "REVIEW_NOT_IN_ORDER", "This product is not in that order.");
		}
		if (!guard.promotable(List.of(product.getId())).contains(product.getId())) {
			throw new ReviewRefusedException(Reason.INVALID, "REVIEW_PRESCRIPTION",
					"Prescription and scheduled medicines are not reviewed, because a review would show what someone is treated for.");
		}
		rating(stars);
		String text = ReviewText.review(body);
		if (productReviews.getByProductAndCustomer(product.getId(), customerId) != null) {
			throw new ReviewRefusedException(Reason.CONFLICT, "REVIEW_EXISTS", "You have already reviewed this product.");
		}
		withinDailyLimit(customerId);
		Customer customer = customers.getById(customerId);
		ProductReview review = new ProductReview();
		review.setCustomer(customer);
		review.setProduct(product);
		review.setReviewRating(stars.doubleValue());
		review.setReviewDate(new Date());
		review.setStatus(1);
		ProductReviewDescription description = new ProductReviewDescription();
		description.setDescription(text == null ? "" : text);
		description.setLanguage(language);
		description.setName("-");
		description.setProductReview(review);
		review.getDescriptions().add(description);
		productReviews.create(review);

		ProductReviewDetail detail = new ProductReviewDetail();
		detail.setReviewId(review.getId());
		detail.setOrderId(order.getId());
		detail.setMerchantId(store.getId());
		detail.setCreatedAt(Instant.now());
		details.save(detail);
		productReviews.recalculate(product.getId());
		return review;
	}

	/** The customer's own review of a product of this store, with its detail row. */
	@Transactional(readOnly = true)
	public ProductReview ownProductReview(MerchantStore store, Long customerId, Long productId, Long reviewId) {
		ProductReview review = reviewId == null ? null : productReviews.getById(reviewId);
		if (review == null || review.getProduct() == null || !review.getProduct().getId().equals(productId)
				|| review.getCustomer() == null || !review.getCustomer().getId().equals(customerId)
				|| review.getProduct().getMerchantStore() == null
				|| !store.getId().equals(review.getProduct().getMerchantStore().getId())) {
			throw new ReviewRefusedException(Reason.NOT_FOUND, "REVIEW_NOT_FOUND", "Review not found.");
		}
		return review;
	}

	@Transactional
	public ProductReview editProductReview(MerchantStore store, Language language, Long customerId, Long productId,
			Long reviewId, Integer stars, String body) throws ServiceException {
		ProductReview review = ownProductReview(store, customerId, productId, reviewId);
		ProductReviewDetail detail = details.findById(review.getId())
				.orElseThrow(() -> new ReviewRefusedException(Reason.NOT_FOUND, "REVIEW_NOT_FOUND", "Review not found."));
		editable(detail.getCreatedAt());
		rating(stars);
		String text = ReviewText.review(body);
		withinDailyLimit(customerId);
		ProductReview change = new ProductReview();
		change.setId(review.getId());
		change.setReviewRating(stars.doubleValue());
		change.setReviewDate(review.getReviewDate());
		ProductReviewDescription description = new ProductReviewDescription();
		description.setDescription(text == null ? "" : text);
		description.setLanguage(language);
		description.setName("-");
		change.getDescriptions().add(description);
		productReviews.update(change);
		detail.setEditedAt(Instant.now());
		details.save(detail);
		productReviews.recalculate(productId);
		return productReviews.getById(review.getId());
	}

	@Transactional
	public void deleteProductReview(MerchantStore store, Long customerId, Long productId, Long reviewId)
			throws ServiceException {
		ProductReview review = ownProductReview(store, customerId, productId, reviewId);
		reports.deleteByProductReviewId(review.getId());
		details.findById(review.getId()).ifPresent(details::delete);
		details.flush();
		productReviews.delete(review);
	}

	@Transactional(readOnly = true)
	public Map<Long, ProductReviewDetail> details(List<Long> reviewIds) {
		if (reviewIds.isEmpty()) {
			return Map.of();
		}
		return details.findByReviewIdIn(reviewIds).stream()
				.collect(Collectors.toMap(ProductReviewDetail::getReviewId, Function.identity()));
	}

	@Transactional(readOnly = true)
	public List<ProductReviewDetail> productReviewsOfOrder(Long orderId) {
		return details.findByOrderId(orderId);
	}

	// ----- reports, replies and moderation -----

	public enum Kind {
		STORE, PRODUCT;

		public static Kind of(String value) {
			if ("store".equalsIgnoreCase(value)) {
				return STORE;
			}
			if ("product".equalsIgnoreCase(value)) {
				return PRODUCT;
			}
			throw new ReviewRefusedException(Reason.NOT_FOUND, "REVIEW_NOT_FOUND", "Review not found.");
		}
	}

	private StoreReview storeReviewIn(MerchantStore store, Long id) {
		return storeReviews.findByIdAndMerchantId(id, store.getId())
				.orElseThrow(() -> new ReviewRefusedException(Reason.NOT_FOUND, "REVIEW_NOT_FOUND", "Review not found."));
	}

	private ProductReviewDetail productReviewIn(MerchantStore store, Long id) {
		return details.findById(id).filter(d -> store.getId().equals(d.getMerchantId()))
				.orElseThrow(() -> new ReviewRefusedException(Reason.NOT_FOUND, "REVIEW_NOT_FOUND", "Review not found."));
	}

	/**
	 * A report. A customer's counts toward hiding the review (three hide it until Lylac-One decides);
	 * the pharmacy's alone never hides it. A second report from the same person is accepted quietly.
	 */
	@Transactional
	public void report(MerchantStore store, Kind kind, Long id, Long customerId, Long userId, String reasonText)
			throws ServiceException {
		String reason = ReviewText.reason(reasonText);
		ReviewReport report = new ReviewReport();
		report.setReason(reason);
		report.setReporterCustomerId(customerId);
		report.setReporterUserId(customerId == null ? userId : null);
		report.setCreatedAt(Instant.now());
		if (kind == Kind.STORE) {
			StoreReview review = storeReviewIn(store, id);
			boolean repeat = customerId != null ? reports.existsByStoreReviewIdAndReporterCustomerId(id, customerId)
					: reports.existsByStoreReviewIdAndReporterUserId(id, userId);
			if (repeat) {
				return;
			}
			report.setStoreReviewId(id);
			reports.saveAndFlush(report);
			if (review.getStatus() == ReviewStatus.PUBLISHED && reports.customerReportsOfStoreReview(id) >= REPORTS_TO_HIDE) {
				review.setStatus(ReviewStatus.REPORTED);
				storeReviews.save(review);
			}
			return;
		}
		ProductReviewDetail detail = productReviewIn(store, id);
		boolean repeat = customerId != null ? reports.existsByProductReviewIdAndReporterCustomerId(id, customerId)
				: reports.existsByProductReviewIdAndReporterUserId(id, userId);
		if (repeat) {
			return;
		}
		report.setProductReviewId(id);
		reports.saveAndFlush(report);
		if (detail.getStatus() == ReviewStatus.PUBLISHED && reports.customerReportsOfProductReview(id) >= REPORTS_TO_HIDE) {
			detail.setStatus(ReviewStatus.REPORTED);
			details.saveAndFlush(detail);
			productReviews.recalculate(productIdOf(id));
		}
	}

	private Long productIdOf(Long productReviewId) {
		ProductReview review = productReviews.getById(productReviewId);
		return review.getProduct().getId();
	}

	/** The pharmacy's one reply, which it may change later. */
	@Transactional
	public void reply(MerchantStore store, Kind kind, Long id, String text) {
		String reply = ReviewText.reply(text);
		Instant now = Instant.now();
		if (kind == Kind.STORE) {
			StoreReview review = storeReviewIn(store, id);
			review.setReply(reply);
			review.setRepliedAt(now);
			storeReviews.save(review);
		} else {
			ProductReviewDetail detail = productReviewIn(store, id);
			detail.setReply(reply);
			detail.setRepliedAt(now);
			details.save(detail);
		}
	}

	/** Lylac-One's decision, PUBLISHED or HIDDEN, with a reason, logged; the average follows. */
	@Transactional
	public void decide(Kind kind, Long id, ReviewStatus status, String reasonText, String decidedBy)
			throws ServiceException {
		if (status != ReviewStatus.PUBLISHED && status != ReviewStatus.HIDDEN) {
			throw new ReviewRefusedException(Reason.INVALID, "REVIEW_STATUS", "Choose published or hidden.");
		}
		String reason = ReviewText.reason(reasonText);
		if (kind == Kind.STORE) {
			StoreReview review = storeReviews.findById(id)
					.orElseThrow(() -> new ReviewRefusedException(Reason.NOT_FOUND, "REVIEW_NOT_FOUND", "Review not found."));
			review.setStatus(status);
			storeReviews.save(review);
		} else {
			ProductReviewDetail detail = details.findById(id)
					.orElseThrow(() -> new ReviewRefusedException(Reason.NOT_FOUND, "REVIEW_NOT_FOUND", "Review not found."));
			detail.setStatus(status);
			details.saveAndFlush(detail);
			productReviews.recalculate(productIdOf(id));
		}
		ReviewModeration entry = new ReviewModeration();
		entry.setKind(kind == Kind.STORE ? ReviewModeration.Kind.STORE : ReviewModeration.Kind.PRODUCT);
		entry.setReviewId(id);
		entry.setStatus(status);
		entry.setReason(reason);
		entry.setDecidedBy(decidedBy);
		entry.setCreatedAt(Instant.now());
		moderation.save(entry);
	}

	@Transactional(readOnly = true)
	public long reportCount(Kind kind, Long id) {
		return kind == Kind.STORE ? reports.countByStoreReviewId(id) : reports.countByProductReviewId(id);
	}

	@Transactional(readOnly = true)
	public org.springframework.data.domain.Page<StoreReview> storeReviews(MerchantStore store, ReviewStatus status,
			Integer rating, org.springframework.data.domain.Pageable page) {
		if (status == null) {
			return storeReviews.findByMerchantIdOrderByCreatedAtDesc(store.getId(), page);
		}
		if (rating != null) {
			return storeReviews.findByMerchantIdAndStatusAndRatingOrderByCreatedAtDesc(store.getId(), status, rating, page);
		}
		return storeReviews.findByMerchantIdAndStatusOrderByCreatedAtDesc(store.getId(), status, page);
	}

	@Transactional(readOnly = true)
	public org.springframework.data.domain.Page<ProductReviewDetail> productReviewDetails(MerchantStore store,
			ReviewStatus status, org.springframework.data.domain.Pageable page) {
		return status == null ? details.findByMerchantIdOrderByCreatedAtDesc(store.getId(), page)
				: details.findByMerchantIdAndStatusOrderByCreatedAtDesc(store.getId(), status, page);
	}

	@Transactional(readOnly = true)
	public org.springframework.data.domain.Page<StoreReview> storeReviewsWithStatus(ReviewStatus status,
			org.springframework.data.domain.Pageable page) {
		return storeReviews.findByStatusOrderByCreatedAtDesc(status, page);
	}

	@Transactional(readOnly = true)
	public org.springframework.data.domain.Page<ProductReviewDetail> productReviewsWithStatus(ReviewStatus status,
			org.springframework.data.domain.Pageable page) {
		return details.findByStatusOrderByCreatedAtDesc(status, page);
	}

	// ----- account deletion -----

	/**
	 * Removes everything a customer wrote: pharmacy and product reviews and reports (decision S6 (b)).
	 * The product averages are worked out again.
	 */
	@Transactional
	public void deleteForCustomer(Customer customer) throws ServiceException {
		Long customerId = customer.getId();
		reports.deleteByReporterCustomerId(customerId);
		for (StoreReview review : storeReviews.findAll().stream()
				.filter(r -> customerId.equals(r.getCustomerId())).toList()) {
			reports.deleteByStoreReviewId(review.getId());
		}
		storeReviews.deleteByCustomerId(customerId);
		List<ProductReview> written = productReviews.getByCustomer(customer);
		Set<Long> affected = new HashSet<>();
		List<Long> ids = new ArrayList<>();
		for (ProductReview review : written) {
			ids.add(review.getId());
			affected.add(review.getProduct().getId());
		}
		for (Long id : ids) {
			reports.deleteByProductReviewId(id);
		}
		details.deleteAllById(ids);
		details.flush();
		for (ProductReview review : written) {
			productReviews.delete(review);
		}
	}
}
