package com.salesmanager.test.shop.isolation;

import static com.salesmanager.test.shop.isolation.IsolationFixtures.storeA;
import static com.salesmanager.test.shop.isolation.IsolationFixtures.storeB;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import com.salesmanager.core.business.services.catalog.category.CategoryService;
import com.salesmanager.core.business.services.catalog.product.ProductService;
import com.salesmanager.core.business.services.catalog.product.image.ProductImageService;
import com.salesmanager.core.business.services.catalog.product.manufacturer.ManufacturerService;
import com.salesmanager.core.business.services.catalog.product.review.ProductReviewService;
import com.salesmanager.core.model.catalog.category.Category;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.image.ProductImage;
import com.salesmanager.core.model.catalog.product.manufacturer.Manufacturer;
import com.salesmanager.core.model.catalog.product.review.ProductReview;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;
import com.salesmanager.shop.store.api.v1.product.ProductApi;
import com.salesmanager.shop.store.api.v1.product.ProductGroupApi;
import com.salesmanager.shop.store.api.v1.product.ProductImageApi;
import com.salesmanager.shop.store.api.v1.product.ProductManufacturerApi;
import com.salesmanager.shop.store.api.v1.product.ProductReviewApi;
import com.salesmanager.shop.store.controller.items.facade.ProductItemsFacade;
import com.salesmanager.shop.store.controller.manufacturer.facade.ManufacturerFacade;
import com.salesmanager.shop.store.controller.product.facade.ProductCommonFacade;
import com.salesmanager.shop.store.facade.category.CategoryFacadeImpl;
import com.salesmanager.shop.store.facade.manufacturer.ManufacturerFacadeImpl;

/**
 * An admin of store A, calling with ?store=A (which the resolver authorizes),
 * must not read or change store B's catalog records by id.
 */
public class CatalogStoreIsolationTest {

	static Product productOf(MerchantStore store, long id) {
		Product product = new Product();
		product.setId(id);
		product.setMerchantStore(store);
		return product;
	}

	@Nested
	@ExtendWith(MockitoExtension.class)
	class Categories {

		@Mock
		private CategoryService categoryService;
		@InjectMocks
		private CategoryFacadeImpl facade;

		@Test
		public void deletingAnotherStoresCategoryIsNotFound() throws Exception {
			// store-scoped lookup finds nothing for store A
			when(categoryService.getById(500L, IsolationFixtures.STORE_A_ID)).thenReturn(null);
			try {
				facade.deleteCategory(500L, storeA());
				fail("Expected ResourceNotFoundException");
			} catch (ResourceNotFoundException expected) {
				// ok
			}
			verify(categoryService, never()).delete(any());
		}

		@Test
		public void readingAnotherStoresCategoryByLanguageIsNotFound() throws Exception {
			Category category = new Category();
			category.setId(500L);
			category.setMerchantStore(storeB());
			Language en = new Language("en");
			when(categoryService.getOneByLanguage(500L, en)).thenReturn(category);
			try {
				facade.getById(storeA(), 500L, en);
				fail("Expected ResourceNotFoundException");
			} catch (ResourceNotFoundException expected) {
				// ok
			}
		}
	}

	@Nested
	@ExtendWith(MockitoExtension.class)
	class Manufacturers {

		@Mock
		private ManufacturerService manufacturerService;
		@Mock
		private ManufacturerFacade manufacturerFacade;
		@Mock
		private HttpServletResponse response;
		@InjectMocks
		private ProductManufacturerApi api;

		@Test
		public void deletingAnotherStoresManufacturerIsNotFound() throws Exception {
			Manufacturer manufacturer = new Manufacturer();
			manufacturer.setId(900L);
			manufacturer.setMerchantStore(storeB());
			when(manufacturerService.getById(900L)).thenReturn(manufacturer);

			api.delete(900L, storeA(), null, response);

			verify(response).sendError(eq(404), anyString());
			verify(manufacturerFacade, never()).deleteManufacturer(any(), any(), any());
		}
	}

	@Nested
	@ExtendWith(MockitoExtension.class)
	class ManufacturerFacadeGuard {

		@Mock
		private ManufacturerService manufacturerService;
		@InjectMocks
		private ManufacturerFacadeImpl facade;

		@Test
		public void facadeRefusesToDeleteAnotherStoresManufacturer() throws Exception {
			Manufacturer manufacturer = new Manufacturer();
			manufacturer.setId(900L);
			manufacturer.setMerchantStore(storeB());
			try {
				facade.deleteManufacturer(manufacturer, storeA(), null);
				fail("Expected ResourceNotFoundException");
			} catch (ResourceNotFoundException expected) {
				// ok
			}
			verify(manufacturerService, never()).delete(any());
		}

		@Test
		public void facadeReadsOwnManufacturerWithLargeIds() throws Exception {
			// store id above 127: the old boxed != comparison wrongly rejected this
			Manufacturer manufacturer = new Manufacturer();
			manufacturer.setId(900L);
			manufacturer.setMerchantStore(storeA());
			facade.deleteManufacturer(manufacturer, storeA(), null);
			verify(manufacturerService).delete(manufacturer);
		}
	}

	@Nested
	@ExtendWith(MockitoExtension.class)
	class ProductImages {

		@Mock
		private ProductImageService productImageService;
		@Mock
		private ProductService productService;
		@Mock
		private HttpServletRequest request;
		@Mock
		private HttpServletResponse response;
		@InjectMocks
		private ProductImageApi api;

		private ProductImage imageOf(MerchantStore store) {
			ProductImage image = new ProductImage();
			image.setId(77L);
			image.setProduct(productOf(store, 10L));
			return image;
		}

		@Test
		public void deletingAnotherStoresImageIsNotFound() throws Exception {
			when(productImageService.getById(77L)).thenReturn(imageOf(storeB()));

			api.deleteImage(77L, storeA(), request, response);

			verify(response).sendError(eq(404), anyString());
			verify(productImageService, never()).delete(any());
		}

		@Test
		public void deletingOwnImageWorks() throws Exception {
			ProductImage image = imageOf(storeA());
			when(productImageService.getById(77L)).thenReturn(image);

			api.deleteImage(77L, storeA(), request, response);

			verify(productImageService).delete(image);
		}
	}

	@Nested
	@ExtendWith(MockitoExtension.class)
	class ProductReviews {

		@Mock
		private ProductCommonFacade productCommonFacade;
		@Mock
		private ProductService productService;
		@Mock
		private ProductReviewService productReviewService;
		@Mock
		private HttpServletResponse response;
		@InjectMocks
		private ProductReviewApi api;

		@Test
		public void deletingAReviewOfAnotherStoresProductIsNotFound() throws Exception {
			ProductReview review = new ProductReview();
			review.setId(55L);
			review.setProduct(productOf(storeB(), 10L));
			when(productReviewService.getById(55L)).thenReturn(review);

			api.delete(10L, 55L, storeA(), null, response);

			verify(response).sendError(eq(404), anyString());
			verify(productCommonFacade, never()).deleteReview(any(), any(), any());
		}
	}

	@Nested
	@ExtendWith(MockitoExtension.class)
	class ProductGroups {

		@Mock
		private ProductService productService;
		@Mock
		private ProductItemsFacade productItemsFacade;
		@Mock
		private HttpServletResponse response;
		@InjectMocks
		private ProductGroupApi api;

		@Test
		public void addingAnotherStoresProductToAGroupIsNotFound() throws Exception {
			when(productService.getById(10L)).thenReturn(productOf(storeB(), 10L));

			api.addProductToGroup(10L, "FEATURED", storeA(), null, response);

			verify(response).sendError(eq(404), anyString());
			verify(productItemsFacade, never()).addItemToGroup(any(), anyString(), any(), any());
		}
	}

	/**
	 * authorizeStore only checks /private paths, so admin writes must not be
	 * mapped under /auth (customer tokens) as well.
	 */
	@Nested
	class NoCustomerAliasesForAdminWrites {

		@Test
		public void productAndImageWritesAreNotMappedUnderAuth() {
			List<String> offending = new ArrayList<>();
			for (Class<?> api : Arrays.asList(ProductApi.class, ProductImageApi.class)) {
				for (Method m : api.getDeclaredMethods()) {
					for (String path : paths(m)) {
						if (path.startsWith("/auth/")) {
							offending.add(api.getSimpleName() + "#" + m.getName() + " " + path);
						}
					}
				}
			}
			assertTrue(offending.isEmpty(), "Admin writes mapped under /auth: " + offending);
		}

		private static List<String> paths(Method m) {
			List<String> paths = new ArrayList<>();
			RequestMapping rm = m.getAnnotation(RequestMapping.class);
			if (rm != null) {
				paths.addAll(Arrays.asList(rm.value()));
			}
			PostMapping post = m.getAnnotation(PostMapping.class);
			if (post != null) {
				paths.addAll(Arrays.asList(post.value()));
			}
			PutMapping put = m.getAnnotation(PutMapping.class);
			if (put != null) {
				paths.addAll(Arrays.asList(put.value()));
			}
			PatchMapping patch = m.getAnnotation(PatchMapping.class);
			if (patch != null) {
				paths.addAll(Arrays.asList(patch.value()));
			}
			DeleteMapping delete = m.getAnnotation(DeleteMapping.class);
			if (delete != null) {
				paths.addAll(Arrays.asList(delete.value()));
			}
			GetMapping get = m.getAnnotation(GetMapping.class);
			if (get != null) {
				paths.addAll(Arrays.asList(get.value()));
			}
			return paths;
		}
	}
}
