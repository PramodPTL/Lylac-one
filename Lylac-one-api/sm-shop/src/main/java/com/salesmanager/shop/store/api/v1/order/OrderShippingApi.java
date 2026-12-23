package com.salesmanager.shop.store.api.v1.order;

import java.security.Principal;
import java.util.List;
import java.util.Locale;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;

import com.salesmanager.core.business.services.catalog.pricing.PricingService;
import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.business.services.reference.country.CountryService;
import com.salesmanager.core.model.common.Delivery;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.country.Country;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.core.model.shipping.ShippingOption;
import com.salesmanager.core.model.shipping.ShippingQuote;
import com.salesmanager.core.model.shipping.ShippingSummary;
import com.salesmanager.core.model.shoppingcart.ShoppingCart;
import com.salesmanager.shop.model.customer.address.AddressLocation;
import com.salesmanager.shop.model.order.shipping.ReadableShippingSummary;
import com.salesmanager.shop.populator.order.ReadableShippingSummaryPopulator;
import com.salesmanager.shop.store.controller.order.facade.OrderFacade;
import com.salesmanager.shop.store.controller.shoppingCart.facade.ShoppingCartFacade;
import com.salesmanager.shop.utils.LabelUtils;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;

@Controller
@RequestMapping("/api/v1")
@Tag(name = "Shipping Quotes and Calculation resource (Shipping Api)")
public class OrderShippingApi {

  @Inject private com.salesmanager.shop.store.facade.shoppingCart.CartAccess cartAccess;

  private static final Logger LOGGER = LoggerFactory.getLogger(OrderShippingApi.class);

  @Inject private CustomerService customerService;

  @Inject private OrderFacade orderFacade;

  @Inject private ShoppingCartFacade shoppingCartFacade;

  @Inject private LabelUtils messages;

  @Inject private PricingService pricingService;
  
  @Inject private CountryService countryService;

  /**
   * Get shipping quote for a given shopping cart
   *
   * @param id
   * @param request
   * @param response
   * @return
   * @throws Exception
   */
  @RequestMapping(
      value = {"/auth/cart/{code}/shipping"},
      method = RequestMethod.GET)
  @ResponseBody
  @Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
  public ReadableShippingSummary shipping(
      @PathVariable final String code,
      @Parameter(hidden = true) MerchantStore merchantStore,
      @Parameter(hidden = true) Language language,
      HttpServletRequest request,
      HttpServletResponse response) {

    Principal principal = request.getUserPrincipal();
    Customer customer = principal == null ? null : customerService.getByNick(principal.getName());
    if (customer == null) {
      throw new com.salesmanager.shop.store.api.exception.UnauthorizedException("Customer not authorized");
    }
    // An unowned cart or the caller's own, open (ADR 0042); refused before anything else runs.
    cartAccess.require(merchantStore, code, customer, true);

    try {
      Locale locale = request.getLocale();
      ShoppingCart cart = shoppingCartFacade.getShoppingCartModel(code, merchantStore);

      ShippingQuote quote = orderFacade.getShippingQuote(customer, cart, merchantStore, language);

      ShippingSummary summary = orderFacade.getShippingSummary(quote, merchantStore, language);

      ReadableShippingSummary shippingSummary = new ReadableShippingSummary();
      ReadableShippingSummaryPopulator populator = new ReadableShippingSummaryPopulator();
      populator.setPricingService(pricingService);
      populator.populate(summary, shippingSummary, merchantStore, language);

      List<ShippingOption> options = quote.getShippingOptions();

      if (!CollectionUtils.isEmpty(options)) {

        for (ShippingOption shipOption : options) {

          StringBuilder moduleName = new StringBuilder();
          moduleName.append("module.shipping.").append(shipOption.getShippingModuleCode());

          String carrier =
              messages.getMessage(
                  moduleName.toString(), new String[] {merchantStore.getStorename()}, locale);

          String note = messages.getMessage(moduleName.append(".note").toString(), locale, "");

          shipOption.setDescription(carrier);
          shipOption.setNote(note);

          // option name
          if (!StringUtils.isBlank(shipOption.getOptionCode())) {
            // try to get the translate
            StringBuilder optionCodeBuilder = new StringBuilder();
            try {

              optionCodeBuilder
                  .append("module.shipping.")
                  .append(shipOption.getShippingModuleCode());
              String optionName = messages.getMessage(optionCodeBuilder.toString(), locale);
              shipOption.setOptionName(optionName);
            } catch (Exception e) { // label not found
              LOGGER.warn("No shipping code found for " + optionCodeBuilder.toString());
            }
          }
        }

        shippingSummary.setShippingOptions(options);
      }

      return shippingSummary;

    } catch (Exception e) {
      LOGGER.error("Error while getting shipping quote", e);
      try {
        response.sendError(503, "Error while getting shipping quote" + e.getMessage());
      } catch (Exception ignore) {
      }
      return null;
    }
  }

  /**
   * Get shipping quote based on postal code
   * @param code
   * @param address
   * @param merchantStore
   * @param language
   * @param request
   * @param response
   * @return
   * @throws Exception
   */
  @RequestMapping(
      value = {"/cart/{code}/shipping"},
      method = RequestMethod.POST)
  @ResponseBody
  @Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
  public ReadableShippingSummary shipping(
      @PathVariable final String code,
      @RequestBody AddressLocation address,
      @Parameter(hidden = true) MerchantStore merchantStore,
      @Parameter(hidden = true) Language language,
      HttpServletRequest request,
      HttpServletResponse response)
      throws Exception {

    cartAccess.publicCart(merchantStore, code, true);
    try {
      Locale locale = request.getLocale();

      ShoppingCart cart = shoppingCartFacade.getShoppingCartModel(code, merchantStore);

      
      Delivery addr = new Delivery();
      addr.setPostalCode(address.getPostalCode());

      Country c = countryService.getByCode(address.getCountryCode());
      
      if(c==null) {
    	c = merchantStore.getCountry();
      }
      addr.setCountry(c);

      
      Customer temp = new Customer();
      temp.setAnonymous(true);
      temp.setDelivery(addr);
      
      ShippingQuote quote = orderFacade.getShippingQuote(temp, cart, merchantStore, language);

      ShippingSummary summary = orderFacade.getShippingSummary(quote, merchantStore, language);

      ReadableShippingSummary shippingSummary = new ReadableShippingSummary();
      ReadableShippingSummaryPopulator populator = new ReadableShippingSummaryPopulator();
      populator.setPricingService(pricingService);
      populator.populate(summary, shippingSummary, merchantStore, language);

      List<ShippingOption> options = quote.getShippingOptions();

      if (!CollectionUtils.isEmpty(options)) {

        for (ShippingOption shipOption : options) {

          StringBuilder moduleName = new StringBuilder();
          moduleName.append("module.shipping.").append(shipOption.getShippingModuleCode());

          String carrier =
              messages.getMessage(
                  moduleName.toString(), new String[] {merchantStore.getStorename()}, locale);

          String note = messages.getMessage(moduleName.append(".note").toString(), locale, "");

          shipOption.setDescription(carrier);
          shipOption.setNote(note);

          // option name
          if (!StringUtils.isBlank(shipOption.getOptionCode())) {
            // try to get the translate
            StringBuilder optionCodeBuilder = new StringBuilder();
            try {

              optionCodeBuilder
                  .append("module.shipping.")
                  .append(shipOption.getShippingModuleCode());
              String optionName = messages.getMessage(optionCodeBuilder.toString(), new String[]{merchantStore.getStorename()},locale);
              shipOption.setOptionName(optionName);
            } catch (Exception e) { // label not found
              LOGGER.warn("No shipping code found for " + optionCodeBuilder.toString());
            }
          }
        }

        shippingSummary.setShippingOptions(options);
      }

      return shippingSummary;

    } catch (Exception e) {
      LOGGER.error("Error while getting shipping quote", e);
      try {
        response.sendError(503, "Error while getting shipping quote" + e.getMessage());
      } catch (Exception ignore) {
      }
      return null;
    }
  }
}
