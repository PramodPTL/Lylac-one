package com.salesmanager.core.business.services.customer;

import java.util.List;

import jakarta.inject.Inject;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.repositories.customer.CustomerRepository;
import com.salesmanager.core.business.repositories.customer.CustomerStoreRepository;
import com.salesmanager.core.business.repositories.customer.CustomerAddressRepository;
import com.salesmanager.core.business.repositories.customer.CustomerSavedProductRepository;
import com.salesmanager.core.business.repositories.customer.CustomerFavouriteStoreRepository;
import com.salesmanager.core.business.repositories.customer.CustomerCommunicationPreferenceRepository;
import com.salesmanager.core.business.repositories.customer.ShopHistoryRepository;
import com.salesmanager.core.business.services.common.generic.SalesManagerEntityServiceImpl;
import com.salesmanager.core.business.services.customer.attribute.CustomerAttributeService;
import com.salesmanager.core.model.common.Address;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.customer.CustomerCriteria;
import com.salesmanager.core.model.customer.CustomerList;
import com.salesmanager.core.model.customer.attribute.CustomerAttribute;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.modules.utils.GeoLocation;



@Service("customerService")
public class CustomerServiceImpl extends SalesManagerEntityServiceImpl<Long, Customer> implements CustomerService {

	private static final Logger LOGGER = LoggerFactory.getLogger(CustomerServiceImpl.class);
	
	private CustomerRepository customerRepository;
	
	@Inject
	private CustomerAttributeService customerAttributeService;
	
	@Inject
	private GeoLocation geoLocation;

	@Inject
	private CustomerStoreRepository customerStoreRepository;

	@Inject
	private ShopHistoryRepository shopHistoryRepository;

	@Inject
	private CustomerAddressRepository customerAddressRepository;

	@Inject
	private CustomerSavedProductRepository customerSavedProductRepository;

	@Inject
	private CustomerFavouriteStoreRepository customerFavouriteStoreRepository;

	@Inject
	private CustomerCommunicationPreferenceRepository customerCommunicationPreferenceRepository;

	// Lazy: the review service reads customers through this service.
	@Inject
	@org.springframework.context.annotation.Lazy
	private com.salesmanager.core.business.services.storefront.review.StoreReviewService storeReviewService;

	
	@Inject
	public CustomerServiceImpl(CustomerRepository customerRepository) {
		super(customerRepository);
		this.customerRepository = customerRepository;
	}

	@Override
	public List<Customer> getByName(String firstName) {
		return customerRepository.findByName(firstName);
	}
	
	@Override
	public Customer getById(Long id) {
			return customerRepository.findOne(id);		
	}
	
	@Override
	public Customer getByNick(String nick) {
		return customerRepository.findByNick(nick);	
	}

	@Override
	public void revokeTokens(Long customerId) {
		customerRepository.incrementTokenVersion(customerId);
	}

	@Override
	public boolean nickExistsIgnoreCase(String nick) {
		return nick != null && customerRepository.existsByNickIgnoreCase(nick.trim());
	}


	@Override
	public boolean emailTakenByAnotherAccount(String email, Long customerId) {
		if (email == null || email.isBlank()) {
			return false;
		}
		return customerRepository.existsOtherAccountWithEmail(email.trim(), customerId == null ? -1L : customerId);
	}
	
	@Override
	public Customer getByNick(String nick, int storeId) {
		return customerRepository.findByNick(nick, storeId);	
	}
	
	@Override
	public List<Customer> getListByStore(MerchantStore store) {
		return customerRepository.findByStore(store.getId());
	}
	
	@Override
	public CustomerList getListByStore(MerchantStore store, CustomerCriteria criteria) {
		return customerRepository.listByStore(store,criteria);
	}
	
	@Override
	public Address getCustomerAddress(MerchantStore store, String ipAddress) throws ServiceException {
		
		try {
			return geoLocation.getAddress(ipAddress);
		} catch(Exception e) {
			throw new ServiceException(e);
		}
		
	}

	@Override	
	public void saveOrUpdate(Customer customer) throws ServiceException {

		LOGGER.debug("Creating Customer");
		
		if(customer.getId()!=null && customer.getId()>0) {
			super.update(customer);
		} else {			
		
			super.create(customer);

		}
	}

	public void delete(Customer customer) throws ServiceException {
		customer = getById(customer.getId());
		
		//delete attributes
		List<CustomerAttribute> attributes =customerAttributeService.getByCustomer(customer.getMerchantStore(), customer);
		if(attributes!=null) {
			for(CustomerAttribute attribute : attributes) {
				customerAttributeService.delete(attribute);
			}
		}
		// Store links go with the account (ADR 0017). PostgreSQL also cascades them.
		customerStoreRepository.deleteByCustomerId(customer.getId());
		shopHistoryRepository.deleteByCustomerId(customer.getId());
		// The address book goes with the account (ADR 0041). PostgreSQL also cascades it.
		customerAddressRepository.deleteByCustomerId(customer.getId());
		// Saved lists go with the account too (ADR 0042).
		customerSavedProductRepository.deleteByCustomerId(customer.getId());
		// And the favourite pharmacies (brand site plan 6.6).
		customerFavouriteStoreRepository.deleteByCustomerId(customer.getId());
		// So do the promotional e-mail choices (customer frontend 5b).
		customerCommunicationPreferenceRepository.deleteByCustomerId(customer.getId());
		// Reviews and reports go with the account (storefront plan R4, decision S6 (b)).
		storeReviewService.deleteForCustomer(customer);
		customerRepository.delete(customer);

	}

	@Override
	public Customer getByNick(String nick, String code) {
		return customerRepository.findByNick(nick, code);
	}

	@Override
	public Customer getByPasswordResetToken(String token) {
		return customerRepository.findByResetPasswordToken(token);
	}

	@Override
	public Customer getByPasswordResetToken(String storeCode, String token) {
		return customerRepository.findByResetPasswordToken(token, storeCode);
	}
	

}
