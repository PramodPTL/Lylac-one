package com.salesmanager.core.business.utils;

import jakarta.persistence.Query;

import org.hibernate.jpa.HibernateHints;

import com.salesmanager.core.model.common.Criteria;
import com.salesmanager.core.model.common.GenericEntityList;

/**
 * Helper for Spring Data JPA
 * 
 * @author carlsamson
 *
 */
public class RepositoryHelper {

	@SuppressWarnings("rawtypes")
	public static Query paginateQuery(Query q, Number count, GenericEntityList entityList, Criteria criteria) {

		if (entityList == null) {
			entityList = new GenericEntityList();
		}

		// Hibernate 7 puts firstResult/maxResults of a query with collection fetches into an SQL subquery,
		// which fails when the where clause uses a fetched collection alias. Keep Hibernate 6's in-memory paging.
		q.setHint(HibernateHints.HINT_LIMIT_IN_MEMORY, true);

		if (criteria.isLegacyPagination()) {
			if (criteria.getMaxCount() > 0) {
				q.setFirstResult(criteria.getStartIndex());
				q.setMaxResults(Math.min(criteria.getMaxCount(), count.intValue()));
			}
		} else {
			//int firstResult = ((criteria.getStartPage()==0?criteria.getStartPage()+1:criteria.getStartPage()) - 1) * criteria.getPageSize();
			// Lylac-One (ADR 0050): a page size below 1 is one row, never a division by zero, and the
			// page count is rounded up (it was one too many when the rows filled the last page).
			int pageSize = Math.max(1, criteria.getPageSize());
			int firstResult = Math.max(0, criteria.getStartPage()) * pageSize;
			q.setFirstResult(firstResult);
			q.setMaxResults(pageSize);
			entityList.setTotalPages(totalPages(count.intValue(), pageSize));
			entityList.setTotalCount(count.intValue());
		}

		return q;

	}

	/** Pages needed for {@code total} rows of {@code pageSize} each; no rows need no page. */
	public static int totalPages(int total, int pageSize) {
		if (total <= 0 || pageSize <= 0) {
			return 0;
		}
		return (total + pageSize - 1) / pageSize;
	}

}
