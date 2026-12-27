package com.salesmanager.core.business.repositories.customer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;

import org.apache.commons.lang3.StringUtils;

import com.salesmanager.core.model.common.CriteriaOrderBy;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.customer.CustomerCriteria;
import com.salesmanager.core.model.customer.CustomerList;
import com.salesmanager.core.model.customer.CustomerListSort;
import com.salesmanager.core.model.merchant.MerchantStore;


public class CustomerRepositoryImpl implements CustomerRepositoryCustom {

	/** A page's customers with what the list shows, read once the page's ids are known. */
	private static final String FETCH_PAGE = "select c from Customer as c left join fetch c.delivery.country"
			+ " left join fetch c.delivery.zone left join fetch c.billing.country left join fetch c.billing.zone"
			+ " left join fetch c.attributes ca left join fetch ca.customerOption cao left join fetch ca.customerOptionValue cav"
			+ " left join fetch cao.descriptions caod left join fetch cav.descriptions left join fetch c.groups"
			+ " where c.id in (:ids)";

	@PersistenceContext
	private EntityManager em;

	/**
	 * Customers linked to the store (registered, signed in or ordered there; ADR 0017).
	 *
	 * <p>Lylac-One (ADR 0050): counted and paged over ids in SQL, sorted by a whitelisted field,
	 * then read with their addresses and groups. The page is {@code startIndex}/{@code maxCount}
	 * (a row offset and a size); a {@code maxCount} of 0 reads every matching customer.
	 */
	@Override
	public CustomerList listByStore(MerchantStore store, CustomerCriteria criteria) {
		StringBuilder where = new StringBuilder(
				" where c.id in (select l.id.customerId from CustomerStore l where l.id.merchantId = :mId)");
		Map<String, Object> params = new HashMap<>();
		params.put("mId", store.getId());

		if (!StringUtils.isBlank(criteria.getName())) {
			where.append(" and (c.billing.firstName like :nm or c.billing.lastName like :nm)");
			params.put("nm", like(criteria.getName()));
		}
		if (!StringUtils.isBlank(criteria.getFirstName())) {
			where.append(" and c.billing.firstName like :fn");
			params.put("fn", like(criteria.getFirstName()));
		}
		if (!StringUtils.isBlank(criteria.getLastName())) {
			where.append(" and c.billing.lastName like :ln");
			params.put("ln", like(criteria.getLastName()));
		}
		if (!StringUtils.isBlank(criteria.getEmail())) {
			where.append(" and c.emailAddress like :email");
			params.put("email", like(criteria.getEmail()));
		}
		if (!StringUtils.isBlank(criteria.getCountry())) {
			where.append(" and c.billing.country.isoCode like :country");
			params.put("country", like(criteria.getCountry()));
		}
		if (!StringUtils.isBlank(criteria.getQuery())) {
			where.append(" and (lower(c.billing.firstName) like :q or lower(c.billing.lastName) like :q"
					+ " or lower(concat(coalesce(c.billing.firstName, ''), ' ', coalesce(c.billing.lastName, ''))) like :q"
					+ " or lower(c.emailAddress) like :q or c.billing.telephone like :q)");
			params.put("q", like(criteria.getQuery().trim().toLowerCase(Locale.ROOT)));
		}

		CustomerList customerList = new CustomerList();
		Query countQ = em.createQuery("select count(c) from Customer as c" + where);
		params.forEach(countQ::setParameter);
		long count = ((Number) countQ.getSingleResult()).longValue();
		customerList.setTotalCount(count);
		if (count == 0) {
			customerList.setCustomers(new ArrayList<Customer>());
			return customerList;
		}

		Query idQ = em.createQuery("select c.id from Customer as c" + where + orderBy(criteria));
		params.forEach(idQ::setParameter);
		idQ.setFirstResult(Math.max(0, criteria.getStartIndex()));
		if (criteria.getMaxCount() > 0) {
			idQ.setMaxResults(criteria.getMaxCount());
		}
		@SuppressWarnings("unchecked")
		List<Long> ids = idQ.getResultList();
		customerList.setCustomers(fetch(ids));
		return customerList;
	}

	private static String orderBy(CustomerCriteria criteria) {
		String direction = CriteriaOrderBy.ASC.equals(criteria.getOrderBy()) ? "asc" : "desc";
		CustomerListSort sort = criteria.getSort() == null ? CustomerListSort.ID : criteria.getSort();
		switch (sort) {
		case NAME:
			return " order by c.billing.lastName " + direction + ", c.billing.firstName " + direction + ", c.id " + direction;
		case EMAIL:
			return " order by c.emailAddress " + direction + ", c.id " + direction;
		case CREATED:
			return " order by c.auditSection.dateCreated " + direction + ", c.id " + direction;
		case ID:
		default:
			return " order by c.id " + direction;
		}
	}

	/** The customers of {@code ids}, in the order of {@code ids}. */
	@SuppressWarnings("unchecked")
	private List<Customer> fetch(List<Long> ids) {
		if (ids.isEmpty()) {
			return new ArrayList<Customer>();
		}
		Map<Long, Customer> byId = new LinkedHashMap<>();
		for (Customer customer : (List<Customer>) em.createQuery(FETCH_PAGE).setParameter("ids", ids).getResultList()) {
			byId.putIfAbsent(customer.getId(), customer);
		}
		List<Customer> page = new ArrayList<>(ids.size());
		for (Long id : ids) {
			Customer customer = byId.get(id);
			if (customer != null) {
				page.add(customer);
			}
		}
		return page;
	}

	private static String like(String value) {
		return "%" + value + "%";
	}

}
