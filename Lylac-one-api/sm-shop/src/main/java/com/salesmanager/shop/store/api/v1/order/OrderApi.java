package com.salesmanager.shop.store.api.v1.order;

import com.salesmanager.shop.store.api.exception.ConflictException;
import java.util.Arrays;

import com.salesmanager.core.business.services.customer.CustomerStoreService;
import com.salesmanager.core.model.customer.CustomerStore.LinkSource;
import java.security.Principal;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import com.salesmanager.core.business.services.order.OrderService;
import com.salesmanager.core.business.services.order.invoice.OnlineOrderInvoiceLookup;
import com.salesmanager.core.business.services.order.CustomerCancelPolicy;
import com.salesmanager.shop.model.order.PersistableOrderCancel;
import org.springframework.web.bind.annotation.PostMapping;
import com.salesmanager.shop.model.order.ReadableOrderDocument;
import java.util.Optional;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import com.salesmanager.core.model.order.orderstatus.OrderStatus;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.shop.store.api.exception.RestApiException;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import com.salesmanager.core.business.utils.Validate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.business.services.shoppingcart.ShoppingCartService;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.business.services.merchant.StoreAvailability;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.order.OrderCriteria;
import com.salesmanager.core.model.order.OrderListSort;
import com.salesmanager.core.model.common.CriteriaOrderBy;
import com.salesmanager.shop.store.api.ListParams;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.core.model.shoppingcart.ShoppingCart;
import com.salesmanager.shop.constants.Constants;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.model.customer.ReadableCustomer;
import com.salesmanager.shop.model.order.v0.ReadableOrder;
import com.salesmanager.shop.model.order.v0.ReadableOrderList;
import com.salesmanager.shop.model.order.v1.PersistableAnonymousOrder;
import com.salesmanager.shop.model.order.v1.PersistableOrder;
import com.salesmanager.shop.model.order.v1.ReadableOrderConfirmation;
import com.salesmanager.shop.populator.customer.ReadableCustomerPopulator;
import com.salesmanager.shop.store.api.exception.GenericRuntimeException;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;
import com.salesmanager.shop.store.api.exception.UnauthorizedException;
import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.shipping.delivery.DeliveryUnavailableException;
import com.salesmanager.shop.store.api.exception.ServiceRuntimeException;
import com.salesmanager.shop.store.controller.customer.facade.CustomerFacade;
import com.salesmanager.shop.store.controller.order.facade.OrderFacade;
import com.salesmanager.shop.store.facade.shophistory.ShopHistoryFacade;
import com.salesmanager.shop.store.security.services.CredentialsException;
import com.salesmanager.shop.store.security.services.CredentialsService;
import com.salesmanager.shop.utils.AuthorizationUtils;
import com.salesmanager.shop.utils.LocaleUtils;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * REST Controller for managing orders in the Lylac One commerce platform.
 *
 * Provides API endpoints for creating, retrieving, and updating orders.
 * Interacts with OrderFacade, CustomerFacade, and ShoppingCartService to 
 * orchestrate the order flow and checkout process.
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Ordering api (Order Flow Api)")
public class OrderApi {

	private static final Logger LOGGER = LoggerFactory.getLogger(OrderApi.class);

	/** The offer an order used (storefront plan R3). */
	@Inject
	private com.salesmanager.shop.store.facade.storefront.OrderOfferView orderOffers;

	@Inject
	private com.salesmanager.shop.store.facade.storefront.StoreReviewFacade storeReviews;

	@Inject
	private CustomerService customerService;

	@Inject
	private com.salesmanager.core.business.services.customer.CustomerAddressService customerAddressService;

	@Inject
	private com.salesmanager.shop.store.facade.shoppingCart.CartAccess cartAccess;

	@Inject
	private CustomerStoreService customerStoreService;

	@Inject
	private ShopHistoryFacade shopHistoryFacade;

	@Inject
	private OrderFacade orderFacade;

	@Inject
	private OrderService orderService;

	@Inject
	private MerchantStoreService merchantStoreService;

	/** The ERP's invoices of online orders (customer frontend 4.2); absent without lylac-erp. */
	@Autowired(required = false)
	private OnlineOrderInvoiceLookup invoiceLookup;

	@Inject
	private com.salesmanager.shop.store.controller.order.facade.v1.OrderFacade orderFacadeV1;

	@Inject
	private ShoppingCartService shoppingCartService;

	@Autowired
	private CustomerFacade customerFacade;

	@Autowired
	private CustomerFacade customerFacadev1; //v1 version

	@Inject
	private AuthorizationUtils authorizationUtils;

	@Inject
	private CredentialsService credentialsService;

	private static final String DEFAULT_ORDER_LIST_COUNT = "25";

	/**
	 * Get a list of orders for a given customer accept request parameter
	 * 'start' start index for count accept request parameter 'max' maximum
	 * number count, otherwise returns all Used for administrators
	 *
	 * @param response
	 * @return
	 * @throws Exception
	 */
	@RequestMapping(value = { "/private/orders/customers/{id}" }, method = RequestMethod.GET)
	@ResponseStatus(HttpStatus.OK)
	@ResponseBody
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
	public ReadableOrderList list(@PathVariable final Long id,
			@RequestParam(value = "start", required = false) Integer start,
			@RequestParam(value = "page", required = false) Integer page,
			@RequestParam(value = "count", required = false) Integer count, @Parameter(hidden = true) MerchantStore merchantStore,
			@Parameter(hidden = true) Language language, HttpServletResponse response) throws Exception {

		Customer customer = customerService.getById(id);

		// a customer who never used this store is reported as not found (ADR 0017)
		if (customer == null || !customerStoreService.isLinked(customer, merchantStore)) {
			LOGGER.error("Customer is null for id " + id);
			response.sendError(404, "Customer is null for id " + id);
			return null;
		}

		// Lylac-One (ADR 0050): count is 1 to 200 (default 100); start stays a row offset, and page
		// (counted from 0) may be sent instead of it.
		count = ListParams.count(count, null, 100);
		if (start == null) {
			start = ListParams.page(page) * count;
		}
		start = Math.max(0, start);

		ReadableCustomer readableCustomer = new ReadableCustomer();
		ReadableCustomerPopulator customerPopulator = new ReadableCustomerPopulator();
		customerPopulator.populate(customer, readableCustomer, merchantStore, language);

		ReadableOrderList returnList = orderFacade.getReadableOrderList(merchantStore, customer, start, count,
				language);

		List<ReadableOrder> orders = returnList.getOrders();

		if (!CollectionUtils.isEmpty(orders)) {
			for (ReadableOrder order : orders) {
				order.setCustomer(readableCustomer);
			}
		}

		return returnList;
	}

	/**
	 * List orders for authenticated customers
	 *
	 * @param start
	 * @param count
	 * @param request
	 * @param response
	 * @return
	 * @throws Exception
	 */
	@RequestMapping(value = { "/auth/orders" }, method = RequestMethod.GET)
	@ResponseStatus(HttpStatus.OK)
	@ResponseBody
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
	public ReadableOrderList list(@RequestParam(value = "page", required = false) Integer page,
			@RequestParam(value = "count", required = false) Integer count, @Parameter(hidden = true) MerchantStore merchantStore,
			@Parameter(hidden = true) Language language, HttpServletRequest request, HttpServletResponse response) throws Exception {

		Principal principal = request.getUserPrincipal();
		String userName = principal.getName();

		Customer customer = customerService.getByNick(userName);

		if (customer == null) {
			response.sendError(401, "Error while listing orders, customer not authorized");
			return null;
		}

		// page is a page number (from 0) and count its size, 1 to 100 (default 100); the facade takes
		// a row offset (customer frontend release 0: page used to be taken as the offset).
		int size = count == null || count <= 0 ? 100 : Math.min(count, 100);
		int start = Math.max(page == null ? 0 : page, 0) * size;

		ReadableCustomer readableCustomer = new ReadableCustomer();
		ReadableCustomerPopulator customerPopulator = new ReadableCustomerPopulator();
		customerPopulator.populate(customer, readableCustomer, merchantStore, language);

		ReadableOrderList returnList = orderFacade.getReadableOrderList(merchantStore, customer, start, size, language);

		if (returnList == null) {
			returnList = new ReadableOrderList();
		}

		List<ReadableOrder> orders = returnList.getOrders();
		if (!CollectionUtils.isEmpty(orders)) {
			for (ReadableOrder order : orders) {
				order.setCustomer(readableCustomer);
			}
		}
		return returnList;
	}

	/**
	 * This method returns list of all the orders for a store.This is not
	 * bound to any specific stores and will get list of all the orders
	 * available for this instance
	 *
	 * @param start
	 * @param count
	 * @return List of orders
	 * @throws Exception
	 */
	@RequestMapping(value = { "/private/orders" }, method = RequestMethod.GET)
	@ResponseStatus(HttpStatus.OK)
	@ResponseBody
	public ReadableOrderList list(
			@RequestParam(value = "count", required = false) Integer count,
			@RequestParam(value = "page", required = false, defaultValue = "0") Integer page,
			@RequestParam(value = "name", required = false) String name,
			@RequestParam(value = "id", required = false) Long id,
			@RequestParam(value = "status", required = false) String status,
			@RequestParam(value = "phone", required = false) String phone,
			@RequestParam(value = "email", required = false) String email,
			@RequestParam(value = "size", required = false) Integer size,
			@RequestParam(value = "sort", required = false) String sort,
			@RequestParam(value = "direction", required = false) String direction,
			@RequestParam(value = "from", required = false) String from,
			@RequestParam(value = "to", required = false) String to,
			@Parameter(hidden = true) MerchantStore merchantStore,
			@Parameter(hidden = true) Language language) {

		// Lylac-One (ADR 0050): paged in SQL, sorted by a whitelisted field, filtered by the days
		// placed (both days included); a status the store does not know is a 400.
		OrderCriteria orderCriteria = new OrderCriteria();
		orderCriteria.setPageSize(ListParams.count(count, size, Integer.parseInt(DEFAULT_ORDER_LIST_COUNT)));
		orderCriteria.setStartPage(ListParams.page(page));
		orderCriteria.setSort(ListParams.sort(sort, OrderListSort.class, null));
		orderCriteria.setOrderBy(ListParams.direction(direction, CriteriaOrderBy.DESC));
		orderCriteria.setPlacedFrom(ListParams.day(from, 0, "from"));
		orderCriteria.setPlacedBefore(ListParams.day(to, 1, "to"));
		if (StringUtils.isNotBlank(status)) {
			try {
				OrderStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
			} catch (IllegalArgumentException e) {
				throw new RestApiException(ListParams.FILTER_ERROR, "status is not an order status");
			}
		}

		orderCriteria.setCustomerName(name);
		orderCriteria.setCustomerPhone(phone);
		orderCriteria.setStatus(status);
		orderCriteria.setEmail(email);
		orderCriteria.setId(id);


		String user = authorizationUtils.authenticatedUser();
		authorizationUtils.authorizeUser(user, Stream.of(Constants.GROUP_SUPERADMIN, Constants.GROUP_ADMIN,
				Constants.GROUP_ADMIN_ORDER, Constants.GROUP_ADMIN_RETAILER).collect(Collectors.toList()), merchantStore);

		ReadableOrderList orders = orderFacade.getReadableOrderList(orderCriteria, merchantStore);


		return orders;

	}

	/**
	 * Order details
	 * @param id
	 * @param merchantStore
	 * @param language
	 * @return
	 */
	@RequestMapping(value = { "/private/orders/{id}" }, method = RequestMethod.GET)
	@ResponseStatus(HttpStatus.OK)
	@ResponseBody
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
	public ReadableOrder get(
			@PathVariable final Long id,
			@Parameter(hidden = true) MerchantStore merchantStore,
			@Parameter(hidden = true) Language language) {

		String user = authorizationUtils.authenticatedUser();
		authorizationUtils.authorizeUser(user, Stream.of(Constants.GROUP_SUPERADMIN, Constants.GROUP_ADMIN,
				Constants.GROUP_ADMIN_ORDER, Constants.GROUP_ADMIN_RETAILER).collect(Collectors.toList()), merchantStore);


		ReadableOrder order = orderFacade.getReadableOrder(id, merchantStore, language);

		return order;
	}

	/**
	 * Get a given order by id
	 *
	 * @param id
	 * @param request
	 * @param response
	 * @return
	 * @throws Exception
	 */
	/**
	 * The signed-in customer's orders from every store, newest first. Each order carries the store
	 * it was placed at ({@code store.code}, {@code store.name}). {@code /auth/orders} still lists
	 * the request store's orders only (plan module 3.5, ADR 0017).
	 */
	@GetMapping("/auth/customer/orders")
	@ResponseStatus(HttpStatus.OK)
	@Operation(summary = "Lists the signed-in customer's orders from every store")
	@Parameters({ @Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
	public ReadableOrderList listAllStores(@RequestParam(value = "page", required = false, defaultValue = "0") int page,
			@RequestParam(value = "count", required = false, defaultValue = "20") int count,
			@Parameter(description = "Comma-separated order statuses to keep, e.g. ORDERED,PROCESSED")
			@RequestParam(value = "status", required = false) String status,
			@Parameter(description = "A store code: only the caller's orders at that pharmacy. Named pharmacy, not store, because every storefront call carries ?store=.")
			@RequestParam(value = "pharmacy", required = false) String pharmacy,
			@Parameter(hidden = true) Language language, Principal principal) throws Exception {
		Customer customer = principal == null ? null : customerService.getByNick(principal.getName());
		if (customer == null) {
			throw new UnauthorizedException("Customer not authorized");
		}
		// Filters only narrow the caller's own orders (customer frontend 4a); an unknown pharmacy
		// code is an empty list, never an error, so it says nothing about which stores exist.
		java.util.Set<OrderStatus> statuses = parseStatuses(status);
		MerchantStore pharmacyStore = null;
		if (StringUtils.isNotBlank(pharmacy)) {
			pharmacyStore = merchantStoreService.getByCode(pharmacy.trim());
			if (pharmacyStore == null) {
				ReadableOrderList empty = new ReadableOrderList();
				empty.setRecordsTotal(0);
				empty.setTotalPages(0);
				return empty;
			}
		}
		return orderFacade.getReadableOrderListOfCustomer(customer, page, count, statuses, pharmacyStore, language);
	}

	private static java.util.Set<OrderStatus> parseStatuses(String status) {
		java.util.Set<OrderStatus> statuses = java.util.EnumSet.noneOf(OrderStatus.class);
		if (StringUtils.isBlank(status)) {
			return statuses;
		}
		for (String part : status.split(",")) {
			String value = part.trim().toUpperCase(java.util.Locale.ROOT);
			if (value.isEmpty()) {
				continue;
			}
			try {
				statuses.add(OrderStatus.valueOf(value));
			} catch (IllegalArgumentException e) {
				throw new RestApiException("Unknown order status: " + value);
			}
		}
		return statuses;
	}

	@RequestMapping(value = { "/auth/orders/{id}" }, method = RequestMethod.GET)
	@ResponseStatus(HttpStatus.OK)
	@ResponseBody
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
	public ReadableOrder getOrder(@PathVariable final Long id, @Parameter(hidden = true) MerchantStore merchantStore,
			@Parameter(hidden = true) Language language, HttpServletRequest request, HttpServletResponse response) throws Exception {
		Principal principal = request.getUserPrincipal();
		String userName = principal.getName();

		Customer customer = customerService.getByNick(userName);

		if (customer == null) {
			response.sendError(401, "Error while performing checkout customer not authorized");
			return null;
		}

		com.salesmanager.core.model.order.Order model = ownOrder(id, merchantStore, customer);
		ReadableOrder order = orderFacade.getReadableOrder(id, merchantStore, language);
		addDocuments(order, model, merchantStore);
		if (order != null) {
			// the offer the order used, and each line's share of it (storefront plan R3)
			order.setOffer(orderOffers.offer(model));
			orderOffers.addLineDiscounts(model, order.getProducts());
			// what the customer can review for it (storefront plan R4); null while reviews are off
			order.setReview(storeReviews.orderReview(merchantStore, model, language));
		}
		return order;
	}

	/**
	 * The order, when it is the caller's: one 404 for "no such order", "another store's" and "another
	 * customer's", and an order with no customer id is never shown (customer frontend release 0: the
	 * check used to be skipped when the order's customer had no id). The check reads the order row
	 * itself (store-scoped), before anything of the order is read out.
	 */
	private com.salesmanager.core.model.order.Order ownOrder(Long id, MerchantStore store, Customer customer)
			throws ServiceException {
		com.salesmanager.core.model.order.Order model = orderService.getOrder(id, store);
		if (model == null || model.getCustomerId() == null || customer == null
				|| !model.getCustomerId().equals(customer.getId())) {
			throw new ResourceNotFoundException("Order not found with id " + id);
		}
		return model;
	}

	/** The invoice and credit note state of the customer's order (4.2, N3); nothing for a store off the ERP. */
	private void addDocuments(ReadableOrder order, com.salesmanager.core.model.order.Order model, MerchantStore store) {
		if (order == null || invoiceLookup == null) {
			return;
		}
		List<OnlineOrderInvoiceLookup.Issued> issued = invoiceLookup.issued(model, store);
		Optional<OnlineOrderInvoiceLookup.Issued> invoice = issued.stream()
				.filter(d -> d.kind() == OnlineOrderInvoiceLookup.Kind.INVOICE).findFirst();
		if (invoice.isPresent()) {
			order.setInvoice(new ReadableOrderDocument(true, invoice.get().number(), String.valueOf(invoice.get().date())));
		} else if (invoiceLookup.issuesInvoices(store)) {
			order.setInvoice(new ReadableOrderDocument(false, null, null));
		}
		issued.stream().filter(d -> d.kind() == OnlineOrderInvoiceLookup.Kind.CREDIT_NOTE).findFirst()
				.ifPresent(d -> order.setCreditNote(new ReadableOrderDocument(true, d.number(), String.valueOf(d.date()))));
	}

	/**
	 * The customer cancels their own order (customer frontend 4.3): only while it is placed (D6), with
	 * an optional reason from the short list (D8). 404 when it is not theirs or not at this store, 409
	 * when it can no longer be cancelled (the pharmacy has moved it on, or it is already cancelled),
	 * 400 for an unknown reason or a note over 200 characters.
	 */
	@PostMapping("/auth/orders/{id}/cancel")
	@Operation(summary = "The signed-in customer cancels their own order while it is still placed")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
	public ReadableOrder cancel(@PathVariable final Long id, @RequestBody(required = false) PersistableOrderCancel body,
			@Parameter(hidden = true) MerchantStore merchantStore, @Parameter(hidden = true) Language language,
			HttpServletRequest request) throws Exception {
		Principal principal = request.getUserPrincipal();
		Customer customer = principal == null ? null : customerService.getByNick(principal.getName());
		if (customer == null) {
			throw new UnauthorizedException("Customer not authorized");
		}
		Optional<CustomerCancelPolicy.Reason> reason;
		String note;
		try {
			reason = CustomerCancelPolicy.reason(body == null ? null : body.getReason());
			note = CustomerCancelPolicy.note(reason, body == null ? null : body.getNote());
		} catch (IllegalArgumentException e) {
			throw new RestApiException(e.getMessage());
		}
		com.salesmanager.core.model.order.Order model = ownOrder(id, merchantStore, customer);
		try {
			orderService.cancelByCustomer(model, reason, note, merchantStore);
		} catch (ServiceException e) {
			if (e.getExceptionType() == ServiceException.EXCEPTION_VALIDATION) {
				throw new ConflictException(e.getMessage());
			}
			throw new ServiceRuntimeException("The order could not be cancelled", e);
		}
		ReadableOrder order = orderFacade.getReadableOrder(id, merchantStore, language);
		addDocuments(order, orderService.getOrder(id, merchantStore), merchantStore);
		return order;
	}

	@GetMapping("/auth/orders/{id}/invoice")
	@Operation(summary = "The GST invoice of the signed-in customer's own order, as issued (PDF)")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")) })
	public ResponseEntity<byte[]> invoice(@PathVariable final Long id, @Parameter(hidden = true) MerchantStore merchantStore,
			HttpServletRequest request) throws Exception {
		return document(id, merchantStore, request, OnlineOrderInvoiceLookup.Kind.INVOICE, "invoice");
	}

	@GetMapping("/auth/orders/{id}/credit-note")
	@Operation(summary = "The credit note of the signed-in customer's own cancelled order, as issued (PDF)")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")) })
	public ResponseEntity<byte[]> creditNote(@PathVariable final Long id, @Parameter(hidden = true) MerchantStore merchantStore,
			HttpServletRequest request) throws Exception {
		return document(id, merchantStore, request, OnlineOrderInvoiceLookup.Kind.CREDIT_NOTE, "credit-note");
	}

	/**
	 * One 404 for an order that is missing, another store's or another customer's, a store not on the
	 * ERP and a document not issued yet. The document is found from the checked order, never from an id.
	 */
	private ResponseEntity<byte[]> document(Long id, MerchantStore store, HttpServletRequest request,
			OnlineOrderInvoiceLookup.Kind kind, String prefix) throws Exception {
		Principal principal = request.getUserPrincipal();
		Customer customer = principal == null ? null : customerService.getByNick(principal.getName());
		if (customer == null) {
			throw new UnauthorizedException("Customer not authorized");
		}
		com.salesmanager.core.model.order.Order model = ownOrder(id, store, customer);
		OnlineOrderInvoiceLookup.Pdf pdf = (invoiceLookup == null ? Optional.<OnlineOrderInvoiceLookup.Pdf>empty()
				: invoiceLookup.pdf(model, store, kind))
				.orElseThrow(() -> new ResourceNotFoundException("No document for order " + id));
		return ResponseEntity.ok()
				.contentType(MediaType.APPLICATION_PDF)
				.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
						.filename(prefix + "-" + safeFileName(pdf.number()) + ".pdf").build().toString())
				.cacheControl(CacheControl.noStore())
				.header("X-Content-Type-Options", "nosniff")
				.body(pdf.content());
	}

	/** A document number as a file name part: letters, digits, dashes and underscores only. */
	static String safeFileName(String number) {
		String clean = number == null ? "" : number.replaceAll("[^A-Za-z0-9_-]+", "-").replaceAll("^-+|-+$", "");
		return clean.isEmpty() ? "document" : clean.substring(0, Math.min(clean.length(), 60));
	}

	/**
	 * Action for performing a checkout on a given shopping cart
	 *
	 * @param id
	 * @param order
	 * @param request
	 * @param response
	 * @return
	 * @throws Exception
	 */
	@RequestMapping(value = { "/auth/cart/{code}/checkout" }, method = RequestMethod.POST)
	@ResponseStatus(HttpStatus.OK)
	@ResponseBody
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
	public ReadableOrderConfirmation checkout(
			@PathVariable final String code, //shopping cart
			@Valid @RequestBody PersistableOrder order, // order
			@Parameter(hidden = true) MerchantStore merchantStore,
			@Parameter(hidden = true) Language language,
			HttpServletRequest request,
			HttpServletResponse response, Locale locale) throws Exception {

		try {
			Principal principal = request.getUserPrincipal();
			String userName = principal.getName();

			Customer customer = customerService.getByNick(userName);

			if (customer == null) {
				response.sendError(401, "Error while performing checkout customer not authorized");
				return null;
			}

			// An unowned cart or the caller's own, open (ADR 0042); checked before the cart is read.
			cartAccess.require(merchantStore, code, customer, true);
			ShoppingCart cart = shoppingCartService.getByCode(code, merchantStore);
			if (cart == null) {
				throw new ResourceNotFoundException("Cart code " + code + " does not exist");
			}

			requireOpenCart(cart);
			requireStoreTakingOrders(merchantStore);
			// A saved address chosen at checkout must be the customer's own (ADR 0041); any other id
			// answers 404 and no order is made.
			if (order.getDeliveryAddressId() != null
					&& customerAddressService.get(customer.getId(), order.getDeliveryAddressId()).isEmpty()) {
				throw new ResourceNotFoundException("Delivery address not found");
			}
			order.setShoppingCartId(cart.getId());
			order.setCustomerId(customer.getId());//That is an existing customer purchasing

			Order modelOrder = orderFacade.processOrder(order, customer, merchantStore, language, locale);
			Long orderId = modelOrder.getId();
			modelOrder.setId(orderId);
			// Ordering at a store links the account to it (ADR 0017).
			customerStoreService.link(customer, merchantStore, LinkSource.ORDER);
			// The order is committed: this never throws (ADR 0025). The guest checkout below does
			// not record, because a guest's customer row is not flagged anonymous.
			shopHistoryFacade.recordOrder(customer, merchantStore, orderId);


			ReadableOrderConfirmation confirmation = orderFacadeV1.orderConfirmation(modelOrder, customer, merchantStore, language);
			// the offer the order used (storefront plan R3)
			confirmation.setOffer(orderOffers.offer(modelOrder));
			orderOffers.addLineDiscounts(modelOrder, confirmation.getProducts());
			return confirmation;



		} catch (Exception e) {
			if (e instanceof ConflictException) {
				throw (ConflictException) e;
			}
			refuseOffer(e);
			refuseSecondOrder(e);
			refuseRequestProblem(e);
			LOGGER.error("Error while processing checkout", e);
			String delivery = deliveryProblem(e);
			if (delivery != null) {
				throw new ServiceRuntimeException("400", delivery);
			}
			try {
				String stock = stockProblem(e);
				if (stock != null) {
					response.sendError(400, stock);
					return null;
				}
				response.sendError(503, "Error while processing checkout " + e.getMessage());
			} catch (Exception ignore) {
			}
			return null;
		}
	}

	/**
	 * Main checkout resource that will complete the order flow
	 * @param code
	 * @param order
	 * @param merchantStore
	 * @param language
	 * @return
	 */
	@RequestMapping(value = { "/cart/{code}/checkout" }, method = RequestMethod.POST)
	@ResponseStatus(HttpStatus.OK)
	@ResponseBody
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
	public ReadableOrderConfirmation checkout(
			@PathVariable final String code,//shopping cart
			@Valid @RequestBody PersistableAnonymousOrder order,//order
			@Parameter(hidden = true) MerchantStore merchantStore,
			@Parameter(hidden = true) Language language) {

		Validate.notNull(order.getCustomer(), "Customer must not be null");


		ShoppingCart cart;
		try {
			// A guest reaches unowned open carts only (ADR 0042).
			cartAccess.publicCart(merchantStore, code, true);
			cart = shoppingCartService.getByCode(code, merchantStore);

			if (cart == null) {
				throw new ResourceNotFoundException("Cart code " + code + " does not exist");
			}

			requireOpenCart(cart);
			requireStoreTakingOrders(merchantStore);

			//security password validation
			PersistableCustomer presistableCustomer = order.getCustomer();
			if(!StringUtils.isBlank(presistableCustomer.getPassword())) { //validate customer password
				credentialsService.validateCredentials(presistableCustomer.getPassword(), presistableCustomer.getRepeatPassword(), merchantStore, language);
			}

			// A guest is a new customer record, never an existing one named by the request.
			presistableCustomer.setId(null);
			Customer customer = new Customer();
			customer = customerFacade.populateCustomerModel(customer, order.getCustomer(), merchantStore, language);

			if(!StringUtils.isBlank(presistableCustomer.getPassword())) {
				//check if customer already exist
				customer.setAnonymous(false);
				customer.setNick(customer.getEmailAddress()); //username
				if(customerFacadev1.checkIfUserExists(customer.getNick(),  merchantStore)) {
					//409 Conflict
					throw new GenericRuntimeException("409", "Customer with email [" + customer.getEmailAddress() + "] is already registered");
				}
			}


			order.setShoppingCartId(cart.getId());

			Order modelOrder = orderFacade.processOrder(order, customer, merchantStore, language,
					LocaleUtils.getLocale(language));
			Long orderId = modelOrder.getId();
			customerStoreService.link(customer, merchantStore, LinkSource.ORDER);
			//populate order confirmation
			order.setId(orderId);
			// set customer id
			order.getCustomer().setId(modelOrder.getCustomerId());

			ReadableOrderConfirmation confirmation = orderFacadeV1.orderConfirmation(modelOrder, customer, merchantStore, language);
			// the offer the order used (storefront plan R3)
			confirmation.setOffer(orderOffers.offer(modelOrder));
			orderOffers.addLineDiscounts(modelOrder, confirmation.getProducts());
			return confirmation;


		} catch (Exception e) {
			if (e instanceof ConflictException) {
				throw (ConflictException) e;
			}
			refuseOffer(e);
			refuseSecondOrder(e);
			refuseRequestProblem(e);
			if(e instanceof CredentialsException) {
				throw new GenericRuntimeException("412","Credentials creation Failed [" + e.getMessage() + "]");
			}
			String delivery = deliveryProblem(e);
			if (delivery != null) {
				throw new ServiceRuntimeException("400", delivery);
			}
			String stock = stockProblem(e);
			if (stock != null) {
				throw new ServiceRuntimeException(stock, e);
			}
			String message = e.getMessage();
			if(StringUtils.isBlank(message)) {//exception type
				message = "APP-BACKEND";
				if(e.getCause() instanceof com.salesmanager.core.modules.integration.IntegrationException) {
					message = "Integration problen occured to complete order";
				}
			}
			throw new ServiceRuntimeException("Error during checkout [" + message + "]", e);
		}

	}

	/**
	 * Updates the customer information associated with a specific order.
	 * Requires administrative privileges.
	 *
	 * @param id The ID of the order to update
	 * @param orderCustomer The new customer information to apply to the order
	 * @param merchantStore The current merchant store
	 * @param language The current language
	 */
	@RequestMapping(value = { "/private/orders/{id}/customer" }, method = RequestMethod.PATCH)
	@ResponseStatus(HttpStatus.OK)
	@ResponseBody
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
	public void updateOrderCustomer(
			@PathVariable final Long id,
			@Valid @RequestBody PersistableCustomer orderCustomer,
			@Parameter(hidden = true) MerchantStore merchantStore,
			@Parameter(hidden = true) Language language) {

		String user = authorizationUtils.authenticatedUser();
		authorizationUtils.authorizeUser(user, Stream.of(Constants.GROUP_SUPERADMIN, Constants.GROUP_ADMIN,
				Constants.GROUP_ADMIN_ORDER, Constants.GROUP_ADMIN_RETAILER).collect(Collectors.toList()), merchantStore);


		orderFacade.updateOrderCustomre(id, orderCustomer, merchantStore);
		return;
	}

	/**
	 * Updates the status of a specific order.
	 * Requires administrative privileges.
	 *
	 * @param id The ID of the order to update
	 * @param status The new status to apply to the order
	 * @param merchantStore The current merchant store
	 * @param language The current language
	 */
	@RequestMapping(value = { "/private/orders/{id}/status" }, method = RequestMethod.PUT)
	@ResponseStatus(HttpStatus.OK)
	@ResponseBody
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
	public void updateOrderStatus(
			@PathVariable final Long id,
			@Valid @RequestBody String status,
			@Parameter(hidden = true) MerchantStore merchantStore,
			@Parameter(hidden = true) Language language) {

		String user = authorizationUtils.authenticatedUser();
		authorizationUtils.authorizeUser(user, Stream.of(Constants.GROUP_SUPERADMIN, Constants.GROUP_ADMIN,
				Constants.GROUP_ADMIN_ORDER, Constants.GROUP_ADMIN_RETAILER).collect(Collectors.toList()), merchantStore);

		Order order = orderService.getOrder(id, merchantStore);
		if (order == null) {
			throw new GenericRuntimeException("412", "Order not found [" + id + "]");
		}

		OrderStatus statusEnum = parseStatus(status);

		orderFacade.updateOrderStatus(order, statusEnum, merchantStore);
		return;
	}

	/**
	 * The status in the request body: the bare name (PROCESSED) or a JSON string ("PROCESSED"),
	 * in any case. An unknown name is answered with 400 and the names that exist.
	 */
	static OrderStatus parseStatus(String body) {
		String name = body == null ? "" : body.trim();
		if (name.length() >= 2 && name.startsWith("\"") && name.endsWith("\"")) {
			name = name.substring(1, name.length() - 1).trim();
		}
		try {
			return OrderStatus.valueOf(name.toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			throw new ServiceRuntimeException("400", "Unknown order status [" + name + "]. Known statuses: "
					+ Arrays.toString(OrderStatus.values()));
		}
	}

	/**
	 * The shopper-facing message when a checkout failed for lack of stock (plan module 6.3),
	 * else null. The order service throws EXCEPTION_INVENTORY_MISMATCH; the facade wraps it.
	 */
	/** The customer's words for a delivery or pickup the store cannot do (ADR 0020), else null. */
	static String deliveryProblem(Throwable e) {
		for (Throwable t = e; t != null; t = t.getCause()) {
			if (t instanceof DeliveryUnavailableException) {
				return t.getMessage();
			}
			if (t.getCause() == t) {
				break;
			}
		}
		return null;
	}

	static String stockProblem(Throwable e) {
		for (Throwable t = e; t != null; t = t.getCause()) {
			if (t instanceof ServiceException se
					&& se.getExceptionType() == ServiceException.EXCEPTION_INVENTORY_MISMATCH) {
				return "Not enough stock for an item in your cart. Please lower the quantity and try again.";
			}
			if (t.getCause() == t) {
				break;
			}
		}
		return null;
	}

	/** A second checkout of the same cart that arrived together with the first one (BE-15). */
	private static void refuseSecondOrder(Throwable e) {
		for (Throwable t = e; t != null; t = t.getCause()) {
			if (t instanceof ServiceException se
					&& se.getExceptionType() == ServiceException.EXCEPTION_CART_ALREADY_ORDERED) {
				throw new ConflictException("This cart has already been ordered");
			}
			if (t.getCause() == t) {
				break;
			}
		}
	}

	/**
	 * A pharmacy that has stopped taking orders (profile "accepting orders" off) or is not active
	 * keeps its storefront, but no new order may be placed there (QA-BUG-001).
	 */
	static void requireStoreTakingOrders(MerchantStore store) {
		boolean open = StoreAvailability.of(store)
				.map(availability -> availability == StoreAvailability.Availability.ACTIVE)
				.orElse(false);
		if (!open) {
			throw new ConflictException("This pharmacy is not taking orders right now");
		}
	}

	/**
	 * Mistakes in the checkout request answer 404 or 400 with a message for the customer, not 503
	 * (QA-BUG-004): an unknown cart (or one of another store), a total that no longer matches the
	 * cart, or a product removed since it was added.
	 */
	/**
	 * An offer that stopped working, or whose last use another order took, refuses the order with
	 * 409, its code (such as OFFER_USED_UP) and the reason (storefront plan §9.2).
	 */
	static void refuseOffer(Throwable e) {
		for (Throwable t = e; t != null; t = t.getCause()) {
			if (t instanceof com.salesmanager.core.business.exception.OfferRefusedException offer) {
				throw new ConflictException(offer.getErrorCode(), offer.getMessage());
			}
			if (t.getCause() == t) {
				break;
			}
		}
	}

	static void refuseRequestProblem(Throwable e) {
		for (Throwable t = e; t != null; t = t.getCause()) {
			if (t instanceof ResourceNotFoundException notFound) {
				throw notFound;
			}
			String message = t.getMessage();
			if (message != null && message.startsWith("Payment.amount does not match")) {
				throw new ServiceRuntimeException("400",
						"The order total has changed. Please review your cart and try again.");
			}
			if (message != null && message.startsWith("Cannot get product with sku")) {
				throw new ServiceRuntimeException("400",
						"An item in your cart is no longer available. Please remove it and try again.");
			}
			if (t.getCause() == t) {
				break;
			}
		}
	}

	/** A cart is checked out once; a second request would order and take stock again (system audit BE-2). */
	private static void requireOpenCart(ShoppingCart cart) {
		if (cart.getOrderId() != null && cart.getOrderId() > 0) {
			throw new ConflictException("This cart has already been ordered");
		}
	}

}
