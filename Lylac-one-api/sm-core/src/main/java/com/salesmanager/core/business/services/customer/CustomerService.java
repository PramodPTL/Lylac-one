package com.salesmanager.core.business.services.customer;


import java.util.List;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.common.generic.SalesManagerEntityService;
import com.salesmanager.core.model.common.Address;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.customer.CustomerCriteria;
import com.salesmanager.core.model.customer.CustomerList;
import com.salesmanager.core.model.merchant.MerchantStore;



public interface CustomerService  extends SalesManagerEntityService<Long, Customer> {

	List<Customer> getByName(String firstName);

	List<Customer> getListByStore(MerchantStore store);

	Customer getByNick(String nick);

	/**
	 * Audit SEC-03: every customer token issued so far stops working (password change, sign-out).
	 * Read-write transaction by method name (shopizer-core-config.xml).
	 */
	void revokeTokens(Long customerId);

	/** True when an account signs in with this name in any letter case. */
	boolean nickExistsIgnoreCase(String nick);

	/**
	 * True when another account already uses this address as its email or sign-in name, in any
	 * letter case. Guest checkout records do not count (audit SEC-04).
	 */
	boolean emailTakenByAnotherAccount(String email, Long customerId);

	/** The account holding this password reset token, whatever its home store (ADR 0017). */
	Customer getByPasswordResetToken(String token);

	void saveOrUpdate(Customer customer) throws ServiceException ;

	CustomerList getListByStore(MerchantStore store, CustomerCriteria criteria);

	Customer getByNick(String nick, int storeId);
	Customer getByNick(String nick, String code);
	
	/**
	 * Password reset token
	 * @param storeCode
	 * @param token
	 * @return
	 */
	Customer getByPasswordResetToken(String storeCode, String token);

	/**
	 * Return an {@link com.salesmanager.core.business.common.model.Address} object from the client IP address. Uses underlying GeoLocation module
	 * @param store
	 * @param ipAddress
	 * @return
	 * @throws ServiceException
	 */
	Address getCustomerAddress(MerchantStore store, String ipAddress)
			throws ServiceException;


}
