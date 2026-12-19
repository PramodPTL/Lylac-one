package com.salesmanager.test.shop.isolation;

import static com.salesmanager.test.shop.isolation.IsolationFixtures.storeA;
import static com.salesmanager.test.shop.isolation.IsolationFixtures.storeB;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

import com.salesmanager.core.business.services.reference.language.LanguageService;
import com.salesmanager.core.business.services.user.UserService;
import com.salesmanager.core.model.user.Group;
import com.salesmanager.core.model.user.User;
import com.salesmanager.shop.constants.Constants;
import com.salesmanager.shop.store.api.v1.product.ProductGroupApi;
import com.salesmanager.shop.store.facade.user.UserFacadeImpl;

/**
 * Product group deletion is an admin write. Its route must stay under /private, the only place
 * where the admin security chain demands a token and UserFacade#authorizeStore limits the caller
 * to its own store.
 */
@ExtendWith(MockitoExtension.class)
public class ProductGroupDeleteRouteTest {

	private static final String DELETE_URI = "/api/v1/private/products/group/FEATURED";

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

	@Test
	public void deleteRouteIsUnderPrivateOnly() {
		List<String> deletePaths = new ArrayList<>();
		for (Method m : ProductGroupApi.class.getDeclaredMethods()) {
			DeleteMapping delete = m.getAnnotation(DeleteMapping.class);
			if (delete != null) {
				deletePaths.addAll(Arrays.asList(delete.value()));
			}
			RequestMapping rm = m.getAnnotation(RequestMapping.class);
			if (rm != null && Arrays.asList(rm.method()).contains(RequestMethod.DELETE)) {
				deletePaths.addAll(Arrays.asList(rm.value()));
			}
		}
		assertFalse(deletePaths.isEmpty());
		for (String path : deletePaths) {
			assertTrue(path.startsWith("/private/"), "Product group DELETE outside /private: " + path);
		}
		assertTrue(deletePaths.contains("/private/products/group/{code}"));
	}

	@Test
	public void adminOfAStoreIsAuthorizedForItsOwnStoreOnly() throws Exception {
		User user = new User();
		user.setId(7L);
		user.setAdminName("admin@a");
		user.setMerchantStore(storeA());
		Group group = new Group(Constants.GROUP_ADMIN);
		group.setId(1);
		List<Group> groups = new ArrayList<>();
		groups.add(group);
		user.setGroups(groups);
		when(userService.getByUserName("admin@a")).thenReturn(user);

		assertTrue(userFacade.authorizeStore(storeA(), DELETE_URI));
		assertFalse(userFacade.authorizeStore(storeB(), DELETE_URI));
	}
}
