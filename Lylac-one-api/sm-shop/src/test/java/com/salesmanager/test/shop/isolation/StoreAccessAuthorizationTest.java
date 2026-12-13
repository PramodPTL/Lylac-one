package com.salesmanager.test.shop.isolation;

import static com.salesmanager.test.shop.isolation.IsolationFixtures.storeA;
import static com.salesmanager.test.shop.isolation.IsolationFixtures.storeB;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.salesmanager.core.business.services.reference.language.LanguageService;
import com.salesmanager.core.business.services.user.UserService;
import com.salesmanager.core.business.utils.CacheUtils;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.core.model.user.Group;
import com.salesmanager.core.model.user.User;
import com.salesmanager.shop.constants.Constants;
import com.salesmanager.shop.store.api.exception.UnauthorizedException;
import com.salesmanager.shop.store.api.v1.configurations.CacheApi;
import com.salesmanager.shop.store.api.v1.store.MerchantStoreApi;
import com.salesmanager.shop.store.controller.store.facade.StoreFacade;
import com.salesmanager.shop.store.controller.user.facade.UserFacade;
import com.salesmanager.shop.store.facade.user.UserFacadeImpl;

/**
 * Store admins must only reach their own store through /private endpoints.
 * SUPERADMIN keeps cross-store access.
 */
public class StoreAccessAuthorizationTest {

	private static final String PRIVATE_URI = "/api/v1/private/products";

	/** UserFacadeImpl#authorizeStore: used for every endpoint that takes ?store=. */
	@Nested
	@ExtendWith(MockitoExtension.class)
	class AuthorizeStore {

		@Mock
		private UserService userService;
		@Mock
		private LanguageService languageService;
		@Mock
		private com.salesmanager.core.business.services.user.PermissionService permissionService;
		@Mock
		private com.salesmanager.core.business.services.merchant.MerchantStoreService merchantStoreService;
		@InjectMocks
		private UserFacadeImpl userFacade;

		@BeforeEach
		public void authenticate() {
			SecurityContextHolder.getContext()
					.setAuthentication(new UsernamePasswordAuthenticationToken("admin@a", "n/a"));
		}

		@AfterEach
		public void clear() {
			SecurityContextHolder.clearContext();
		}

		private void userOf(MerchantStore store, String groupName) throws Exception {
			User user = new User();
			user.setId(7L);
			user.setAdminName("admin@a");
			user.setMerchantStore(store);
			Group group = new Group(groupName);
			group.setId(1);
			List<Group> groups = new ArrayList<>();
			groups.add(group);
			user.setGroups(groups);
			when(userService.getByUserName("admin@a")).thenReturn(user);
		}

		@Test
		public void adminCanReachOwnStore() throws Exception {
			userOf(storeA(), Constants.GROUP_ADMIN);
			assertTrue(userFacade.authorizeStore(storeA(), PRIVATE_URI));
		}

		@Test
		public void adminCannotReachAnotherStore() throws Exception {
			userOf(storeA(), Constants.GROUP_ADMIN);
			assertFalse(userFacade.authorizeStore(storeB(), PRIVATE_URI));
		}

		@Test
		public void superadminCanReachAnyStore() throws Exception {
			userOf(storeA(), Constants.GROUP_SUPERADMIN);
			assertTrue(userFacade.authorizeStore(storeB(), PRIVATE_URI));
		}

		@Test
		public void childStoreAdminCannotReachParentStore() throws Exception {
			MerchantStore parent = storeA();
			MerchantStore child = storeB();
			child.setParent(parent);
			userOf(child, Constants.GROUP_ADMIN);
			assertFalse(userFacade.authorizeStore(parent, PRIVATE_URI));
		}

		@Test
		public void childStoreAdminCannotReachSiblingStore() throws Exception {
			MerchantStore parent = storeA();
			MerchantStore child = storeB();
			child.setParent(parent);
			MerchantStore sibling = IsolationFixtures.store(3003, "PHARMA_C");
			sibling.setParent(parent);
			userOf(child, Constants.GROUP_ADMIN);
			assertFalse(userFacade.authorizeStore(sibling, PRIVATE_URI));
		}

		@Test
		public void childStoreAdminCannotReachParentThatHasAParent() throws Exception {
			// three levels: the case the old parent branch wrongly authorized
			MerchantStore top = IsolationFixtures.store(4004, "CHAIN_HQ");
			MerchantStore middle = storeA();
			middle.setParent(top);
			MerchantStore child = storeB();
			child.setParent(middle);
			userOf(child, Constants.GROUP_ADMIN);
			// what the old branch looked up; lenient because the fixed code no longer asks
			lenient().when(merchantStoreService.getParent("PHARMA_B")).thenReturn(middle);
			assertFalse(userFacade.authorizeStore(middle, PRIVATE_URI));
		}
	}

	/** /private/store/{code}, /details and /merchant/{code}/stores read the path code directly. */
	@Nested
	@ExtendWith(MockitoExtension.class)
	class MerchantStoreEndpoints {

		@Mock
		private StoreFacade storeFacade;
		@Mock
		private UserFacade userFacade;
		@InjectMocks
		private MerchantStoreApi api;

		@BeforeEach
		public void adminOfStoreA() {
			when(userFacade.authenticatedUser()).thenReturn("admin@a");
		}

		@Test
		public void storeFullOfAnotherStoreIsRejected() {
			when(userFacade.authorizedStore("admin@a", "PHARMA_B")).thenReturn(false);
			assertUnauthorized(() -> api.storeFull("PHARMA_B", null));
			verify(storeFacade, never()).getFullByCode(anyString(), any(Language.class));
		}

		@Test
		public void storefrontDetailsOfAnotherStoreAreRejected() {
			when(userFacade.authorizedStore("admin@a", "PHARMA_B")).thenReturn(false);
			assertUnauthorized(() -> api.storeDetailsPrivate("PHARMA_B", null));
			verify(storeFacade, never()).getAdminDetailsByCode(anyString(), any(Language.class));
		}

		@Test
		public void childStoresOfAnotherRetailerAreRejected() {
			when(userFacade.authorizedStore("admin@a", "PHARMA_B")).thenReturn(false);
			assertUnauthorized(() -> api.list("PHARMA_B", null, 0, 10));
			verify(storeFacade, never()).getChildStores(any(), anyString(), anyInt(), anyInt());
		}

		@Test
		public void ownStoreDetailsAreReturned() {
			when(userFacade.authorizedStore("admin@a", "PHARMA_A")).thenReturn(true);
			api.storeDetailsPrivate("PHARMA_A", null);
			verify(userFacade).authorizedGroup(anyString(), anyList());
			verify(storeFacade).getAdminDetailsByCode("PHARMA_A", null);
		}
	}

	/** Cache clearing moved from /auth (any customer token) to /private with a store check. */
	@Nested
	@ExtendWith(MockitoExtension.class)
	class CacheEndpoint {

		@Mock
		private StoreFacade storeFacade;
		@Mock
		private CacheUtils cache;
		@Mock
		private UserFacade userFacade;
		@InjectMocks
		private CacheApi api;

		@Test
		public void clearingAnotherStoresCacheIsRejected() throws Exception {
			when(userFacade.authenticatedUser()).thenReturn("admin@a");
			when(userFacade.authorizedStore("admin@a", "PHARMA_B")).thenReturn(false);
			assertUnauthorized(() -> api.clearCache("PHARMA_B", null));
			verify(cache, never()).removeAllFromCache(any());
		}
	}

	static void assertUnauthorized(Runnable call) {
		try {
			call.run();
		} catch (UnauthorizedException expected) {
			return;
		}
		throw new AssertionError("Expected UnauthorizedException");
	}
}
