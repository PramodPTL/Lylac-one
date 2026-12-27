package com.salesmanager.test.shop.isolation;

import static com.salesmanager.test.shop.isolation.IsolationFixtures.storeA;
import static com.salesmanager.test.shop.isolation.IsolationFixtures.storeB;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.business.services.customer.CustomerStoreService;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;
import com.salesmanager.shop.store.api.v1.order.OrderApi;
import com.salesmanager.shop.store.controller.customer.facade.CustomerFacadeImpl;
import com.salesmanager.shop.store.controller.order.facade.OrderFacade;

/**
 * A store admin reaches by id only customers linked to their store (CUSTOMER_STORE: registered,
 * signed in or ordered there; ADR 0017, plan module 3.4). Any other customer is not found.
 * Here the mocked link service answers "not linked" unless a test says otherwise.
 */
public class CustomerStoreIsolationTest {

	static Customer customerOfStoreB() {
		Customer customer = new Customer();
		customer.setId(300L);
		customer.setMerchantStore(storeB());
		return customer;
	}

	@Nested
	@ExtendWith(MockitoExtension.class)
	class AdminCustomerFacade {

		@Mock
		private CustomerService customerService;
		@Mock
		private CustomerStoreService customerStoreService;
		@InjectMocks
		private CustomerFacadeImpl facade;

		@BeforeEach
		public void customerBelongsToStoreB() {
			when(customerService.getById(300L)).thenReturn(customerOfStoreB());
		}

		@Test
		public void readingAnotherStoresCustomerIsNotFound() {
			try {
				facade.getCustomerById(300L, storeA(), null);
				fail("Expected ResourceNotFoundException");
			} catch (ResourceNotFoundException expected) {
				// ok
			}
		}

		@Test
		public void deletingAnotherStoresCustomerIsNotFound() throws Exception {
			try {
				facade.deleteById(300L, storeA());
				fail("Expected ResourceNotFoundException");
			} catch (ResourceNotFoundException expected) {
				// ok
			}
			verify(customerService, never()).delete(any());
		}

		@Test
		public void updatingAnotherStoresCustomerIsNotFound() throws Exception {
			PersistableCustomer update = new PersistableCustomer();
			update.setId(300L);
			try {
				facade.update(update, storeA());
				fail("Expected ResourceNotFoundException");
			} catch (ResourceNotFoundException expected) {
				// ok
			}
			verify(customerService, never()).saveOrUpdate(any());
		}

		@Test
		public void listingReviewsOfAnotherStoresCustomerIsNotFound() {
			try {
				facade.getAllCustomerReviewsByReviewed(300L, storeA(), null);
				fail("Expected ResourceNotFoundException");
			} catch (ResourceNotFoundException expected) {
				// ok
			}
		}

		@Test
		public void deletingOwnCustomerWorks() throws Exception {
			Customer own = customerOfStoreB();
			when(customerService.getById(300L)).thenReturn(own);
			when(customerStoreService.isLinked(eq(own), any())).thenReturn(true);
			facade.deleteById(300L, storeB());
			verify(customerService).delete(own);
		}
	}

	@Nested
	@ExtendWith(MockitoExtension.class)
	class OrdersOfACustomer {

		@Mock
		private CustomerService customerService;
		@Mock
		private CustomerStoreService customerStoreService;
		@Mock
		private OrderFacade orderFacade;
		@Mock
		private HttpServletResponse response;
		@InjectMocks
		private OrderApi api;

		@Test
		public void listingOrdersOfAnotherStoresCustomerIsNotFound() throws Exception {
			when(customerService.getById(300L)).thenReturn(customerOfStoreB());

			api.list(300L, null, null, null, storeA(), null, response);

			verify(response).sendError(eq(404), anyString());
			verify(orderFacade, never()).getReadableOrderList(any(), any(Customer.class), anyInt(), anyInt(), any());
		}
	}
}
