package com.lylac.erp;

import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.context.annotation.AnnotationBeanNameGenerator;

/**
 * Gives every ERP bean an "erp." prefix, so an ERP class named like a v1 one (CatalogApi,
 * InventoryService) never clashes with the v1 bean of the same name.
 */
public class ErpBeanNameGenerator extends AnnotationBeanNameGenerator {

	@Override
	public String generateBeanName(BeanDefinition definition, BeanDefinitionRegistry registry) {
		return "erp." + super.generateBeanName(definition, registry);
	}
}
