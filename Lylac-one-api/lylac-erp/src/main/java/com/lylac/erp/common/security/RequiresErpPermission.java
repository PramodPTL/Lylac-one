package com.lylac.erp.common.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** The ERP permission an endpoint needs in the request's branch (plan V1.5). Checked by ErpContextInterceptor. */
@Retention(RetentionPolicy.RUNTIME)
@Target({ ElementType.METHOD, ElementType.TYPE })
public @interface RequiresErpPermission {
	String value();
}
