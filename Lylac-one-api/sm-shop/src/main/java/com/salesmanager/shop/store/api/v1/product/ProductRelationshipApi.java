package com.salesmanager.shop.store.api.v1.product;

import java.util.Date;
import java.util.List;

import jakarta.inject.Inject;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;

import com.salesmanager.core.business.services.catalog.product.ProductService;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.model.catalog.product.ReadableProduct;
import com.salesmanager.shop.store.controller.pharmacy.PharmacyProductFacade;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;
import com.salesmanager.shop.store.controller.product.facade.ProductFacade;
import com.salesmanager.shop.store.facade.product.ProductVisibility;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;

@Controller
@RequestMapping("/api/v1")
public class ProductRelationshipApi {

  @Inject private ProductFacade productFacade;

  @Inject private ProductService productService;

  @Inject private PharmacyProductFacade pharmacyProductFacade;



  /**
   * The pharmacy's related products for one of its products. Public: the source product must be a
   * published product of the request store, else 404 (the same answer for "no such product",
   * "another store's" and "unpublished"); only published products of the same store are listed,
   * and an empty list is [] (customer frontend release 0).
   */
  @RequestMapping(value = "/product/{id}/related", method = RequestMethod.GET)
  @ResponseStatus(HttpStatus.OK)
  @Operation(summary = "Get product related items. This is used for doing cross-sell and up-sell functionality on a product details page")
  @ResponseBody
  @Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
  public List<ReadableProduct> getAll(
      @PathVariable final Long id,
      @Parameter(hidden = true) MerchantStore merchantStore,
      @Parameter(hidden = true) Language language)
      throws Exception {

    // Store-scoped lookup: a missing id or another store's product is not found (getById returns a
    // lazy reference that fails later for a missing id).
    Product product = productService.retrieveById(id, merchantStore).orElse(null);
    if (!ProductVisibility.isPublishedIn(product, merchantStore, new Date())) {
      throw new ResourceNotFoundException("Product id " + id + " does not exist");
    }

    List<ReadableProduct> relatedItems = productFacade.relatedItems(merchantStore, product, language);
    pharmacyProductFacade.attach(relatedItems);
    return relatedItems;
  }

}
