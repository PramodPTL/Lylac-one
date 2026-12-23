package com.salesmanager.test.shop.integration.customer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.core.business.services.catalog.product.ProductService;
import com.salesmanager.core.business.services.catalog.product.type.ProductTypeService;
import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.order.OrderService;
import com.salesmanager.core.business.services.reference.country.CountryService;
import com.salesmanager.core.business.services.reference.currency.CurrencyService;
import com.salesmanager.core.business.services.reference.language.LanguageService;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.availability.ProductAvailability;
import com.salesmanager.core.model.catalog.product.description.ProductDescription;
import com.salesmanager.core.model.catalog.product.price.ProductPrice;
import com.salesmanager.core.model.catalog.product.price.ProductPriceDescription;
import com.salesmanager.core.model.catalog.product.type.ProductType;
import com.salesmanager.core.model.common.Billing;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.customer.CustomerGender;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.order.orderproduct.OrderProduct;
import com.salesmanager.core.model.order.orderstatus.OrderStatus;
import com.salesmanager.core.model.payments.PaymentType;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.model.customer.address.Address;
import com.salesmanager.shop.store.security.AuthenticationRequest;
import com.salesmanager.shop.store.security.AuthenticationResponse;
import com.salesmanager.test.shop.common.ServicesTestSupport;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Customer frontend 6.5, master plan §11: "Buy again" counts only the caller's own orders at the
 * request store in the last 12 months, leaves out cancelled and refunded orders and products no
 * longer sold, and ranks by how many orders held the product, then by the latest.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class FrequentProductsIntegrationTest extends ServicesTestSupport {

	private static final String PASSWORD = "Again1pass";
	private static final ObjectMapper JSON = new ObjectMapper();

	@Autowired private CustomerService customerService;
	@Autowired private MerchantStoreService merchantStoreService;
	@Autowired private OrderService orderService;
	@Autowired private ProductService productService;
	@Autowired private ProductTypeService productTypeService;
	@Autowired private LanguageService languageService;
	@Autowired private CurrencyService currencyService;
	@Autowired private CountryService countryService;

	@Test
	void buyAgainCountsOnlyTheCallersOrdersAtThisStore() throws Exception {
		ensureStoreB();
		MerchantStore storeA = merchantStoreService.getByCode(STORE_A);
		MerchantStore storeB = merchantStoreService.getByCode(STORE_B);
		String email = register();
		Customer buyer = customerService.getByNick(email);
		Customer other = customerService.getByNick(register());

		Product often = product(storeA, true);
		Product once = product(storeA, true);
		Product recent = product(storeA, true);
		Product hidden = product(storeA, false);
		Product cancelledOnly = product(storeA, true);
		Product old = product(storeA, true);
		Product othersFavourite = product(storeA, true);
		Product atB = product(storeB, true);

		Instant now = Instant.now();
		order(buyer, storeA, OrderStatus.DELIVERED, now.minus(40, ChronoUnit.DAYS), often, once);
		order(buyer, storeA, OrderStatus.DELIVERED, now.minus(20, ChronoUnit.DAYS), often);
		order(buyer, storeA, OrderStatus.PROCESSED, now.minus(2, ChronoUnit.DAYS), often, recent, hidden);
		order(buyer, storeA, OrderStatus.CANCELED, now.minus(1, ChronoUnit.DAYS), cancelledOnly, once);
		order(buyer, storeA, OrderStatus.REFUNDED, now.minus(1, ChronoUnit.DAYS), cancelledOnly);
		order(buyer, storeA, OrderStatus.DELIVERED, now.minus(400, ChronoUnit.DAYS), old);
		order(buyer, storeB, OrderStatus.DELIVERED, now.minus(3, ChronoUnit.DAYS), atB);
		for (int i = 0; i < 3; i++) {
			order(other, storeA, OrderStatus.DELIVERED, now.minus(5, ChronoUnit.DAYS), othersFavourite);
		}

		HttpHeaders auth = bearer(email);
		JsonNode atA = get("/api/v1/auth/customer/frequent-products?store=" + STORE_A, auth);
		List<String> seen = new ArrayList<>();
		for (JsonNode item : atA) {
			seen.add(item.get("product").get("sku").asText() + "x" + item.get("timesOrdered").asInt());
		}
		// often (3 orders), then recent and once (1 order each; recent was bought later)
		assertEquals(List.of(often.getSku() + "x3", recent.getSku() + "x1", once.getSku() + "x1"), seen);
		assertEquals(localDateFor(now.minus(2, ChronoUnit.DAYS)), atA.get(1).get("lastOrdered").asText());

		JsonNode limited = get("/api/v1/auth/customer/frequent-products?store=" + STORE_A + "&count=1", auth);
		assertEquals(1, limited.size());

		JsonNode atStoreB = get("/api/v1/auth/customer/frequent-products?store=" + STORE_B, auth);
		assertEquals(1, atStoreB.size());
		assertEquals(atB.getSku(), atStoreB.get(0).get("product").get("sku").asText());

		assertEquals(HttpStatus.BAD_REQUEST, call("/api/v1/auth/customer/frequent-products?store=" + STORE_A + "&count=0", auth).getStatusCode());
		assertEquals(HttpStatus.BAD_REQUEST, call("/api/v1/auth/customer/frequent-products?store=" + STORE_A + "&count=21", auth).getStatusCode());
		assertEquals(HttpStatus.UNAUTHORIZED, call("/api/v1/auth/customer/frequent-products?store=" + STORE_A, new HttpHeaders()).getStatusCode());
	}

	private static String localDateFor(Instant at) {
		return java.time.LocalDate.ofInstant(at, java.time.ZoneId.systemDefault()).toString();
	}

	private void order(Customer customer, MerchantStore store, OrderStatus status, Instant purchased, Product... lines)
			throws Exception {
		Billing billing = new Billing();
		billing.setFirstName("Again");
		billing.setLastName("Buyer");
		billing.setCountry(countryService.getByCode("IN"));
		Order order = new Order();
		order.setMerchant(store);
		order.setCustomerId(customer.getId());
		order.setCustomerEmailAddress("again@orders.test");
		order.setCurrency(currencyService.getByCode("INR") != null ? currencyService.getByCode("INR") : store.getCurrency());
		order.setCurrencyValue(BigDecimal.ONE);
		order.setDatePurchased(Date.from(purchased));
		order.setLastModified(new Date());
		order.setStatus(status);
		order.setPaymentType(PaymentType.MONEYORDER);
		order.setPaymentModuleCode("moneyorder");
		order.setTotal(new BigDecimal("10.00"));
		order.setBilling(billing);
		for (Product product : lines) {
			OrderProduct line = new OrderProduct();
			line.setSku(product.getSku());
			line.setProductName("Again " + product.getSku());
			line.setProductQuantity(1);
			line.setOneTimeCharge(new BigDecimal("10.00"));
			line.setOrder(order);
			order.getOrderProducts().add(line);
		}
		orderService.create(order);
	}

	private Product product(MerchantStore store, boolean available) throws Exception {
		Language en = languageService.getByCode("en");
		String sku = "AGN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
		Product product = new Product();
		product.setSku(sku);
		product.setMerchantStore(store);
		product.setType(productTypeService.getProductType(ProductType.GENERAL_TYPE));
		product.setAvailable(available);
		product.setDateAvailable(new Date());
		ProductDescription description = new ProductDescription();
		description.setName("Again " + sku);
		description.setLanguage(en);
		description.setProduct(product);
		product.getDescriptions().add(description);
		ProductAvailability availability = new ProductAvailability();
		availability.setProductDateAvailable(new Date());
		availability.setProductQuantity(10);
		availability.setRegion("*");
		availability.setAvailable(true);
		availability.setProduct(product);
		availability.setMerchantStore(store);
		ProductPrice price = new ProductPrice();
		price.setDefaultPrice(true);
		price.setProductPriceAmount(new BigDecimal("10.00"));
		price.setProductAvailability(availability);
		ProductPriceDescription priceDescription = new ProductPriceDescription();
		priceDescription.setName("Base price");
		priceDescription.setProductPrice(price);
		priceDescription.setLanguage(en);
		price.getDescriptions().add(priceDescription);
		availability.getPrices().add(price);
		product.getAvailabilities().add(availability);
		productService.saveProduct(product);
		return product;
	}

	private ResponseEntity<String> call(String path, HttpHeaders auth) {
		return testRestTemplate.exchange(path, HttpMethod.GET, new HttpEntity<>(auth), String.class);
	}

	private JsonNode get(String path, HttpHeaders auth) throws Exception {
		ResponseEntity<String> response = call(path, auth);
		assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
		return JSON.readTree(response.getBody());
	}

	private HttpHeaders bearer(String email) {
		ResponseEntity<AuthenticationResponse> login = testRestTemplate.postForEntity("/api/v1/customer/login?store=" + STORE_A,
				new HttpEntity<>(new AuthenticationRequest(email, PASSWORD)), AuthenticationResponse.class);
		assertEquals(HttpStatus.OK, login.getStatusCode());
		HttpHeaders headers = new HttpHeaders();
		headers.set("Authorization", "Bearer " + login.getBody().getToken());
		return headers;
	}

	private String register() {
		String email = "ag-" + UUID.randomUUID().toString().substring(0, 8) + "@again.test";
		PersistableCustomer customer = new PersistableCustomer();
		customer.setEmailAddress(email);
		customer.setUserName(email);
		customer.setPassword(PASSWORD);
		customer.setGender(CustomerGender.M.name());
		customer.setLanguage("en");
		Address billing = new Address();
		billing.setFirstName("Again");
		billing.setLastName("Buyer");
		billing.setCountry("IN");
		customer.setBilling(billing);
		customer.setStoreCode(STORE_A);
		ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/register?store=" + STORE_A,
				new HttpEntity<>(customer), String.class);
		assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
		return email;
	}
}
