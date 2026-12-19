package com.salesmanager.core.business.repositories.shoppingcart;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.salesmanager.core.model.shoppingcart.ShoppingCart;
public interface ShoppingCartRepository extends JpaRepository<ShoppingCart, Long> {

	@Query("select c from ShoppingCart c left join fetch c.lineItems cl left join fetch cl.attributes cla join fetch c.merchantStore cm where c.id = ?1")
	ShoppingCart findOne(Long id);
	
	@Query("select c from ShoppingCart c left join fetch c.lineItems cl left join fetch cl.attributes cla join fetch c.merchantStore cm where c.shoppingCartCode = ?1")
	ShoppingCart findByCode(String code);
	
	@Query("select c from ShoppingCart c left join fetch c.lineItems cl left join fetch cl.attributes cla join fetch c.merchantStore cm where cm.id = ?1 and c.id = ?2")
	ShoppingCart findById(Integer merchantId, Long id);
	
	@Query("select c from ShoppingCart c left join fetch c.lineItems cl left join fetch cl.attributes cla join fetch c.merchantStore cm where cm.id = ?1 and c.shoppingCartCode = ?2")
	ShoppingCart findByCode(Integer merchantId, String code);
	
	@Query("select c from ShoppingCart c left join fetch c.lineItems cl left join fetch cl.attributes cla join fetch c.merchantStore cm where c.customerId = ?1")
	List<ShoppingCart> findByCustomer(Long customerId);

	@Query("select count(c) from ShoppingCart c where c.shoppingCartCode = ?1 and c.merchantStore.id = ?2")
	long countByCodeAndStore(String code, Integer merchantId);

	/**
	 * Marks an open cart as being ordered and locks its row until the transaction ends. A second
	 * checkout waits here and then changes nothing. Returns the number of carts claimed.
	 */
	@Modifying
	@Query("update ShoppingCart c set c.orderId = 0 where c.shoppingCartCode = ?1 and c.merchantStore.id = ?2 "
			+ "and (c.orderId is null or c.orderId <= 0)")
	int claimForOrder(String code, Integer merchantId);

	@Modifying
	@Query("update ShoppingCart c set c.orderId = ?3 where c.shoppingCartCode = ?1 and c.merchantStore.id = ?2")
	int recordOrder(String code, Integer merchantId, Long orderId);
	
}
