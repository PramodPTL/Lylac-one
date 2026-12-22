package com.lylac.erp.common.web;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.lylac.erp.common.context.ErpContextInterceptor;

/** ERP endpoints live under the admin chain (decision D13). */
@Configuration
public class ErpWebConfiguration implements WebMvcConfigurer {

	public static final String BASE = "/api/v1/private/erp";

	private final ErpContextInterceptor interceptor;

	public ErpWebConfiguration(ErpContextInterceptor interceptor) {
		this.interceptor = interceptor;
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(interceptor).addPathPatterns(BASE + "/**");
	}
}
