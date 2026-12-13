package com.salesmanager.test.shop.isolation;

import static com.salesmanager.test.shop.isolation.IsolationFixtures.storeA;
import static com.salesmanager.test.shop.isolation.IsolationFixtures.storeB;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import javax.servlet.http.HttpServletResponse;

import org.junit.Before;
import org.junit.Test;
import org.junit.experimental.runners.Enclosed;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;
import com.salesmanager.shop.store.api.v1.order.OrderApi;
import com.salesmanager.shop.store.controller.customer.facade.CustomerFacadeImpl;
import com.salesmanager.shop.store.controller.order.facade.OrderFacade;

/**
 * Customers are linked to one store today (CUSTOMER.MERCHANT_ID). A store admin
 * must not read, change or delete another store's customer by id.
 */
@RunWith(Enclosed.class)
public class CustomerStoreIsolationTest {

	static Customer customerOfStoreB() {
		Customer customer = new Customer();
		customer.setId(300L);
		customer.setMerchantStore(storeB());
		return customer;
	}

	@RunWith(MockitoJUnitRunner.class)
	public static class AdminCustomerFacade {

		@Mock
		private CustomerService customerService;
		@InjectMocks
		private CustomerFacadeImpl facade;

		@Before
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
			facade.deleteById(300L, storeB());
			verify(customerService).delete(own);
		}
	}

	@RunWith(MockitoJUnitRunner.class)
	public static class OrdersOfACustomer {

		@Mock
		private CustomerService customerService;
		@Mock
		private OrderFacade orderFacade;
		@Mock
		private HttpServletResponse response;
		@InjectMocks
		private OrderApi api;

		@Test
		public void listingOrdersOfAnotherStoresCustomerIsNotFound() throws Exception {
			when(customerService.getById(300L)).thenReturn(customerOfStoreB());

			api.list(300L, null, null, storeA(), null, response);

			verify(response).sendError(eq(404), anyString());
			verify(orderFacade, never()).getReadableOrderList(any(), any(Customer.class), anyInt(), anyInt(), any());
		}
	}
}
