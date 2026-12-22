package com.salesmanager.core.business.services.user;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import jakarta.inject.Inject;

import org.apache.commons.lang3.StringUtils;
import com.salesmanager.core.business.utils.Validate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.repositories.user.PageableUserRepository;
import com.salesmanager.core.business.repositories.user.UserRepository;
import com.salesmanager.core.business.services.common.generic.SalesManagerEntityServiceImpl;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.model.common.Criteria;
import com.salesmanager.core.model.common.GenericEntityList;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.user.Group;
import com.salesmanager.core.model.user.User;
import com.salesmanager.core.model.user.UserCriteria;

public class UserServiceImpl extends SalesManagerEntityServiceImpl<Long, User> implements UserService {

	private UserRepository userRepository;

	@Autowired
	private MerchantStoreService merchantStoreService;

	@Autowired
	private PageableUserRepository pageableUserRepository;

	@Inject
	public UserServiceImpl(UserRepository userRepository) {
		super(userRepository);
		this.userRepository = userRepository;

	}

	@Override
	public User getByUserName(String userName) throws ServiceException {
		return userRepository.findByUserName(userName);
	}

	@Override
	public boolean existByUserNameIgnoreCase(String userName) {
		return userRepository.existsByUserNameIgnoreCase(userName);
	}

	@Override
	public boolean existByUserNameIgnoreCase(String userName, Long exceptUserId) {
		return userRepository.existsByUserNameIgnoreCaseExcept(userName, exceptUserId);
	}

	@Override
	public void delete(User user) throws ServiceException {
		User u = this.getById(user.getId());
		super.delete(u);

	}

	@Override
	public List<User> listUser() throws ServiceException {
		try {
			return userRepository.findAll();
		} catch (Exception e) {
			throw new ServiceException(e);
		}
	}

	@Override
	public List<User> listByStore(MerchantStore store) throws ServiceException {
		try {
			return userRepository.findByStore(store.getId());
		} catch (Exception e) {
			throw new ServiceException(e);
		}
	}

	@Override
	public void saveOrUpdate(User user) throws ServiceException {
		removeDuplicateGroups(user);
		userRepository.save(user);
	}

	@Override
	public void save(User user) throws ServiceException {
		removeDuplicateGroups(user);
		super.save(user);
	}

	/**
	 * A user belongs to each group once. USER_GROUP has a primary key on (user, group) since V8,
	 * so a list holding a group twice would fail the save.
	 */
	private static void removeDuplicateGroups(User user) {
		if (user == null || user.getGroups() == null) {
			return;
		}
		List<Group> distinct = new ArrayList<>(new LinkedHashSet<>(user.getGroups()));
		if (distinct.size() != user.getGroups().size()) {
			user.getGroups().clear();
			user.getGroups().addAll(distinct);
		}
	}

	@Override
	public User findByStore(Long userId, String storeCode) throws ServiceException {

		User user = userRepository.findOne(userId);
		if (user == null || user.getMerchantStore() == null || storeCode == null) {
			return null;
		}

		// The user must belong to the store asked for. Upstream returned the user whenever the
		// store existed (isStoreInGroup always lists the store itself), so any store admin
		// passed for any store (plan module 1.6). A parent store's admin is handled by the
		// caller, UserFacadeImpl.authorizedStore.
		return storeCode.equalsIgnoreCase(user.getMerchantStore().getCode()) ? user : null;

	}

	@Override
	public GenericEntityList<User> listByCriteria(Criteria criteria) throws ServiceException {
		return userRepository.listByCriteria(criteria);
	}

	@Override
	public User getByUserName(String userName, String storeCode) throws ServiceException {
		return userRepository.findByUserName(userName, storeCode);
	}

	@Override
	public Page<User> listByCriteria(UserCriteria criteria, int page, int count) throws ServiceException {

		Pageable pageRequest = PageRequest.of(page, count);
		String email = StringUtils.defaultString(criteria.getAdminEmail());
		Page<User> users = null;
		if (criteria.getStoreIds() != null) {// search within a predefined list
												// of stores
			users = pageableUserRepository.listByStoreIds(criteria.getStoreIds(), email,
					pageRequest);
		} else if (StringUtils.isBlank(criteria.getStoreCode())) {// search for
																	// a
																	// specific
																	// store
			users = pageableUserRepository.listAll(email, pageRequest);
		} else if (criteria.getStoreCode() != null) {// store code
			users = pageableUserRepository.listByStore(criteria.getStoreCode(), email, pageRequest);
		}

		return users;
	}

	@Override
	public User getById(Long id, MerchantStore store) {
		Validate.notNull(store, "MerchantStore cannot be null");
		return userRepository.findByUserId(id, store.getCode());
	}

	@Override
	public User findByResetPasswordToken(String userName, String token, MerchantStore store) throws ServiceException {
		Validate.notNull(userName, "User name cannot be null");
		Validate.notNull(token, "Token cannot be null");
		Validate.notNull(store, "MerchantStore cannot be null");
		return null;
	}

	@Override
	public User getByPasswordResetToken(String storeCode, String token) {
		return userRepository.findByResetPasswordToken(token, storeCode);
	}

}
