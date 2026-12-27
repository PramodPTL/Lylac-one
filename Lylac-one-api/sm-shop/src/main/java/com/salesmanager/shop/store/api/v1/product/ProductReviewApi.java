package com.salesmanager.shop.store.api.v1.product;

import org.springframework.web.bind.annotation.RequestParam;
import com.salesmanager.shop.store.api.ListParams;
import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.shop.model.storefront.review.PersistableCustomerProductReview;
import com.salesmanager.shop.store.api.exception.UnauthorizedException;
import com.salesmanager.shop.store.facade.storefront.StoreReviewFacade;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import java.util.Date;
import java.util.List;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;

import com.salesmanager.core.business.services.catalog.product.ProductService;
import com.salesmanager.core.business.services.catalog.product.review.ProductReviewService;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.review.ProductReview;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.constants.Constants;
import com.salesmanager.shop.model.catalog.product.PersistableProductReview;
import com.salesmanager.shop.model.catalog.product.ReadablePublicReview;
import com.salesmanager.shop.store.api.exception.ConflictException;
import com.salesmanager.shop.store.api.exception.ForbiddenException;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;
import com.salesmanager.shop.store.api.exception.ServiceRuntimeException;
import com.salesmanager.shop.store.facade.product.ProductVisibility;
import com.salesmanager.shop.store.controller.product.facade.ProductCommonFacade;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;

@Controller
@RequestMapping("/api/v1")
public class ProductReviewApi {

  @Inject private ProductCommonFacade productCommonFacade;

  @Inject private ProductService productService;

  @Inject private ProductReviewService productReviewService;

  @Inject private StoreReviewFacade storeReviews;

  @Inject private CustomerService customerService;

  private static final Logger LOGGER = LoggerFactory.getLogger(ProductReviewApi.class);

  @RequestMapping(
      value = {"/private/products/{id}/reviews"},
      method = RequestMethod.POST)
  @ResponseStatus(HttpStatus.CREATED)
  @ResponseBody
  @Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
  public PersistableProductReview create(
      @PathVariable final Long id,
      @Valid @RequestBody PersistableProductReview review,
      @Parameter(hidden = true) MerchantStore merchantStore,
      @Parameter(hidden = true) Language language,
      HttpServletRequest request,
      HttpServletResponse response) {

    // With reviews on (storefront plan R4), reviews come from customers' delivered orders only: words
    // a pharmacy types are not a customer's (§8.9).
    if (reviewsOn()) {
      throw new ForbiddenException("Reviews are written by customers from their delivered orders");
    }

    // the reviewed product must belong to the request store
    if (!productInStore(productService.getById(id), merchantStore)) {
      throw new ResourceNotFoundException("Product id " + id + " does not exists");
    }

    // rating maximum 5
    if (review.getRating() > Constants.MAX_REVIEW_RATING_SCORE) {
      throw new ServiceRuntimeException("400", "Maximum rating score is " + Constants.MAX_REVIEW_RATING_SCORE);
    }

    // a new review: never an id from the body, which defaults to 0 and was treated as an edit
    review.setId(null);
    // the product is the one in the path, never the body's (P10)
    review.setProductId(id);
    ProductReview prodReview = productReviewService.getByProductAndCustomer(id, review.getCustomerId());
    if (prodReview != null) {
      throw new ConflictException("A review already exist for this customer and product");
    }

    try {
      productCommonFacade.saveOrUpdateReview(review, merchantStore, language);
      return review;
    } catch (Exception e) {
      LOGGER.error("Error while saving product review", e);
      throw new ServiceRuntimeException("Error while saving product review");
    }
  }

  @RequestMapping(value = "/product/{id}/reviews", method = RequestMethod.GET)
  @ResponseStatus(HttpStatus.OK)
  @ResponseBody
  @Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
  public List<ReadablePublicReview> getAll(
      @PathVariable final Long id,
      @RequestParam(value = "page", required = false) Integer page,
      @RequestParam(value = "count", required = false) Integer count,
      @Parameter(hidden = true) MerchantStore merchantStore,
      @Parameter(hidden = true) Language language,
      jakarta.servlet.http.HttpServletResponse response) {

    // only a product this store has published (storefront plan R0, P2); anything else is "not found"
    Product product = productService.retrieveById(id, merchantStore).orElse(null);
    if (!ProductVisibility.isPublishedIn(product, merchantStore, new Date())) {
      throw new ResourceNotFoundException("Product id " + id + " does not exists");
    }
    // with reviews on, only published reviews from delivered orders (R4); before that, R0's list
    List<ReadablePublicReview> all = reviewsOn() ? storeReviews.productReviews(product, language)
        : productCommonFacade.getPublicProductReviews(product, merchantStore, language);
    // Lylac-One (ADR 0050): with page or count, one page of them (count 1 to 50, default 10) and
    // the total in X-Total-Count; without either, every review as before.
    if (page == null && count == null) {
      return all;
    }
    return ListParams.slice(all, ListParams.page(page), Math.min(50, ListParams.count(count, null, 10)), response);
  }

  @RequestMapping(
      value = {"/private/products/{id}/reviews/{reviewId}"},
      method = RequestMethod.PUT)
  @ResponseStatus(HttpStatus.OK)
  @ResponseBody
  @Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
  public PersistableProductReview update(
      @PathVariable final Long id,
      @PathVariable final Long reviewId,
      @Valid @RequestBody PersistableProductReview review,
      @Parameter(hidden = true) MerchantStore merchantStore,
      @Parameter(hidden = true) Language language,
      HttpServletRequest request,
      HttpServletResponse response) {

    if (reviewsOn()) {
      // a pharmacy never changes a customer's words (storefront plan R4)
      throw new ForbiddenException("Reviews are changed only by the customers who wrote them");
    }

    try {
      review.setId(reviewId);
      ProductReview prodReview = productReviewService.getById(reviewId);
      if (prodReview == null) {
        response.sendError(404, "Product review with id " + reviewId + " does not exist");
        return null;
      }

      if (prodReview.getProduct() == null || !prodReview.getProduct().getId().equals(id)
          || !productInStore(prodReview.getProduct(), merchantStore)) {
        response.sendError(404, "Product review with id " + reviewId + " does not exist");
        return null;
      }

      if (prodReview.getCustomer().getId().longValue() != review.getCustomerId().longValue()) {
        response.sendError(404, "Product review with id " + reviewId + " does not exist");
        return null;
      }

      // rating maximum 5
      if (review.getRating() > Constants.MAX_REVIEW_RATING_SCORE) {
        response.sendError(503, "Maximum rating score is " + Constants.MAX_REVIEW_RATING_SCORE);
        return null;
      }

      review.setProductId(id);

      productCommonFacade.saveOrUpdateReview(review, merchantStore, language);

      return review;

    } catch (Exception e) {
      LOGGER.error("Error while saving product review", e);
      try {
        response.sendError(503, "Error while saving product review" + e.getMessage());
      } catch (Exception ignore) {
      }

      return null;
    }
  }

  @RequestMapping(
      value = {
        "/private/products/{id}/reviews/{reviewId}",
        "/auth/products/{id}/reviews/{reviewId}"
      },
      method = RequestMethod.DELETE)
  @ResponseStatus(HttpStatus.OK)
  @ResponseBody
  @Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
  public void delete(
      @PathVariable final Long id,
      @PathVariable final Long reviewId,
      @Parameter(hidden = true) MerchantStore merchantStore,
      @Parameter(hidden = true) Language language,
      HttpServletResponse response) {

    if (reviewsOn()) {
      // R4: the author deletes their own review; a pharmacy never deletes one (§9.3)
      if (signedInCustomerName() == null) {
        throw new ForbiddenException("A pharmacy cannot delete reviews; report it to Lylac-One instead");
      }
      try {
        storeReviews.deleteProductReview(merchantStore, signedInCustomer(), id, reviewId);
      } catch (com.salesmanager.core.business.exception.ServiceException e) {
        throw new ServiceRuntimeException("Error while deleting product review");
      }
      return;
    }

    try {
      ProductReview prodReview = productReviewService.getById(reviewId);
      if (prodReview == null) {
        response.sendError(404, "Product review with id " + reviewId + " does not exist");
        return;
      }

      if (prodReview.getProduct().getId().longValue() != id.longValue()
          || !productInStore(prodReview.getProduct(), merchantStore)) {
        response.sendError(404, "Product review with id " + reviewId + " does not exist");
        return;
      }

      // a customer deletes only their own review; a store admin may delete any (SEC-10)
      String customerName = signedInCustomerName();
      if (customerName != null && !customerName.equals(prodReview.getCustomer().getNick())) {
      	response.sendError(404, "Product review with id " + reviewId + " does not exist");
      	return;
      }
      
      productCommonFacade.deleteReview(prodReview, merchantStore, language);

    } catch (Exception e) {
      LOGGER.error("Error while deleting product review", e);
      try {
        response.sendError(503, "Error while deleting product review" + e.getMessage());
      } catch (Exception ignore) {
      }

      return;
    }
  }

  /**
   * A customer's review of a product from one of their delivered orders (storefront plan R4). Closed,
   * as in release R0, while the reviews switch is off.
   */
  @RequestMapping(value = "/auth/products/{id}/reviews", method = RequestMethod.POST)
  @ResponseStatus(HttpStatus.CREATED)
  @ResponseBody
  @Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
  public ReadablePublicReview createAsCustomer(
      @PathVariable final Long id,
      @RequestBody PersistableCustomerProductReview review,
      @Parameter(hidden = true) MerchantStore merchantStore,
      @Parameter(hidden = true) Language language,
      HttpServletRequest request) throws Exception {
    if (!reviewsOn()) {
      throw new ForbiddenException("Product reviews are closed");
    }
    return storeReviews.writeProductReview(merchantStore, language, signedInCustomer(), id, review);
  }

  /** The author changes their review within 30 days (R4); closed while reviews are off. */
  @RequestMapping(value = "/auth/products/{id}/reviews/{reviewId}", method = RequestMethod.PUT)
  @ResponseStatus(HttpStatus.OK)
  @ResponseBody
  @Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
  public ReadablePublicReview updateAsCustomer(
      @PathVariable final Long id,
      @PathVariable final Long reviewId,
      @RequestBody PersistableCustomerProductReview review,
      @Parameter(hidden = true) MerchantStore merchantStore,
      @Parameter(hidden = true) Language language,
      HttpServletRequest request) throws Exception {
    if (!reviewsOn()) {
      throw new ForbiddenException("Product reviews are closed");
    }
    return storeReviews.editProductReview(merchantStore, language, signedInCustomer(), id, reviewId, review);
  }

  /** Whether the reviews switch is on (ADR 0044); unit tests that build this class without it see it off. */
  private boolean reviewsOn() {
    return storeReviews != null && storeReviews.on();
  }

  private Customer signedInCustomer() {
    String name = signedInCustomerName();
    Customer customer = name == null ? null : customerService.getByNick(name);
    if (customer == null) {
      throw new UnauthorizedException("Sign in to continue.");
    }
    return customer;
  }

  /** The signed-in customer's sign-in name, or {@code null} when the caller is not a customer. */
  private static String signedInCustomerName() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    boolean customer = authentication != null && authentication.getAuthorities().stream()
        .anyMatch(authority -> "ROLE_AUTH_CUSTOMER".equals(authority.getAuthority()));
    return customer ? authentication.getName() : null;
  }

  private static boolean isCustomerRoute(HttpServletRequest request) {
    return request.getRequestURI().contains("/auth/");
  }

  private static boolean productInStore(Product product, MerchantStore store) {
    return product != null && product.getMerchantStore() != null
        && product.getMerchantStore().getId().equals(store.getId());
  }
}
