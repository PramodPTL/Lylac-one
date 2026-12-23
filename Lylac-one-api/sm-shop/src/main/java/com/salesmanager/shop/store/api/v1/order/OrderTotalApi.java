package com.salesmanager.shop.store.api.v1.order;

import java.security.Principal;
import java.util.ArrayList;
import java.util.List;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import com.salesmanager.core.business.services.catalog.pricing.PricingService;
import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.business.services.order.OrderService;
import com.salesmanager.core.business.services.shipping.ShippingQuoteService;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.OrderSummary;
import com.salesmanager.core.model.order.OrderTotalSummary;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.core.model.shipping.ShippingSummary;
import com.salesmanager.core.model.shoppingcart.ShoppingCart;
import com.salesmanager.core.model.shoppingcart.ShoppingCartItem;
import com.salesmanager.shop.model.order.ReadableOrderTotalSummary;
import com.salesmanager.shop.model.order.delivery.ReadableDeliveryOptions;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;
import com.salesmanager.shop.store.controller.order.facade.StoreDeliveryFacade;
import com.salesmanager.shop.populator.order.ReadableOrderSummaryPopulator;
import com.salesmanager.shop.store.controller.shoppingCart.facade.ShoppingCartFacade;
import com.salesmanager.shop.utils.LabelUtils;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;

@Controller
@RequestMapping("/api/v1")
@Tag(name = "Order Total calculation for a given shopping cart (Order Total Api)")
public class OrderTotalApi {

  @Inject private ShoppingCartFacade shoppingCartFacade;

  @Inject private LabelUtils messages;

  @Inject private PricingService pricingService;

  @Inject private CustomerService customerService;

  @Inject private ShippingQuoteService shippingQuoteService;

  @Inject private OrderService orderService;

  @Inject private StoreDeliveryFacade storeDeliveryFacade;

  @Inject private com.salesmanager.shop.store.facade.shoppingCart.CartAccess cartAccess;

  private static final Logger LOGGER = LoggerFactory.getLogger(OrderTotalApi.class);

  /**
   * This service calculates order total for a given shopping cart This method takes in
   * consideration any applicable sales tax An optional request parameter accepts a quote id that
   * was received using shipping api
   *
   * @param quote
   * @param request
   * @param response
   * @return
   * @throws Exception
   */
  @RequestMapping(
      value = {"/auth/cart/{id}/total"},
      method = RequestMethod.GET)
  @ResponseBody
  @Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
  public ReadableOrderTotalSummary payment(
      @PathVariable final Long id,
      @RequestParam(value = "quote", required = false) Long quote,
      @Parameter(hidden = true) MerchantStore merchantStore,
      @Parameter(hidden = true) Language language,
      HttpServletRequest request,
      HttpServletResponse response) {

    Principal principal = request.getUserPrincipal();
    Customer customer = principal == null ? null : customerService.getByNick(principal.getName());
    if (customer == null) {
      throw new com.salesmanager.shop.store.api.exception.UnauthorizedException("Customer not authorized");
    }
    // Loaded at the request's store; an unowned cart or the caller's own, open (ADR 0042).
    cartAccess.requireById(merchantStore, id, customer, true);

    try {
      ShoppingCart shoppingCart = shoppingCartFacade.getShoppingCartModel(id, merchantStore);

      ShippingSummary shippingSummary = null;

      // get shipping quote if asked for
      if (quote != null) {
        shippingSummary = shippingQuoteService.getShippingSummary(quote, merchantStore);
      }

      OrderTotalSummary orderTotalSummary = null;

      OrderSummary orderSummary = new OrderSummary();
      orderSummary.setShippingSummary(shippingSummary);
      List<ShoppingCartItem> itemsSet =
          new ArrayList<ShoppingCartItem>(shoppingCart.getLineItems());
      orderSummary.setProducts(itemsSet);

      orderTotalSummary =
          orderService.caculateOrderTotal(orderSummary, customer, merchantStore, language);

      ReadableOrderTotalSummary returnSummary = new ReadableOrderTotalSummary();
      ReadableOrderSummaryPopulator populator = new ReadableOrderSummaryPopulator();
      populator.setMessages(messages);
      populator.setPricingService(pricingService);
      populator.populate(orderTotalSummary, returnSummary, merchantStore, language);

      return returnSummary;

    } catch (Exception e) {
      LOGGER.error("Error while calculating order summary", e);
      try {
        response.sendError(503, "Error while calculating order summary " + e.getMessage());
      } catch (Exception ignore) {
      }
      return null;
    }
  }

  /**
   * Public api
   * @param id
   * @param quote
   * @param merchantStore
   * @param language
   * @param response
   * @return
   */
  @RequestMapping(
      value = {"/cart/{code}/total"},
      method = RequestMethod.GET)
  @ResponseBody
  @Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
  public ReadableOrderTotalSummary calculateTotal(
      @PathVariable final String code,
      @RequestParam(value = "quote", required = false) Long quote,
      @Parameter(hidden = true) MerchantStore merchantStore,
      @Parameter(hidden = true) Language language,//possible postal code, province and country
      HttpServletResponse response) {

    cartAccess.publicCart(merchantStore, code, true);
    try {
      ShoppingCart shoppingCart = shoppingCartFacade.getShoppingCartModel(code, merchantStore);

      ShippingSummary shippingSummary = null;

      // get shipping quote if asked for
      if (quote != null) {
        shippingSummary = shippingQuoteService.getShippingSummary(quote, merchantStore);
      }

      OrderTotalSummary orderTotalSummary = null;

      OrderSummary orderSummary = new OrderSummary();
      orderSummary.setShippingSummary(shippingSummary);
      List<ShoppingCartItem> itemsSet =
          new ArrayList<ShoppingCartItem>(shoppingCart.getLineItems());
      orderSummary.setProducts(itemsSet);

      orderTotalSummary = orderService.caculateOrderTotal(orderSummary, merchantStore, language);

      ReadableOrderTotalSummary returnSummary = new ReadableOrderTotalSummary();
      ReadableOrderSummaryPopulator populator = new ReadableOrderSummaryPopulator();
      populator.setMessages(messages);
      populator.setPricingService(pricingService);
      populator.populate(orderTotalSummary, returnSummary, merchantStore, language);

      return returnSummary;

    } catch (Exception e) {
      LOGGER.error("Error while calculating order summary", e);
      try {
        response.sendError(503, "Error while calculating order summary " + e.getMessage());
      } catch (Exception ignore) {
      }
      return null;
    }
  }

  /**
   * Delivery and pickup for a cart, priced from the store's delivery settings (ADR 0020). Public,
   * like the cart. With {@code configured} false the store has no delivery settings and checkout
   * takes the cart total as before.
   */
  @RequestMapping(value = {"/cart/{code}/delivery"}, method = RequestMethod.GET)
  @ResponseBody
  @Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
  public ReadableDeliveryOptions deliveryOptions(
      @PathVariable final String code,
      @RequestParam(value = "postalCode", required = false) String postalCode,
      @Parameter(hidden = true) MerchantStore merchantStore,
      @Parameter(hidden = true) Language language) throws Exception {
    cartAccess.publicCart(merchantStore, code, true);
    return deliveryOptionsFor(code, postalCode, merchantStore, language);
  }

  /** The same for the signed-in customer's own cart, or an unowned one (ADR 0042, Phase 2b). */
  @RequestMapping(value = {"/auth/cart/{code}/delivery"}, method = RequestMethod.GET)
  @ResponseBody
  @Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
  public ReadableDeliveryOptions authDeliveryOptions(
      @PathVariable final String code,
      @RequestParam(value = "postalCode", required = false) String postalCode,
      @Parameter(hidden = true) MerchantStore merchantStore,
      @Parameter(hidden = true) Language language,
      HttpServletRequest request) throws Exception {
    Principal principal = request.getUserPrincipal();
    Customer customer = principal == null ? null : customerService.getByNick(principal.getName());
    if (customer == null) {
      throw new com.salesmanager.shop.store.api.exception.UnauthorizedException("Customer not authorized");
    }
    cartAccess.require(merchantStore, code, customer, true);
    return deliveryOptionsFor(code, postalCode, merchantStore, language);
  }

  private ReadableDeliveryOptions deliveryOptionsFor(String code, String postalCode, MerchantStore merchantStore,
      Language language) throws Exception {
    ShoppingCart cart = shoppingCartFacade.getShoppingCartModel(code, merchantStore);
    if (cart == null) {
      throw new ResourceNotFoundException("Cart code " + code + " does not exist");
    }
    return storeDeliveryFacade.options(merchantStore, cart, postalCode, language);
  }
}
