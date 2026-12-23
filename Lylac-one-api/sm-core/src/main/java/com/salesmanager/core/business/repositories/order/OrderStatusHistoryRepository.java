package com.salesmanager.core.business.repositories.order;

import com.salesmanager.core.model.order.orderstatus.OrderStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface OrderStatusHistoryRepository extends JpaRepository<OrderStatusHistory, Long> {

    @Query("select osh from OrderStatusHistory osh" +
            " join fetch osh.order o" +
            " where o.id = ?1 order by osh.dateAdded desc")
    List<OrderStatusHistory> findByOrderId(Long id);

    /**
     * Every status row of the customer's orders that have a row on or after {@code since}: history
     * id, order id, store id, status and time, by order then by history id (customer frontend 5.2).
     * Rows before {@code since} come too, so a note that keeps the status is not read as a change.
     */
    @Query("select osh.id, o.id, o.merchant.id, osh.status, osh.dateAdded from OrderStatusHistory osh join osh.order o"
            + " where o.customerId = ?1 and o.id in (select o2.id from OrderStatusHistory h2 join h2.order o2"
            + " where o2.customerId = ?1 and h2.dateAdded >= ?2) order by o.id asc, osh.id asc")
    List<Object[]> customerHistorySince(Long customerId, java.util.Date since);
}
