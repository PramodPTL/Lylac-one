package com.lylac.erp;

import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Entry point of the Lylac-One v2 ERP module (decision D12). sm-shop imports this class; the
 * ERP entities are scanned by the shared entity manager (DataConfiguration).
 */
@Configuration
@ComponentScan(basePackages = "com.lylac.erp", nameGenerator = ErpBeanNameGenerator.class)
@EnableScheduling
@EnableJpaRepositories(basePackages = "com.lylac.erp", entityManagerFactoryRef = "entityManagerFactory",
		transactionManagerRef = "transactionManager", nameGenerator = ErpBeanNameGenerator.class)
public class ErpConfiguration {

	/** Package scanned for ERP entities, added to the shared entity manager. */
	public static final String ENTITY_PACKAGE = "com.lylac.erp";
}
