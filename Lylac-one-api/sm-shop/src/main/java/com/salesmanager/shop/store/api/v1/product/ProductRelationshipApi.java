package com.salesmanager.shop.store.api.v1.product;

import java.util.List;

import jakarta.inject.Inject;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;

import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.model.catalog.product.ReadableProduct;
import com.salesmanager.shop.model.storefront.relation.ReadableProductRelation;
import com.salesmanager.shop.store.facade.storefront.ProductRelationsFacade;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Related products and products bought together (storefront plan R2). The public read lists the
 * pharmacy's curated products only: the source must be a published product of the request store,
 * else 404, and only published products of that store are listed ([] when none). The bought-together
 * list (type BUNDLED_ITEM) passes the promotion guard. Store catalogue staff curate both lists.
 */
@Controller
@RequestMapping("/api/v1")
public class ProductRelationshipApi {

  private static final String TYPE_DESCRIPTION = "RELATED_ITEM (default) or BUNDLED_ITEM (bought together)";

  @Inject private ProductRelationsFacade relations;

  @GetMapping("/product/{id}/related")
  @ResponseStatus(HttpStatus.OK)
  @Operation(summary = "The pharmacy's related or bought-together products for one of its products")
  @ResponseBody
  @Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
      @Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")),
      @Parameter(name = "type", in = ParameterIn.QUERY, description = TYPE_DESCRIPTION) })
  public List<ReadableProduct> getAll(@PathVariable final Long id,
      @RequestParam(value = "type", required = false) String type,
      @Parameter(hidden = true) MerchantStore merchantStore, @Parameter(hidden = true) Language language) {
    return relations.publicList(id, ProductRelationsFacade.type(type), merchantStore, language);
  }

  @GetMapping("/private/product/{id}/related")
  @ResponseStatus(HttpStatus.OK)
  @Operation(summary = "Every product linked to one of the store's products, for the product form")
  @ResponseBody
  @Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
      @Parameter(name = "type", in = ParameterIn.QUERY, description = TYPE_DESCRIPTION) })
  public List<ReadableProductRelation> staffList(@PathVariable final Long id,
      @RequestParam(value = "type", required = false) String type,
      @Parameter(hidden = true) MerchantStore merchantStore, @Parameter(hidden = true) Language language) {
    return relations.staffList(id, ProductRelationsFacade.type(type), merchantStore, language);
  }

  @PostMapping("/private/product/{id}/related/{relatedId}")
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(summary = "Link a product of the store to another of its products")
  @Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
      @Parameter(name = "type", in = ParameterIn.QUERY, description = TYPE_DESCRIPTION) })
  public void add(@PathVariable final Long id, @PathVariable final Long relatedId,
      @RequestParam(value = "type", required = false) String type,
      @Parameter(hidden = true) MerchantStore merchantStore) {
    relations.add(id, relatedId, ProductRelationsFacade.type(type), merchantStore);
  }

  @DeleteMapping("/private/product/{id}/related/{relatedId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Operation(summary = "Unlink two products of the store")
  @Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
      @Parameter(name = "type", in = ParameterIn.QUERY, description = TYPE_DESCRIPTION) })
  public void remove(@PathVariable final Long id, @PathVariable final Long relatedId,
      @RequestParam(value = "type", required = false) String type,
      @Parameter(hidden = true) MerchantStore merchantStore) {
    relations.remove(id, relatedId, ProductRelationsFacade.type(type), merchantStore);
  }
}
