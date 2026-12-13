package com.salesmanager.shop.application.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

/**
 * Spring Security 7 removed {@code @EnableGlobalMethodSecurity} and {@code GlobalMethodSecurityConfiguration}.
 * {@code @EnableMethodSecurity} enables the same three annotation families ({@code prePostEnabled} is on by default).
 */
@Configuration
@EnableMethodSecurity(
  securedEnabled = true,
  jsr250Enabled = true)
public class MethodSecurityConfig {

}
