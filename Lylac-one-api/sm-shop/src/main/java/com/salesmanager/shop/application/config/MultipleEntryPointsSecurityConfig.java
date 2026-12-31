package com.salesmanager.shop.application.config;

import static org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher.pathPattern;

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
import org.springframework.http.HttpStatus;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;

import com.salesmanager.shop.admin.security.UserAuthenticationSuccessHandler;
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
 * Paths use {@code PathPatternRequestMatcher}: Spring Security 7 removed {@code AntPathRequestMatcher},
 * the matcher the adapters used. The patterns are unchanged; they use only {@code *} inside a segment
 * and a trailing {@code **}, which both matchers treat the same way.
 *
 * <p>Lylac-One (audit SEC-01): no chain accepts HTTP Basic or a form sign-in. A password is checked
 * only by {@code POST /api/v1/private/login} and {@code POST /api/v1/customer/login} (and the customer
 * auth login), which call the authentication managers below after {@code SignInThrottle} has counted
 * the attempt, so the throttle and the lockout cannot be bypassed. Every other request carries a token
 * or the customer session cookie. A caller with neither still gets 401, without a
 * {@code WWW-Authenticate: Basic} challenge. The deprecated {@code /services/**} v0 chain keeps only
 * its public routes; its private routes answer 403 to everyone.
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
				pathPattern("/"),
				pathPattern("/error"),
				pathPattern("/resources/**"),
				pathPattern("/static/**"),
				pathPattern("/services/public/**"),
				pathPattern("/swagger-ui.html"));
	}

	/**
	 * 401 with no {@code WWW-Authenticate: Basic} challenge, for callers with no token (SEC-01).
	 */
	private static AuthenticationEntryPoint unauthorized() {
		return new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED);
	}

	/**
	 * DaoAuthenticationProvider as built by {@code AuthenticationManagerBuilder.userDetailsService(...)}
	 * (password encoder = the PasswordEncoder bean).
	 */
	private static DaoAuthenticationProvider daoProvider(UserDetailsService userDetailsService, PasswordEncoder passwordEncoder) {
		DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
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
				.securityMatcher(pathPattern("/shop/**"))
				.authenticationManager(customerAuthenticationManager)
				.csrf(csrf -> csrf.disable())
				.authorizeHttpRequests(auth -> auth
					.requestMatchers(pathPattern("/shop/")).permitAll()
					.requestMatchers(pathPattern("/shop/**")).permitAll()
					.requestMatchers(pathPattern("/shop/customer/logon*")).permitAll()
					.requestMatchers(pathPattern("/shop/customer/registration*")).permitAll()
					.requestMatchers(pathPattern("/shop/customer/logout*")).permitAll()
					.requestMatchers(pathPattern("/shop/customer/customLogon*")).permitAll()
					.requestMatchers(pathPattern("/shop/customer/denied*")).permitAll()
					.requestMatchers(pathPattern("/shop/customer/**")).hasRole("AUTH_CUSTOMER")
					.anyRequest().authenticated())
				.exceptionHandling(ex -> ex.authenticationEntryPoint(shopAuthenticationEntryPoint()))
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
			return unauthorized();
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

		/**
		 * SEC-01: the v0 private handlers (module and opt-in admin, which do nothing useful in
		 * Lylac-One) took a password over HTTP Basic or a form with no throttle. They are refused with
		 * 403 for everyone now; the public contact routes stay as they were.
		 */
		@Bean
		@Order(2)
		public SecurityFilterChain servicesSecurityFilterChain(HttpSecurity http) throws Exception {
			http
				.securityMatcher(pathPattern("/services/**"))
				.csrf(csrf -> csrf.disable())
				.authorizeHttpRequests(auth -> auth
					.requestMatchers(pathPattern("/services/public/**")).permitAll()
					.anyRequest().denyAll())
				.exceptionHandling(ex -> ex.authenticationEntryPoint(servicesAuthenticationEntryPoint()));
			return http.build();
		}

		/** 403: these routes are closed to every caller, signed in or not. */
		@Bean
		public AuthenticationEntryPoint servicesAuthenticationEntryPoint() {
			return new HttpStatusEntryPoint(HttpStatus.FORBIDDEN);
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

		/**
		 * Used only by {@code AuthenticateUserApi} after the sign-in throttle; no filter of this chain
		 * reads a password (SEC-01).
		 */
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
				.securityMatchers(matchers -> matchers.requestMatchers(
						pathPattern(API_VERSION + "/private/**"),
						pathPattern(API_VERSION + "/sec/private/**")))
				.authenticationManager(jwtAdminAuthenticationManager)
				.authorizeHttpRequests(auth -> auth
					.requestMatchers(pathPattern(API_VERSION + "/private/login*")).permitAll()
					.requestMatchers(pathPattern(API_VERSION + "/private/refresh")).permitAll()
					.requestMatchers(pathPattern(HttpMethod.OPTIONS, API_VERSION + "/private/**")).permitAll()
					.requestMatchers(pathPattern(HttpMethod.OPTIONS, API_VERSION + "/sec/private/**")).permitAll()
					.requestMatchers(pathPattern(API_VERSION + "/private/**")).hasRole("AUTH")
					.requestMatchers(pathPattern(API_VERSION + "/sec/private/**")).hasRole("AUTH")
					.anyRequest().authenticated())
				.exceptionHandling(ex -> ex.authenticationEntryPoint(apiAdminAuthenticationEntryPoint()))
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
			JWTAdminAuthenticationProvider provider = new JWTAdminAuthenticationProvider(jwtUserDetailsService);
			return provider;
		}

		@Bean
		public AuthenticationEntryPoint apiAdminAuthenticationEntryPoint() {
			return unauthorized();
		}

	}

	/**
	 * customer api
	 */
	@Configuration
	public static class CustomeApiConfiguration {

		/**
		 * Used only by {@code AuthenticateCustomerApi} after the sign-in throttle; no filter of this
		 * chain reads a password (SEC-01).
		 */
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
				.securityMatcher(pathPattern(API_VERSION + "/auth/**"))
				.authenticationManager(jwtCustomerAuthenticationManager)
				.authorizeHttpRequests(auth -> auth
					.requestMatchers(pathPattern(API_VERSION + "/auth/refresh")).permitAll()
					.requestMatchers(pathPattern(API_VERSION + "/auth/login")).permitAll()
					.requestMatchers(pathPattern(API_VERSION + "/auth/register")).permitAll()
					.requestMatchers(pathPattern(HttpMethod.OPTIONS, API_VERSION + "/auth/**")).permitAll()
					.requestMatchers(pathPattern(API_VERSION + "/auth/**")).hasRole("AUTH_CUSTOMER")
					.anyRequest().authenticated())
				.exceptionHandling(ex -> ex.authenticationEntryPoint(apiCustomerAuthenticationEntryPoint()))
				.csrf(csrf -> csrf.disable())
				.addFilterAfter(authenticationTokenFilter, BasicAuthenticationFilter.class);
			return http.build();
		}

		@Bean
		public AuthenticationEntryPoint apiCustomerAuthenticationEntryPoint() {
			return unauthorized();
		}

	}

}
