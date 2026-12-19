package com.salesmanager.test.shop.isolation;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collections;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.salesmanager.core.business.services.catalog.product.ProductService;
import com.salesmanager.core.business.services.catalog.product.attribute.ProductOptionService;
import com.salesmanager.core.business.services.catalog.product.attribute.ProductOptionValueService;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.attribute.ProductOption;
import com.salesmanager.core.model.catalog.product.attribute.ProductOptionValue;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.shop.mapper.catalog.PersistableProductAttributeMapper;
import com.salesmanager.shop.mapper.catalog.PersistableProductOptionValueMapper;
import com.salesmanager.shop.model.catalog.product.attribute.PersistableProductAttribute;
import com.salesmanager.shop.model.catalog.product.attribute.PersistableProductOptionValue;
import com.salesmanager.shop.model.catalog.product.attribute.ProductOptionValueDescription;
import com.salesmanager.shop.model.catalog.product.attribute.ProductOptionEntity;
import com.salesmanager.shop.store.api.exception.ConversionRuntimeException;

/** Saving a product attribute must not write anything that belongs to another store. */
@ExtendWith(MockitoExtension.class)
class ProductAttributeOwnershipTest {

	@Mock
	private ProductOptionService productOptionService;
	@Mock
	private ProductOptionValueService productOptionValueService;
	@Mock
	private ProductService productService;
	@Mock
	private PersistableProductOptionValueMapper persistableProductOptionValueMapper;
	@InjectMocks
	private PersistableProductAttributeMapper mapper;

	private final MerchantStore mine = store(1);
	private final MerchantStore theirs = store(2);

	@Test
	void anotherStoresOptionValueIsNotSaved() throws Exception {
		option(mine);
		value(theirs);

		assertThrows(ConversionRuntimeException.class, () -> mapper.convert(request(), mine, null));

		verify(productOptionValueService, never()).saveOrUpdate(any());
	}

	@Test
	void anAttributeCannotBeAddedToAnotherStoresProduct() throws Exception {
		option(mine);
		value(mine);
		Product product = new Product();
		product.setMerchantStore(theirs);
		when(productService.getById(9L)).thenReturn(product);

		assertThrows(ConversionRuntimeException.class, () -> mapper.convert(request(), mine, null));

		verify(productOptionValueService, never()).saveOrUpdate(any());
	}

	private PersistableProductAttribute request() {
		ProductOptionEntity option = new ProductOptionEntity();
		option.setId(5L);
		PersistableProductOptionValue value = new PersistableProductOptionValue();
		value.setId(7L);
		value.setDescriptions(Collections.singletonList(new ProductOptionValueDescription()));
		PersistableProductAttribute attribute = new PersistableProductAttribute();
		attribute.setProductId(9L);
		attribute.setOption(option);
		attribute.setOptionValue(value);
		return attribute;
	}

	private void option(MerchantStore owner) {
		ProductOption option = new ProductOption();
		option.setMerchantStore(owner);
		when(productOptionService.getById(5L)).thenReturn(option);
	}

	private void value(MerchantStore owner) {
		ProductOptionValue value = new ProductOptionValue();
		value.setMerchantStore(owner);
		when(productOptionValueService.getById(7L)).thenReturn(value);
	}

	private static MerchantStore store(int id) {
		MerchantStore store = new MerchantStore();
		store.setId(id);
		return store;
	}
}
