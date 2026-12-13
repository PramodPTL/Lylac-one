package com.salesmanager.shop.application.config;

import static org.springframework.security.web.util.matcher.AntPathRequestMatcher.antMatcher;

import java.util.Arrays;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationEntryPoint;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;

import com.salesmanager.shop.admin.security.UserAuthenticationSuccessHandler;
import com.salesmanager.shop.admin.security.WebUserServices;
import com.salesmanager.shop.store.controller.customer.facade.CustomerFacade;
import com.salesmanager.shop.store.security.AuthenticationTokenFilter;
import com.salesmanager.shop.store.security.ServicesAuthenticationSuccessHandler;
import com.salesmanager.shop.store.security.admin.JWTAdminAuthenticationProvider;
import com.salesmanager.shop.store.security.admin.JWTAdminServicesImpl;
import com.salesmanager.shop.store.security.services.CredentialsService;
import com.salesmanager.shop.store.security.services.CredentialsServiceImpl;

/**
 * Main entry point for security - admin - customer - auth - private - services
 *
 * Spring Security 6: one {@link SecurityFilterChain} bean per former
 * WebSecurityConfigurerAdapter, same order, paths, rules, entry points and filters.
 * Each chain keeps its own {@link AuthenticationManager}, built as the adapter's
 * {@code configure(AuthenticationManagerBuilder)} built it.
 * Paths use {@code AntPathRequestMatcher}, the matcher the adapters used.
 *
 * @author dur9213
 *
 */
@Configuration
@EnableWebSecurity
public class MultipleEntryPointsSecurityConfig {

	private static final String API_VERSION = "/api/v*";

	@Bean
	public AuthenticationTokenFilter authenticationTokenFilter() {
		return new AuthenticationTokenFilter();
	}

	@Bean
	public CredentialsService credentialsService() {
		return new CredentialsServiceImpl();
	}

	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	@Bean
	public UserAuthenticationSuccessHandler userAuthenticationSuccessHandler() {
		return new UserAuthenticationSuccessHandler();
	}

	@Bean
	public ServicesAuthenticationSuccessHandler servicesAuthenticationSuccessHandler() {
		return new ServicesAuthenticationSuccessHandler();
	}

	@Bean
	public CustomerFacade customerFacade() {
		return new com.salesmanager.shop.store.controller.customer.facade.CustomerFacadeImpl();
	}

	/**
	 * Former {@code web.ignoring()} of the shop (order 1) and admin api (order 5) adapters.
	 */
	@Bean
	public WebSecurityCustomizer webSecurityCustomizer() {
		return web -> web.ignoring().requestMatchers(
				antMatcher("/"),
				antMatcher("/error"),
				antMatcher("/resources/**"),
				antMatcher("/static/**"),
				antMatcher("/services/public/**"),
				antMatcher("/swagger-ui.html"));
	}

	/**
	 * DaoAuthenticationProvider as built by {@code AuthenticationManagerBuilder.userDetailsService(...)}
	 * (password encoder = the PasswordEncoder bean).
	 */
	private static DaoAuthenticationProvider daoProvider(UserDetailsService userDetailsService, PasswordEncoder passwordEncoder) {
		DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
		provider.setUserDetailsService(userDetailsService);
		provider.setPasswordEncoder(passwordEncoder);
		return provider;
	}

	/**
	 * shop / customer
	 */
	@Configuration
	public static class CustomerConfiguration {

		@Bean("customerAuthenticationManager")
		public AuthenticationManager customerAuthenticationManager(
				@Qualifier("customerDetailsService") UserDetailsService customerDetailsService,
				PasswordEncoder passwordEncoder) {
			return new ProviderManager(daoProvider(customerDetailsService, passwordEncoder));
		}

		@Bean
		@Order(1)
		public SecurityFilterChain customerSecurityFilterChain(HttpSecurity http,
				@Qualifier("customerAuthenticationManager") AuthenticationManager customerAuthenticationManager)
				throws Exception {
			http
				.securityMatcher(antMatcher("/shop/**"))
				.authenticationManager(customerAuthenticationManager)
				.csrf(csrf -> csrf.disable())
				.authorizeHttpRequests(auth -> auth
					.requestMatchers(antMatcher("/shop/")).permitAll()
					.requestMatchers(antMatcher("/shop/**")).permitAll()
					.requestMatchers(antMatcher("/shop/customer/logon*")).permitAll()
					.requestMatchers(antMatcher("/shop/customer/registration*")).permitAll()
					.requestMatchers(antMatcher("/shop/customer/logout*")).permitAll()
					.requestMatchers(antMatcher("/shop/customer/customLogon*")).permitAll()
					.requestMatchers(antMatcher("/shop/customer/denied*")).permitAll()
					.requestMatchers(antMatcher("/shop/customer/**")).hasRole("AUTH_CUSTOMER")
					.anyRequest().authenticated())
				.httpBasic(basic -> basic.authenticationEntryPoint(shopAuthenticationEntryPoint()))
				.logout(logout -> logout
					.logoutUrl("/shop/customer/logout")
					.logoutSuccessUrl("/shop/")
					.invalidateHttpSession(true)
					.deleteCookies("JSESSIONID")
					.invalidateHttpSession(false))
				.exceptionHandling(ex -> ex.accessDeniedPage("/shop/"));
			return http.build();
		}

		@Bean
		public AuthenticationEntryPoint shopAuthenticationEntryPoint() {
			BasicAuthenticationEntryPoint entryPoint = new BasicAuthenticationEntryPoint();
			entryPoint.setRealmName("shop-realm");
			return entryPoint;
		}

	}

	/**
	 * services api v0
	 *
	 * @deprecated
	 */
	@Deprecated
	@Configuration
	public static class ServicesApiConfiguration {

		@Bean
		@Order(2)
		public SecurityFilterChain servicesSecurityFilterChain(HttpSecurity http,
				WebUserServices userDetailsService,
				PasswordEncoder passwordEncoder,
				ServicesAuthenticationSuccessHandler servicesAuthenticationSuccessHandler) throws Exception {
			http
				.securityMatcher(antMatcher("/services/**"))
				.authenticationManager(new ProviderManager(daoProvider(userDetailsService, passwordEncoder)))
				.csrf(csrf -> csrf.disable())
				.authorizeHttpRequests(auth -> auth
					.requestMatchers(antMatcher("/services/public/**")).permitAll()
					.requestMatchers(antMatcher("/services/private/**")).hasRole("AUTH")
					.anyRequest().authenticated())
				.httpBasic(basic -> basic.authenticationEntryPoint(servicesAuthenticationEntryPoint()))
				.formLogin(form -> form.successHandler(servicesAuthenticationSuccessHandler));
			return http.build();
		}

		@Bean
		public AuthenticationEntryPoint servicesAuthenticationEntryPoint() {
			BasicAuthenticationEntryPoint entryPoint = new BasicAuthenticationEntryPoint();
			entryPoint.setRealmName("rest-customer-realm");
			return entryPoint;
		}

	}

	/*
	 * admin (order 3): was already commented out before Spring Security 6.
	 */

	/**
	 * api - private
	 */
	@Configuration
	public static class UserApiConfiguration {

		@Bean("jwtAdminAuthenticationManager")
		public AuthenticationManager jwtAdminAuthenticationManager(JWTAdminServicesImpl jwtUserDetailsService,
				PasswordEncoder passwordEncoder,
				@Qualifier("authenticationProvider") AuthenticationProvider authenticationProvider) {
			// same provider order as auth.userDetailsService(...).and().authenticationProvider(...)
			return new ProviderManager(Arrays.asList(authenticationProvider, daoProvider(jwtUserDetailsService, passwordEncoder)));
		}

		/**
		 * Admin user api
		 */
		@Bean
		@Order(5)
		public SecurityFilterChain userApiSecurityFilterChain(HttpSecurity http,
				AuthenticationTokenFilter authenticationTokenFilter,
				@Qualifier("jwtAdminAuthenticationManager") AuthenticationManager jwtAdminAuthenticationManager)
				throws Exception {
			http
				.securityMatcher(antMatcher(API_VERSION + "/private/**"))
				.authenticationManager(jwtAdminAuthenticationManager)
				.authorizeHttpRequests(auth -> auth
					.requestMatchers(antMatcher(API_VERSION + "/private/login*")).permitAll()
					.requestMatchers(antMatcher(API_VERSION + "/private/refresh")).permitAll()
					.requestMatchers(antMatcher(HttpMethod.OPTIONS, API_VERSION + "/private/**")).permitAll()
					.requestMatchers(antMatcher(API_VERSION + "/private/**")).hasRole("AUTH")
					.anyRequest().authenticated())
				.httpBasic(basic -> basic.authenticationEntryPoint(apiAdminAuthenticationEntryPoint()))
				.addFilterAfter(authenticationTokenFilter, BasicAuthenticationFilter.class)
				.csrf(csrf -> csrf.disable());
			return http.build();
		}

		/**
		 * Bean name kept. Before Spring Security 6 both the private api and the customer api adapters
		 * declared an "authenticationProvider" bean; with bean overriding the private api one
		 * (JWTAdminAuthenticationProvider) won (checked in the B2 startup log), and only the private
		 * api authentication manager used it.
		 */
		@Bean("authenticationProvider")
		public AuthenticationProvider authenticationProvider(JWTAdminServicesImpl jwtUserDetailsService) {
			JWTAdminAuthenticationProvider provider = new JWTAdminAuthenticationProvider();
			provider.setUserDetailsService(jwtUserDetailsService);
			return provider;
		}

		@Bean
		public AuthenticationEntryPoint apiAdminAuthenticationEntryPoint() {
			BasicAuthenticationEntryPoint entryPoint = new BasicAuthenticationEntryPoint();
			entryPoint.setRealmName("api-admin-realm");
			return entryPoint;
		}

	}

	/**
	 * customer api
	 */
	@Configuration
	public static class CustomeApiConfiguration {

		@Bean("jwtCustomerAuthenticationManager")
		public AuthenticationManager jwtCustomerAuthenticationManager(
				@Qualifier("jwtCustomerDetailsService") UserDetailsService jwtCustomerDetailsService,
				PasswordEncoder passwordEncoder) {
			return new ProviderManager(daoProvider(jwtCustomerDetailsService, passwordEncoder));
		}

		@Bean
		@Order(6)
		public SecurityFilterChain customerApiSecurityFilterChain(HttpSecurity http,
				AuthenticationTokenFilter authenticationTokenFilter,
				@Qualifier("jwtCustomerAuthenticationManager") AuthenticationManager jwtCustomerAuthenticationManager)
				throws Exception {
			http
				.securityMatcher(antMatcher(API_VERSION + "/auth/**"))
				.authenticationManager(jwtCustomerAuthenticationManager)
				.authorizeHttpRequests(auth -> auth
					.requestMatchers(antMatcher(API_VERSION + "/auth/refresh")).permitAll()
					.requestMatchers(antMatcher(API_VERSION + "/auth/login")).permitAll()
					.requestMatchers(antMatcher(API_VERSION + "/auth/register")).permitAll()
					.requestMatchers(antMatcher(HttpMethod.OPTIONS, API_VERSION + "/auth/**")).permitAll()
					.requestMatchers(antMatcher(API_VERSION + "/auth/**")).hasRole("AUTH_CUSTOMER")
					.anyRequest().authenticated())
				.httpBasic(basic -> basic.authenticationEntryPoint(apiCustomerAuthenticationEntryPoint()))
				.csrf(csrf -> csrf.disable())
				.addFilterAfter(authenticationTokenFilter, BasicAuthenticationFilter.class);
			return http.build();
		}

		@Bean
		public AuthenticationEntryPoint apiCustomerAuthenticationEntryPoint() {
			BasicAuthenticationEntryPoint entryPoint = new BasicAuthenticationEntryPoint();
			entryPoint.setRealmName("api-customer-realm");
			return entryPoint;
		}

	}

}
