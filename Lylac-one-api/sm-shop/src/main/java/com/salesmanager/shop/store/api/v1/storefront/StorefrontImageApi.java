package com.salesmanager.shop.store.api.v1.storefront;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.shop.model.storefront.image.ReadableImagePath;
import com.salesmanager.shop.store.facade.storefront.StorefrontImageFacade;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Category pictures and brand logos (storefront plan R1). Catalogue roles, own store only: the
 * store comes from {@code ?store=} and is authorised for the signed-in admin before this runs.
 */
@RestController
@RequestMapping("/api/v1")
public class StorefrontImageApi {

  private final StorefrontImageFacade images;

  public StorefrontImageApi(StorefrontImageFacade images) {
    this.images = images;
  }

  @PostMapping(value = "/private/category/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  @Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")) })
  public ReadableImagePath categoryImage(@PathVariable Long id, @RequestParam("file") MultipartFile file,
      @Parameter(hidden = true) MerchantStore merchantStore) {
    return new ReadableImagePath(images.setCategoryImage(id, file, merchantStore));
  }

  @PostMapping(value = "/private/manufacturer/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  @Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")) })
  public ReadableImagePath manufacturerImage(@PathVariable Long id, @RequestParam("file") MultipartFile file,
      @Parameter(hidden = true) MerchantStore merchantStore) {
    return new ReadableImagePath(images.setManufacturerImage(id, file, merchantStore));
  }
}
