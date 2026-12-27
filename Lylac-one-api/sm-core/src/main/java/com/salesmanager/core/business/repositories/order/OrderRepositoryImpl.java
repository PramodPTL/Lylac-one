package com.salesmanager.core.business.repositories.order;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;

import org.apache.commons.lang3.StringUtils;

import com.salesmanager.core.business.utils.RepositoryHelper;
import com.salesmanager.core.model.common.CriteriaOrderBy;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.order.OrderCriteria;
import com.salesmanager.core.model.order.OrderList;
import com.salesmanager.core.model.order.OrderListSort;
import com.salesmanager.core.model.order.orderstatus.OrderStatus;


public class OrderRepositoryImpl implements OrderRepositoryCustom {

	
    @PersistenceContext
    private EntityManager em;
    
	/** Lines, totals and attributes of an order page, read once the page's ids are known. */
	private static final String FETCH_PAGE = "select o from Order as o left join fetch o.orderTotal ot"
			+ " left join fetch o.orderProducts op left join fetch o.orderAttributes oa"
			+ " left join fetch op.orderAttributes opo left join fetch op.prices opp where o.id in (:ids)";

	/** {@link #FETCH_PAGE} plus the addresses' countries and zones the admin list shows. */
	private static final String FETCH_PAGE_WITH_ADDRESSES = "select o from Order as o left join fetch o.delivery.country"
			+ " left join fetch o.delivery.zone left join fetch o.billing.country left join fetch o.billing.zone"
			+ " left join fetch o.orderTotal ot left join fetch o.orderProducts op left join fetch o.orderAttributes oa"
			+ " left join fetch op.orderAttributes opo left join fetch op.prices opp where o.id in (:ids)";

	/**
	 * @deprecated
	 */
	@Override
	public OrderList listByStore(MerchantStore store, OrderCriteria criteria) {
		// Lylac-One (ADR 0050): counts and pages the ids in SQL, then reads that page's orders with
		// their lines; Hibernate used to load every order of the store to cut the page in memory.
		StringBuilder where = new StringBuilder(" where o.merchant.id=:mId");
		Map<String, Object> params = new HashMap<>();
		params.put("mId", store.getId());
		if (!StringUtils.isBlank(criteria.getCustomerName())) {
			where.append(" and (o.billing.firstName like :nm or o.billing.lastName like :nm)");
			params.put("nm", like(criteria.getCustomerName()));
		}
		if (!StringUtils.isBlank(criteria.getPaymentMethod())) {
			where.append(" and o.paymentModuleCode like :pm");
			params.put("pm", like(criteria.getPaymentMethod()));
		}
		if (criteria.getCustomerId() != null) {
			where.append(" and o.customerId = :cid");
			params.put("cid", criteria.getCustomerId());
		}
		String direction = CriteriaOrderBy.ASC.equals(criteria.getOrderBy()) ? "asc" : "desc";
		OrderList orderList = new OrderList();
		long count = count(where, params);
		orderList.setTotalCount((int) count);
		if (count == 0) {
			orderList.setOrders(new ArrayList<Order>());
			return orderList;
		}
		int max = criteria.getMaxCount();
		List<Long> ids = pageOfIds(where, params, " order by o.id " + direction, Math.max(0, criteria.getStartIndex()),
				max > 0 ? max : (int) count);
		orderList.setOrders(fetch(FETCH_PAGE, ids));
		return orderList;
	}

	@Override
	public OrderList listOrders(MerchantStore store, OrderCriteria criteria) {
		// Lylac-One (ADR 0050): the admin order list. Filters, sort and paging run in SQL on the ids;
		// the page's orders are then read with their lines and kept in the page's order.
		StringBuilder where = new StringBuilder(" where o.merchant.code=:mCode");
		Map<String, Object> params = new HashMap<>();
		params.put("mCode", store.getCode());
		if (!StringUtils.isEmpty(criteria.getCustomerName())) {
			where.append(" and (o.billing.firstName like :name or o.billing.lastName like :name)");
			params.put("name", like(criteria.getCustomerName()));
		}
		if (!StringUtils.isEmpty(criteria.getEmail())) {
			where.append(" and o.customerEmailAddress like :email");
			params.put("email", like(criteria.getEmail()));
		}
		if (criteria.getId() != null) {
			where.append(" and str(o.id) like :id");
			params.put("id", like(String.valueOf(criteria.getId())));
		}
		if (!StringUtils.isEmpty(criteria.getCustomerPhone())) {
			where.append(" and (o.billing.telephone like :phone or o.delivery.telephone like :phone)");
			params.put("phone", like(criteria.getCustomerPhone()));
		}
		if (!StringUtils.isEmpty(criteria.getStatus())) {
			where.append(" and o.status = :status");
			params.put("status", OrderStatus.valueOf(criteria.getStatus().trim().toUpperCase()));
		}
		if (criteria.getPlacedFrom() != null) {
			where.append(" and o.datePurchased >= :placedFrom");
			params.put("placedFrom", criteria.getPlacedFrom());
		}
		if (criteria.getPlacedBefore() != null) {
			where.append(" and o.datePurchased < :placedBefore");
			params.put("placedBefore", criteria.getPlacedBefore());
		}

		OrderList orderList = new OrderList();
		long count = count(where, params);
		orderList.setTotalCount((int) count);
		if (count == 0) {
			orderList.setOrders(new ArrayList<Order>());
			return orderList;
		}
		int first;
		int max;
		if (criteria.isLegacyPagination()) {
			first = Math.max(0, criteria.getStartIndex());
			max = criteria.getMaxCount() > 0 ? criteria.getMaxCount() : (int) count;
		} else {
			max = Math.max(1, criteria.getPageSize());
			first = Math.max(0, criteria.getStartPage()) * max;
			orderList.setTotalPages(RepositoryHelper.totalPages((int) count, max));
		}
		List<Long> ids = pageOfIds(where, params, orderBy(criteria), first, max);
		orderList.setOrders(fetch(FETCH_PAGE_WITH_ADDRESSES, ids));
		return orderList;
	}

	/** A fixed ORDER BY for each whitelisted field; the order number breaks ties. */
	private static String orderBy(OrderCriteria criteria) {
		String direction = CriteriaOrderBy.ASC.equals(criteria.getOrderBy()) ? "asc" : "desc";
		OrderListSort sort = criteria.getSort() == null ? OrderListSort.ID : criteria.getSort();
		switch (sort) {
		case DATE:
			return " order by o.datePurchased " + direction + ", o.id " + direction;
		case TOTAL:
			return " order by o.total " + direction + ", o.id " + direction;
		case STATUS:
			return " order by o.status " + direction + ", o.id " + direction;
		case CUSTOMER:
			return " order by o.billing.lastName " + direction + ", o.billing.firstName " + direction + ", o.id " + direction;
		case ID:
		default:
			return " order by o.id " + direction;
		}
	}

	private long count(CharSequence where, Map<String, Object> params) {
		Query query = em.createQuery("select count(o) from Order as o" + where);
		params.forEach(query::setParameter);
		return ((Number) query.getSingleResult()).longValue();
	}

	@SuppressWarnings("unchecked")
	private List<Long> pageOfIds(CharSequence where, Map<String, Object> params, String orderBy, int first, int max) {
		Query query = em.createQuery("select o.id from Order as o" + where + orderBy);
		params.forEach(query::setParameter);
		return query.setFirstResult(first).setMaxResults(max).getResultList();
	}

	/** The orders of {@code ids}, in the order of {@code ids}. */
	@SuppressWarnings("unchecked")
	private List<Order> fetch(String jpql, List<Long> ids) {
		if (ids.isEmpty()) {
			return new ArrayList<Order>();
		}
		List<Order> found = em.createQuery(jpql).setParameter("ids", ids).getResultList();
		Map<Long, Order> byId = new LinkedHashMap<>();
		for (Order order : found) {
			byId.putIfAbsent(order.getId(), order);
		}
		List<Order> page = new ArrayList<>(ids.size());
		for (Long id : ids) {
			Order order = byId.get(id);
			if (order != null) {
				page.add(order);
			}
		}
		return page;
	}

	private String like(String q) {
		return '%' + q + '%';
	}



	@SuppressWarnings("unchecked")
	@Override
	public OrderList listByCustomer(Long customerId, int startIndex, int maxCount) {
		return listByCustomer(customerId, startIndex, maxCount, null, null);
	}

	@SuppressWarnings("unchecked")
	@Override
	public OrderList listByCustomer(Long customerId, int startIndex, int maxCount,
			java.util.Collection<com.salesmanager.core.model.order.orderstatus.OrderStatus> statuses, Integer merchantId) {
		OrderList orderList = new OrderList();
		// The customer filter always applies; status and store only narrow it (customer frontend 4a).
		StringBuilder where = new StringBuilder(" where o.customerId = :cid");
		boolean byStatus = statuses != null && !statuses.isEmpty();
		if (byStatus) {
			where.append(" and o.status in (:statuses)");
		}
		if (merchantId != null) {
			where.append(" and o.merchant.id = :mid");
		}
		Query countQuery = em.createQuery("select count(o) from Order as o" + where);
		Query idQuery = em.createQuery("select o.id from Order as o" + where + " order by o.datePurchased desc, o.id desc");
		for (Query query : new Query[] { countQuery, idQuery }) {
			query.setParameter("cid", customerId);
			if (byStatus) {
				query.setParameter("statuses", statuses);
			}
			if (merchantId != null) {
				query.setParameter("mid", merchantId);
			}
		}
		Number count = (Number) countQuery.getSingleResult();
		orderList.setTotalCount(count.intValue());
		if (count.intValue() == 0) {
			orderList.setOrders(new java.util.ArrayList<Order>());
			return orderList;
		}
		// Page over ids first, so the fetch joins below do not break paging.
		List<Long> ids = idQuery
				.setFirstResult(Math.max(startIndex, 0))
				.setMaxResults(maxCount > 0 ? maxCount : count.intValue())
				.getResultList();
		if (ids.isEmpty()) {
			orderList.setOrders(new java.util.ArrayList<Order>());
			return orderList;
		}
		List<Order> orders = em.createQuery("select distinct o from Order as o join fetch o.merchant left join fetch o.orderTotal"
				+ " left join fetch o.orderProducts op left join fetch op.prices where o.id in (:ids)"
				+ " order by o.datePurchased desc, o.id desc")
				.setParameter("ids", ids).getResultList();
		orderList.setOrders(orders);
		return orderList;
	}
}
