package com.salesmanager.shop.store.api.v1.payment;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.payments.PaymentService;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.core.model.system.IntegrationConfiguration;
import com.salesmanager.core.model.system.IntegrationModule;
import com.salesmanager.shop.model.order.transaction.ReadablePaymentMethod;
import com.salesmanager.shop.model.system.IntegrationModuleConfiguration;
import com.salesmanager.shop.model.system.IntegrationModuleSummaryEntity;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;
import com.salesmanager.shop.store.api.exception.ServiceRuntimeException;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * REST controller for managing payment module configurations.
 * This API handles listing available payment modules, retrieving module details,
 * and saving payment integration configurations.
 * Note: For actual payment processing during checkout, see the Order API.
 * 
 * @author carlsamson
 */
@RestController
@RequestMapping(value = "/api/v1")
@Tag(name = "Payment api")
public class PaymentApi {

	private static final Logger LOGGER = LoggerFactory.getLogger(PaymentApi.class);

	@Autowired
	private PaymentService paymentService;

	/**
	 * Get a list of all available payment modules for the store.
	 * Also identifies which modules are currently configured and active.
	 * 
	 * @param merchantStore The current merchant store
	 * @param language The request language
	 * @return A list of payment module summaries
	 */
	/**
	 * The payment methods the store accepts at checkout: its configured, active payment modules
	 * (plan module 5.3, ADR 0008). Public, so a guest checkout can show them; it returns no
	 * module settings or keys. The storefront sends the chosen code as payment.paymentModule.
	 */
	@GetMapping("/payment/methods")
	@Operation(summary = "Payment methods the store accepts at checkout")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")) })
	public List<ReadablePaymentMethod> acceptedPaymentMethods(@Parameter(hidden = true) MerchantStore merchantStore) {
		try {
			return paymentService.getAcceptedPaymentMethods(merchantStore).stream()
					.filter(m -> m.getPaymentType() != null)
					.map(m -> {
						ReadablePaymentMethod method = new ReadablePaymentMethod();
						method.setCode(m.getPaymentMethodCode());
						method.setPaymentType(m.getPaymentType().name());
						method.setDefaultSelected(m.isDefaultSelected());
						return method;
					})
					.sorted(java.util.Comparator.comparing(ReadablePaymentMethod::getCode))
					.collect(Collectors.toList());
		} catch (ServiceException e) {
			LOGGER.error("Error getting accepted payment methods", e);
			throw new ServiceRuntimeException("Error getting accepted payment methods", e);
		}
	}

	@GetMapping("/private/modules/payment")
	@Operation(summary = "List list of payment modules", description = "Requires administration access")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")) })
	public List<IntegrationModuleSummaryEntity> paymentModules(
			@Parameter(hidden = true) MerchantStore merchantStore,
			@Parameter(hidden = true) Language language) {

		try {
			List<IntegrationModule> modules = paymentService.getPaymentMethods(merchantStore);

			// configured modules
			Map<String, IntegrationConfiguration> configuredModules = paymentService
					.getPaymentModulesConfigured(merchantStore);
			return modules.stream().map(m -> integrationModule(m, configuredModules)).collect(Collectors.toList());

		} catch (ServiceException e) {
			LOGGER.error("Error getting payment modules", e);
			throw new ServiceRuntimeException("Error getting payment modules", e);
		}

	}

	/**
	 * Configures and saves a payment module integration.
	 * Updates the active status, default selection, integration keys, and options.
	 * 
	 * @param configuration The configuration details to save
	 * @param merchantStore The current merchant store
	 */
	@PostMapping(value = "/private/modules/payment")
	public void configure(
			@RequestBody IntegrationModuleConfiguration configuration,
			@Parameter(hidden = true) MerchantStore merchantStore) {
		
		try {
			
			List<IntegrationModule> modules = paymentService.getPaymentMethods(merchantStore);
			
		    Map<String, IntegrationModule> map = modules.stream()
		    	      .collect(Collectors.toMap(IntegrationModule::getCode, module -> module));
		    
		    IntegrationModule config = map.get(configuration.getCode());

			if (config == null) {
				throw new ResourceNotFoundException("Payment module [" + configuration.getCode() + "] not found");
			}
			
			Map<String, IntegrationConfiguration> configuredModules = paymentService
					.getPaymentModulesConfigured(merchantStore);
			
			IntegrationConfiguration integrationConfiguration = configuredModules.get(configuration.getCode());
			
			if(integrationConfiguration == null) {
				integrationConfiguration = new IntegrationConfiguration();
				integrationConfiguration.setModuleCode(configuration.getCode());
			}


			integrationConfiguration.setActive(configuration.isActive());
			integrationConfiguration.setDefaultSelected(configuration.isDefaultSelected());
			integrationConfiguration.setIntegrationKeys(configuration.getIntegrationKeys());
			integrationConfiguration.setIntegrationOptions(configuration.getIntegrationOptions());

			
			paymentService.savePaymentModuleConfiguration(integrationConfiguration, merchantStore);
		} catch (ServiceException e) {
			LOGGER.error("Error getting payment modules", e);
			throw new ServiceRuntimeException("Error saving payment module", e);
		}

	}

	/**
	 * Retrieve detailed configuration for a specific merchant payment module.
	 * Includes both module metadata and its current integration configuration if it exists.
	 * 
	 * @param code The payment module code
	 * @param merchantStore The current merchant store
	 * @param language The request language
	 * @return The detailed integration module configuration
	 */
	@GetMapping("/private/modules/payment/{code}")
	@Operation(summary = "Payment module by code")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")) })
	public IntegrationModuleConfiguration paymentModule(@PathVariable String code,
			@Parameter(hidden = true) MerchantStore merchantStore, @Parameter(hidden = true) Language language) {

		try {
			
			// get module
			IntegrationModule integrationModule = paymentService.getPaymentMethodByCode(merchantStore, code);
			if (integrationModule == null) {
				throw new ResourceNotFoundException("Payment module [" + code + "] not found");
			}
			
			IntegrationModuleConfiguration returnConfig = new IntegrationModuleConfiguration();
			returnConfig.setConfigurable(integrationModule.getConfigurable());
			returnConfig.setActive(false);
			returnConfig.setDefaultSelected(false);
			returnConfig.setCode(code);
			
			

			// configured modules
			IntegrationConfiguration config = paymentService.getPaymentConfiguration(code, merchantStore);
			
			if(config == null) {
				return returnConfig;
			}


			/**
			 * Build return object for now this is a read copy
			 */

			
			returnConfig.setActive(config.isActive());
			returnConfig.setDefaultSelected(config.isDefaultSelected());
			returnConfig.setCode(code);
			returnConfig.setIntegrationKeys(config.getIntegrationKeys());
			returnConfig.setIntegrationOptions(config.getIntegrationOptions());

			return returnConfig;

		} catch (ServiceException e) {
			LOGGER.error("Error getting payment module [" + code + "]", e);
			throw new ServiceRuntimeException("Error getting payment module [" + code + "]", e);
		}

	}

	/**
	 * Maps an IntegrationModule and its configured state into a summary entity for the API response.
	 * 
	 * @param module The base integration module
	 * @param configuredModules The map of currently configured modules for the store
	 * @return A summary entity containing configuration and active status
	 */
	private IntegrationModuleSummaryEntity integrationModule(IntegrationModule module,
			Map<String, IntegrationConfiguration> configuredModules) {

		IntegrationModuleSummaryEntity readable = null;
		readable = new IntegrationModuleSummaryEntity();

		readable.setCode(module.getCode());
		readable.setImage(module.getImage());
		readable.setBinaryImage(module.getBinaryImage());
		//readable.setRequiredKeys(module.getConfigurables());
		readable.setConfigurable(module.getConfigurable());
		if (configuredModules.containsKey(module.getCode())) {
			readable.setConfigured(true);
			if(configuredModules.get(module.getCode()).isActive()) {
				readable.setActive(true);
			}
		}
		return readable;

	}

}
