package com.lylac.erp.common.tenant;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.hibernate.Filter;
import org.hibernate.Session;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/**
 * Second line of tenant isolation (plan V1.4): around every ERP repository call made inside a
 * business context, switches on the Hibernate filter that adds "business_id = :businessId" to
 * queries of business-scoped entities. Repositories already filter by business explicitly
 * (enforced by ErpArchitectureTest); this catches a query that forgets to.
 */
@Aspect
@Component
public class ErpTenantFilterAspect {

	@PersistenceContext
	private EntityManager entityManager;

	@Around("execution(* com.lylac.erp..infrastructure.*Repository.*(..))")
	public Object filter(ProceedingJoinPoint call) throws Throwable {
		ErpContext context = ErpContextHolder.currentOrNull();
		if (context == null || context.platform() || context.businessId() == null
				|| !TransactionSynchronizationManager.isActualTransactionActive()) {
			return call.proceed();
		}
		Session session = entityManager.unwrap(Session.class);
		Filter existing = session.getEnabledFilter(BusinessScopedEntity.FILTER);
		if (existing != null) {
			return call.proceed();
		}
		session.enableFilter(BusinessScopedEntity.FILTER).setParameter("businessId", context.businessId());
		try {
			return call.proceed();
		} finally {
			session.disableFilter(BusinessScopedEntity.FILTER);
		}
	}
}
