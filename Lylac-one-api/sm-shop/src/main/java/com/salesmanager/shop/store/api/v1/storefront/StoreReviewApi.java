package com.salesmanager.shop.store.api.v1.storefront;

import java.security.Principal;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.business.services.user.UserService;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.core.model.user.User;
import com.salesmanager.shop.model.catalog.product.ReadablePublicReview;
import com.salesmanager.shop.model.storefront.review.PersistableStoreReview;
import com.salesmanager.shop.model.storefront.review.ReadableStaffReviewList;
import com.salesmanager.shop.model.storefront.review.ReadableStoreReviewList;
import com.salesmanager.shop.model.storefront.review.ReviewDecisionRequest;
import com.salesmanager.shop.model.storefront.review.ReviewReplyRequest;
import com.salesmanager.shop.model.storefront.review.ReviewReportRequest;
import com.salesmanager.shop.store.api.exception.UnauthorizedException;
import com.salesmanager.shop.store.facade.storefront.StoreReviewFacade;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Pharmacy reviews, reports, replies and moderation (storefront plan R4, §11.3; ADR 0046). Every
 * route answers 404 while the reviews switch is off (ADR 0044). Product reviews keep their own
 * routes in {@code ProductReviewApi}.
 */
@RestController
@RequestMapping("/api/v1")
public class StoreReviewApi {

	private final StoreReviewFacade reviews;
	private final CustomerService customers;
	private final UserService users;

	public StoreReviewApi(StoreReviewFacade reviews, CustomerService customers, UserService users) {
		this.reviews = reviews;
		this.customers = customers;
		this.users = users;
	}

	private Customer customer(HttpServletRequest request) {
		Principal principal = request.getUserPrincipal();
		Customer customer = principal == null ? null : customers.getByNick(principal.getName());
		if (customer == null) {
			throw new UnauthorizedException("Sign in to continue.");
		}
		return customer;
	}

	private User user(HttpServletRequest request) throws ServiceException {
		Principal principal = request.getUserPrincipal();
		User user = principal == null ? null : users.getByUserName(principal.getName());
		if (user == null) {
			throw new UnauthorizedException("Sign in to continue.");
		}
		return user;
	}

	// ----- public -----

	@GetMapping("/store/reviews")
	@Operation(summary = "The pharmacy's published reviews and rating")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")) })
	public ReadableStoreReviewList storeReviews(@RequestParam(required = false) Integer rating,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int count,
			@Parameter(hidden = true) MerchantStore merchantStore) {
		return reviews.storeReviews(merchantStore, rating, page, count);
	}

	// ----- the customer -----

	@PostMapping("/auth/orders/{id}/review")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Review the pharmacy for one of your delivered orders")
	public ReadablePublicReview writeStoreReview(@PathVariable Long id, @RequestBody PersistableStoreReview body,
			@Parameter(hidden = true) MerchantStore merchantStore, HttpServletRequest request) {
		reviews.requireOn();
		return reviews.writeStoreReview(merchantStore, customer(request), id, body);
	}

	@PutMapping("/auth/orders/{id}/review")
	@Operation(summary = "Change your review of the pharmacy, within 30 days")
	public ReadablePublicReview editStoreReview(@PathVariable Long id, @RequestBody PersistableStoreReview body,
			@Parameter(hidden = true) MerchantStore merchantStore, HttpServletRequest request) {
		reviews.requireOn();
		return reviews.editStoreReview(merchantStore, customer(request), id, body);
	}

	@DeleteMapping("/auth/orders/{id}/review")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Delete your review of the pharmacy")
	public void deleteStoreReview(@PathVariable Long id, @Parameter(hidden = true) MerchantStore merchantStore,
			HttpServletRequest request) {
		reviews.requireOn();
		reviews.deleteStoreReview(merchantStore, customer(request), id);
	}

	@PostMapping("/auth/reviews/{kind}/{id}/report")
	@ResponseStatus(HttpStatus.ACCEPTED)
	@Operation(summary = "Report a review (kind is store or product)")
	public void reportAsCustomer(@PathVariable String kind, @PathVariable Long id, @RequestBody ReviewReportRequest body,
			@Parameter(hidden = true) MerchantStore merchantStore, HttpServletRequest request) throws ServiceException {
		reviews.requireOn();
		reviews.report(merchantStore, kind, id, customer(request), null, body.getReason());
	}

	// ----- the pharmacy's staff (ADMIN_STORE) -----

	@GetMapping("/private/reviews")
	@Operation(summary = "The pharmacy's reviews, for its staff")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")) })
	public ReadableStaffReviewList staffReviews(@RequestParam(defaultValue = "store") String kind,
			@RequestParam(required = false) String status, @RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int count, @Parameter(hidden = true) MerchantStore merchantStore,
			@Parameter(hidden = true) Language language) throws ServiceException {
		return reviews.staffList(merchantStore, kind, status, page, count, language);
	}

	@PutMapping("/private/reviews/{kind}/{id}/reply")
	@Operation(summary = "Reply to a review, or change the reply")
	public void reply(@PathVariable String kind, @PathVariable Long id, @RequestBody ReviewReplyRequest body,
			@Parameter(hidden = true) MerchantStore merchantStore) {
		reviews.reply(merchantStore, kind, id, body.getReply());
	}

	@PostMapping("/private/reviews/{kind}/{id}/report")
	@ResponseStatus(HttpStatus.ACCEPTED)
	@Operation(summary = "Report a review to Lylac-One")
	public void reportAsStaff(@PathVariable String kind, @PathVariable Long id, @RequestBody ReviewReportRequest body,
			@Parameter(hidden = true) MerchantStore merchantStore, HttpServletRequest request) throws ServiceException {
		reviews.requireOn();
		reviews.report(merchantStore, kind, id, null, user(request).getId(), body.getReason());
	}

	// ----- Lylac-One (SUPERADMIN) -----

	@GetMapping("/private/platform/reviews")
	@Operation(summary = "Reviews waiting for Lylac-One's decision, or with another status")
	public ReadableStaffReviewList platformReviews(@RequestParam(defaultValue = "store") String kind,
			@RequestParam(required = false) String status, @RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int count, @Parameter(hidden = true) Language language)
			throws ServiceException {
		return reviews.platformList(kind, status, page, count, language);
	}

	@PutMapping("/private/platform/reviews/{kind}/{id}/status")
	@Operation(summary = "Publish or hide a review, with a reason; the rating is worked out again")
	public void decide(@PathVariable String kind, @PathVariable Long id, @RequestBody ReviewDecisionRequest body,
			HttpServletRequest request) throws ServiceException {
		reviews.requireOn();
		reviews.decide(kind, id, body.getStatus(), body.getReason(), user(request).getAdminName());
	}
}
