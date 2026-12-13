package com.salesmanager.shop.store.api.v1.store;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collections;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.salesmanager.core.model.storefront.StoreFrontResponse;
import com.salesmanager.shop.constants.Constants;
import com.salesmanager.shop.store.api.exception.UnauthorizedException;
import com.salesmanager.shop.store.controller.store.facade.StoreFacade;
import com.salesmanager.shop.store.controller.user.facade.UserFacade;

/**
 * Authorization rules for creating a store with its storefront configuration
 * (POST /api/v1/private/storefront).
 */
@ExtendWith(MockitoExtension.class)
class MerchantStoreApiAddNewStoreTest {

	@Mock
	private StoreFacade storeFacade;

	@Mock
	private UserFacade userFacade;

	@InjectMocks
	private MerchantStoreApi api;

	@Test
	void rejectsAnonymousCaller() {
		when(userFacade.authenticatedUser()).thenReturn(null);

		assertThrows(UnauthorizedException.class, () -> api.addNewStore(new StoreFrontResponse()));

		verify(storeFacade, never()).addNewStore(any());
	}

	@Test
	void rejectsUserOutsideSuperadminGroup() {
		when(userFacade.authenticatedUser()).thenReturn("owner@pharmacy.in");
		doThrow(new UnauthorizedException("not authorized")).when(userFacade)
				.authorizedGroup(eq("owner@pharmacy.in"), anyList());

		assertThrows(UnauthorizedException.class, () -> api.addNewStore(new StoreFrontResponse()));

		verify(storeFacade, never()).addNewStore(any());
	}

	@Test
	void superadminCanCreateStore() {
		StoreFrontResponse store = new StoreFrontResponse();
		when(userFacade.authenticatedUser()).thenReturn("admin@lylac.one");

		api.addNewStore(store);

		verify(userFacade).authorizedGroup("admin@lylac.one",
				Collections.singletonList(Constants.GROUP_SUPERADMIN));
		verify(storeFacade).addNewStore(store);
	}
}
