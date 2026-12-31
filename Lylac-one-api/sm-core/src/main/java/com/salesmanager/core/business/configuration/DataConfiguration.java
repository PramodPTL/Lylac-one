package com.salesmanager.core.business.configuration;

import java.util.Properties;

import jakarta.persistence.EntityManagerFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.PlatformTransactionManager;

import com.zaxxer.hikari.HikariDataSource;


@Configuration
@EnableCaching
public class DataConfiguration {

	/**
	 * Datasource
	 */
    @Value("${db.driverClass}")
    private String driverClassName;
    
    @Value("${db.jdbcUrl}")
    private String url;
    
    @Value("${db.user}")
    private String user;
    
    @Value("${db.password}")
    private String password;

    
    /**
     * Other connection properties
     */
    
    @Value("${hibernate.hbm2ddl.auto}")
    private String hbm2ddl;
    
    @Value("${hibernate.dialect}")
    private String dialect;
    
    @Value("${db.show.sql}")
    private String showSql;
    
    @Value("${db.preferredTestQuery}")
    private String preferredTestQuery;
    
    @Value("${db.schema}")
    private String schema;
    
    @Value("${db.preferredTestQuery}")
    private String testQuery;
    
    @Value("${db.minPoolSize}")
    private int minPoolSize;
    
    @Value("${db.maxPoolSize}")
    private int maxPoolSize;

    /**
     * How long a request waits for a free connection before it fails (audit PERF-01). Hikari's
     * default of 30 s kept callers hanging; a short wait fails fast and shows up in monitoring.
     */
    @Value("${db.connectionTimeoutMs:5000}")
    private long connectionTimeoutMs;

    @Bean
    public HikariDataSource dataSource(Environment environment) {
    	HikariDataSource dataSource = DataSourceBuilder.create().type(HikariDataSource.class)
    	.driverClassName(driverClassName)
    	.url(url)
    	.username(user)
    	.password(password)
    	.build();
    	
    	/** Datasource config **/
		dataSource.setMinimumIdle(minPoolSize);
    	dataSource.setMaximumPoolSize(maxPoolSize);
    	dataSource.setConnectionTimeout(connectionTimeoutMs);
    	dataSource.setConnectionTestQuery(testQuery);
    	// PostgreSQL only: plan each statement once per connection and reuse that plan (audit LYL-BE-006). The
    	// product queries join 36 tables, and planning one costs far more than running it.
    	// From the Environment, not @Value: the legacy PropertyPlaceholderConfigurer of
    	// shopizer-core-config.xml does not see application-postgres.yml.
    	if (driverClassName.startsWith("org.postgresql.") && environment.getProperty("db.genericPlans", Boolean.class, false)) {
    		dataSource.addDataSourceProperty("prepareThreshold", "1");
    		dataSource.addDataSourceProperty("options", "-c plan_cache_mode=force_generic_plan");
    	}
    	
    	return dataSource;
    }

	@Bean
	public LocalContainerEntityManagerFactoryBean entityManagerFactory(HikariDataSource dataSource) {

		HibernateJpaVendorAdapter vendorAdapter = new HibernateJpaVendorAdapter();
		vendorAdapter.setGenerateDdl(true);

		LocalContainerEntityManagerFactoryBean factory = new LocalContainerEntityManagerFactoryBean();
		factory.setJpaVendorAdapter(vendorAdapter);
		// "com.lylac.erp": entities of the v2 ERP module (lylac-erp, decision D12), on the classpath through sm-shop
		factory.setPackagesToScan("com.salesmanager.core.model", "com.lylac.erp");
		factory.setJpaProperties(additionalProperties());
		factory.setDataSource(dataSource);
		return factory;
	}
	
    final Properties additionalProperties() {
        final Properties hibernateProperties = new Properties();
        
        hibernateProperties.setProperty("hibernate.hbm2ddl.auto", hbm2ddl);
        hibernateProperties.setProperty("hibernate.default_schema", schema);
        hibernateProperties.setProperty("hibernate.dialect", dialect);
        hibernateProperties.setProperty("hibernate.show_sql", showSql);
        // No Hibernate second-level cache (Ehcache 2 removed, stack modernization Q7)
        hibernateProperties.setProperty("hibernate.cache.use_second_level_cache", "false");
        hibernateProperties.setProperty("hibernate.cache.use_query_cache", "false");
        hibernateProperties.setProperty("hibernate.connection.CharSet", "utf8");
        hibernateProperties.setProperty("hibernate.connection.characterEncoding", "utf8");
        hibernateProperties.setProperty("hibernate.connection.useUnicode", "true");
        // Audit PERF-01: ids come from one database sequence per table (migration V23) instead of the
        // SM_SEQUENCER table generator. Hibernate ran that generator on a second, isolated connection
        // while the request held its own, so N parallel writes with a pool of N or fewer waited for each
        // other until the pool timed out. A sequence is read on the request's own connection.
        // pooled-lo: one nextval reserves ids [value, value + allocationSize - 1]
        // (SchemaConstant.ID_ALLOCATION_SIZE, equal to each sequence's INCREMENT BY).
        hibernateProperties.setProperty("hibernate.id.optimizer.pooled.preferred", "pooled-lo");
        hibernateProperties.setProperty("hibernate.generate_statistics", "false");
        // hibernateProperties.setProperty("hibernate.globally_quoted_identifiers", "true");
        return hibernateProperties;
    }

	@Bean
	public PlatformTransactionManager transactionManager(EntityManagerFactory entityManagerFactory) {

		JpaTransactionManager txManager = new JpaTransactionManager();
		txManager.setEntityManagerFactory(entityManagerFactory);
		return txManager;
	}

}
