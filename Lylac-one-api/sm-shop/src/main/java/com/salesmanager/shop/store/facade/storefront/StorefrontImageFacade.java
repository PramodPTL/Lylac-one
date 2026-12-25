package com.salesmanager.shop.store.facade.storefront;

import java.io.IOException;

import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.catalog.category.CategoryService;
import com.salesmanager.core.business.services.catalog.product.manufacturer.ManufacturerService;
import com.salesmanager.core.model.catalog.category.Category;
import com.salesmanager.core.model.catalog.product.manufacturer.Manufacturer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.shop.model.content.ContentFile;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;
import com.salesmanager.shop.store.api.exception.ServiceRuntimeException;
import com.salesmanager.shop.store.controller.content.facade.ContentFacade;

/**
 * Stores a store's pictures under unique names and records their paths (storefront plan R1, §12):
 * banners and other section pictures, category pictures and brand logos. The content checks of
 * {@code UploadContentPolicy} (PNG, JPEG, GIF or WebP by their first bytes, 4 MB) still apply.
 */
@Component
public class StorefrontImageFacade {

  private final ContentFacade contentFacade;
  private final CategoryService categoryService;
  private final ManufacturerService manufacturerService;

  public StorefrontImageFacade(ContentFacade contentFacade, CategoryService categoryService,
      ManufacturerService manufacturerService) {
    this.contentFacade = contentFacade;
    this.categoryService = categoryService;
    this.manufacturerService = manufacturerService;
  }

  /** Saves the picture under a new unique name and answers that name. */
  public String store(MultipartFile file, String uploadedName, MerchantStore store) {
    if (file == null || file.isEmpty()) {
      throw new ServiceRuntimeException("400", "Choose a picture to upload.");
    }
    String contentType = file.getContentType();
    if (contentType == null || !contentType.toLowerCase().startsWith("image/")) {
      throw new ServiceRuntimeException("400", "Only PNG, JPEG, GIF and WebP images can be uploaded");
    }
    String name = StorefrontImageNames.uniqueName(uploadedName == null ? file.getOriginalFilename() : uploadedName);
    ContentFile content = new ContentFile();
    content.setContentType(contentType);
    content.setName(name);
    try {
      content.setFile(file.getBytes());
    } catch (IOException e) {
      throw new ServiceRuntimeException("Could not read the uploaded picture", e);
    }
    contentFacade.addContentFile(content, store.getCode());
    return name;
  }

  /** Uploads a category's picture; another store's category is "not found". */
  public String setCategoryImage(Long categoryId, MultipartFile file, MerchantStore store) {
    Category category = categoryService.getById(categoryId, store.getId());
    if (category == null || category.getMerchantStore() == null
        || !store.getId().equals(category.getMerchantStore().getId())) {
      throw new ResourceNotFoundException("Category [" + categoryId + "] not found");
    }
    String path = StorefrontImageNames.path(store.getCode(), store(file, null, store));
    category.setCategoryImage(path);
    try {
      categoryService.saveOrUpdate(category);
    } catch (ServiceException e) {
      throw new ServiceRuntimeException("Could not save the category picture", e);
    }
    return path;
  }

  /** Uploads a brand's logo; another store's brand is "not found". */
  public String setManufacturerImage(Long manufacturerId, MultipartFile file, MerchantStore store) {
    Manufacturer manufacturer = manufacturerService.getById(manufacturerId);
    if (manufacturer == null || manufacturer.getMerchantStore() == null
        || !store.getId().equals(manufacturer.getMerchantStore().getId())) {
      throw new ResourceNotFoundException("Manufacturer [" + manufacturerId + "] not found");
    }
    String path = StorefrontImageNames.path(store.getCode(), store(file, null, store));
    manufacturer.setImage(path);
    try {
      manufacturerService.saveOrUpdate(manufacturer);
    } catch (ServiceException e) {
      throw new ServiceRuntimeException("Could not save the brand logo", e);
    }
    return path;
  }
}
