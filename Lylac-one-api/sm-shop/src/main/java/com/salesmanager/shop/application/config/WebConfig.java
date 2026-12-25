package com.salesmanager.shop.application.config;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.webmvc.autoconfigure.WebMvcRegistrations;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.Errors;
import org.springframework.validation.Validator;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.salesmanager.shop.store.api.filter.StorefrontStoreParamInterceptor;


@Configuration
public class WebConfig implements WebMvcConfigurer {

	@Autowired
	private MerchantStoreArgumentResolver merchantStoreArgumentResolver;

	@Autowired
	private LanguageArgumentResolver languageArgumentResolver;

	/**
	 * When set to true, the {@link StorefrontStoreParamInterceptor} enforces that
	 * public storefront API calls include an explicit {@code ?store=} parameter.
	 *
	 * Set to {@code false} during local development if you want the DEFAULT fallback.
	 * Default: true (safe for production multi-pharmacy deployments).
	 */
	@Value("${lylac.storefront.enforce-store-param:true}")
	private boolean enforceStorefrontStoreParam;

	/**
	 * Spring Framework 6 no longer matches "/path/" to a "/path" mapping by default, and Framework 7
	 * removed the setting ({@code setUseTrailingSlashMatch}) that kept the Spring 5 behaviour.
	 * {@link TrailingSlashMatchHandlerMapping} keeps it (no API contract change).
	 */
	@Bean
	public WebMvcRegistrations trailingSlashMatchRegistrations() {
		return new WebMvcRegistrations() {
			@Override
			public RequestMappingHandlerMapping getRequestMappingHandlerMapping() {
				return new TrailingSlashMatchHandlerMapping();
			}
		};
	}

	/**
	 * Up to B2 no Bean Validation provider was on the classpath, so Spring MVC's default validator
	 * (OptionalValidatorFactoryBean) was a no-op and {@code @Valid} request bodies were never validated.
	 * Spring 6.1+ additionally runs method validation for {@code @Valid} array/collection parameters
	 * whenever the MVC validator is a jakarta Validator, and that fails with "No target Validator set"
	 * when there is no provider. A plain Spring Validator keeps the B2 behaviour (no validation) explicitly.
	 * Enabling request validation is a separate, owner-approved change.
	 */
	@Override
	public Validator getValidator() {
		return new Validator() {
			@Override
			public boolean supports(Class<?> clazz) {
				return true;
			}

			@Override
			public void validate(Object target, Errors errors) {
				// intentionally no validation (unchanged from B2)
			}
		};
	}

	@Override
	public void addArgumentResolvers(List<HandlerMethodArgumentResolver> argumentResolvers) {
		argumentResolvers.add(merchantStoreArgumentResolver);
		argumentResolvers.add(languageArgumentResolver);
	}

	/**
	 * Register the storefront store-param guard interceptor.
	 * Lylac One: enforces multi-pharmacy isolation on public endpoints.
	 */
	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		if (enforceStorefrontStoreParam) {
			registry.addInterceptor(new StorefrontStoreParamInterceptor())
					.addPathPatterns(
							"/api/v1/products",
							"/api/v1/products/**",
							"/api/v1/product/**",
							"/api/v1/category",
							"/api/v1/category/**",
							"/api/v1/search",
							"/api/v1/search/**",
							"/api/v1/store/offers",
							"/api/v1/store/reviews",
							"/api/v1/store/events"
					)
					// Admin management endpoints are exempt
					.excludePathPatterns(
							"/api/v*/private/**",
							"/api/v*/auth/**"
					);
		}
	}

}
