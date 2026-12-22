package com.lylac.erp.common.tenant;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a repository method on a business-scoped entity that deliberately has no business id
 * parameter (for example routing an online order to its branch). Each use is reviewed:
 * ErpArchitectureTest fails for any business-scoped query without a business id or this mark.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface PlatformQuery {
	/** Why the query is not scoped to one business. */
	String value();
}
