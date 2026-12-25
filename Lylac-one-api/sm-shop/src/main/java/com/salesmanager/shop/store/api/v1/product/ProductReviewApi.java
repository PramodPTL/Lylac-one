package com.salesmanager.shop.store.api.v1.product;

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

  private static final Logger LOGGER = LoggerFactory.getLogger(ProductReviewApi.class);

  @RequestMapping(
      value = {
        "/private/products/{id}/reviews",
        "/auth/products/{id}/reviews",
        "/auth/products/{id}/reviews",
        "/auth/products/{id}/reviews"
      },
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

    // Customers cannot write product reviews until release R4 ties a review to a delivered order
    // (storefront plan R0, P8): today anyone linked to the store could review anything.
    if (isCustomerRoute(request)) {
      throw new ForbiddenException("Product reviews are closed");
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
      @Parameter(hidden = true) MerchantStore merchantStore,
      @Parameter(hidden = true) Language language) {

    // only a product this store has published (storefront plan R0, P2); anything else is "not found"
    Product product = productService.retrieveById(id, merchantStore).orElse(null);
    if (!ProductVisibility.isPublishedIn(product, merchantStore, new Date())) {
      throw new ResourceNotFoundException("Product id " + id + " does not exists");
    }
    return productCommonFacade.getPublicProductReviews(product, merchantStore, language);
  }

  @RequestMapping(
      value = {
        "/private/products/{id}/reviews/{reviewId}",
        "/auth/products/{id}/reviews/{reviewId}"
      },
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

    if (isCustomerRoute(request)) {
      // closed until release R4, as for new reviews (P8)
      throw new ForbiddenException("Product reviews are closed");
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
