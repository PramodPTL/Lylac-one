package com.salesmanager.shop.store.facade.user;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.inject.Inject;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Validate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.Page;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import com.salesmanager.core.business.exception.ConversionException;
import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.modules.email.Email;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.reference.language.LanguageService;
import com.salesmanager.core.business.services.system.EmailService;
import com.salesmanager.core.business.services.user.PermissionService;
import com.salesmanager.core.business.services.user.UserService;
import com.salesmanager.core.model.common.CredentialsReset;
import com.salesmanager.core.model.common.Criteria;
import com.salesmanager.core.model.common.GenericEntityList;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.core.model.user.Group;
import com.salesmanager.core.model.user.Permission;
import com.salesmanager.core.model.user.User;
import com.salesmanager.core.model.user.UserCriteria;
import com.salesmanager.shop.constants.Constants;
import com.salesmanager.shop.constants.EmailConstants;
import com.salesmanager.shop.model.security.PersistableGroup;
import com.salesmanager.shop.model.security.ReadableGroup;
import com.salesmanager.shop.model.security.ReadablePermission;
import com.salesmanager.shop.model.user.PersistableUser;
import com.salesmanager.shop.model.user.ReadableUser;
import com.salesmanager.shop.model.user.ReadableUserList;
import com.salesmanager.shop.model.user.UserPassword;
import com.salesmanager.shop.populator.user.PersistableUserPopulator;
import com.salesmanager.shop.populator.user.ReadableUserPopulator;
import com.salesmanager.shop.store.api.exception.ConflictException;
import com.salesmanager.shop.store.api.exception.ForbiddenException;
import com.salesmanager.shop.store.api.exception.ConversionRuntimeException;
import com.salesmanager.shop.store.api.exception.GenericRuntimeException;
import com.salesmanager.shop.store.api.exception.OperationNotAllowedException;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;
import com.salesmanager.shop.store.api.exception.ServiceRuntimeException;
import com.salesmanager.shop.store.api.exception.UnauthorizedException;
import com.salesmanager.shop.store.controller.security.facade.SecurityFacade;
import com.salesmanager.shop.store.controller.user.facade.UserFacade;
import com.salesmanager.shop.utils.DateUtil;
import com.salesmanager.shop.utils.EmailUtils;
import com.salesmanager.shop.utils.FilePathUtils;
import com.salesmanager.shop.utils.ImageFilePath;
import com.salesmanager.shop.utils.LabelUtils;

@Service("userFacade")
public class UserFacadeImpl implements UserFacade {

	/** The retailer role as the database seeds it (InitializationDatabaseImpl). */
	private static final String GROUP_RETAILER = "ADMIN_RETAILER";

	private static final String PRIVATE_PATH = "/private/";


	private static final String resetUserLink = "user/%s/reset/%s"; // front

	private static final String ACCOUNT_PASSWORD_RESET_TPL = "email_template_password_reset_request_user.ftl";

	private static final String RESET_PASSWORD_LINK = "RESET_PASSWORD_LINK";

	private static final String RESET_PASSWORD_TEXT = "RESET_PASSWORD_TEXT";

	@Inject
	private MerchantStoreService merchantStoreService;


	@Inject
	private UserService userService;

	@Inject
	private PermissionService permissionService;

	@Inject
	private LanguageService languageService;

	@Inject
	private PersistableUserPopulator persistableUserPopulator;

	@Inject
	private SecurityFacade securityFacade;

	@Autowired
	private FilePathUtils filePathUtils;

	@Autowired
	private LanguageService lamguageService;

	@Autowired
	private EmailUtils emailUtils;

	@Autowired
	private EmailService emailService;

	@Inject
	private com.salesmanager.shop.store.facade.email.QueuedEmails queuedEmails;

	@Autowired
	@Qualifier("img")
	private ImageFilePath imageUtils;

	@Inject
	private LabelUtils messages;

	@Inject
	private PasswordEncoder passwordEncoder;

	private static final Logger LOGGER = LoggerFactory.getLogger(UserFacadeImpl.class);

	@Override
	public ReadableUser findByUserName(String userName, String storeCode, Language lang) {
		ReadableUser user = findByUserName(userName, lang);
		if (user == null) {
			throw new ResourceNotFoundException("User [" + userName + "] not found");
		}

		return user;

	}

	private ReadableUser findByUserName(String userName, Language lang) {
		User user = getByUserName(userName);
		if (user == null) {
			throw new ResourceNotFoundException("User [" + userName + "] not found");
		}
		return convertUserToReadableUser(lang, user);
	}

	private ReadableUser convertUserToReadableUser(Language lang, User user) {
		ReadableUserPopulator populator = new ReadableUserPopulator();
		try {
			ReadableUser readableUser = new ReadableUser();
			readableUser = populator.populate(user, readableUser, user.getMerchantStore(), lang);

			List<Integer> groupIds = readableUser.getGroups().stream().map(ReadableGroup::getId).map(Long::intValue)
					.collect(Collectors.toList());
			List<ReadablePermission> permissions = findPermissionsByGroups(groupIds);
			readableUser.setPermissions(permissions);

			return readableUser;
		} catch (ConversionException e) {
			throw new ConversionRuntimeException(e);
		}
	}

	private User converPersistabletUserToUser(MerchantStore store, Language lang, User userModel,
			PersistableUser user) {
		try {
			return persistableUserPopulator.populate(user, userModel, store, lang);
		} catch (ConversionException e) {
			throw new ConversionRuntimeException(e);
		}
	}

	private User getByUserName(String userName) {
		try {
			return userService.getByUserName(userName);
		} catch (ServiceException e) {
			throw new ServiceRuntimeException(e);
		}
	}

	private User getByUserName(String userName, String storeCode) {
		try {
			return userService.getByUserName(userName, storeCode);
		} catch (ServiceException e) {
			throw new ServiceRuntimeException(e);
		}
	}

	private User getByUserId(Long id, String storeCode) {
		try {
			return userService.findByStore(id, storeCode);
		} catch (ServiceException e) {
			throw new ServiceRuntimeException(e);
		}
	}

	private User getByUserId(Long id) {
		try {
			return userService.getById(id);
		} catch (Exception e) {
			throw new ServiceRuntimeException(e);
		}
	}

	@Override
	public List<ReadablePermission> findPermissionsByGroups(List<Integer> ids) {
		return getPermissionsByIds(ids).stream().map(permission -> convertPermissionToReadablePermission(permission))
				.collect(Collectors.toList());
	}

	private ReadablePermission convertPermissionToReadablePermission(Permission permission) {
		ReadablePermission readablePermission = new ReadablePermission();
		readablePermission.setId(permission.getId());
		readablePermission.setName(permission.getPermissionName());
		return readablePermission;
	}

	private List<Permission> getPermissionsByIds(List<Integer> ids) {
		try {
			return permissionService.getPermissions(ids);
		} catch (ServiceException e) {
			throw new ServiceRuntimeException(e);
		}
	}

	@Override
	public boolean authorizedStore(String userName, String merchantStoreCode) {

		try {

			Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

			Set<String> roles = authentication.getAuthorities().stream().map(r -> r.getAuthority())
					.collect(Collectors.toSet());

			ReadableUser readableUser = findByUserName(userName, languageService.defaultLanguage());

			// unless superadmin
			for (ReadableGroup group : readableUser.getGroups()) {
				if (Constants.GROUP_SUPERADMIN.equals(group.getName())) {
					return true;
				}
			}

			boolean authorized = false;
			User user = userService.findByStore(readableUser.getId(), merchantStoreCode);
			if (user != null) {
				authorized = true;
			} else {
				user = userService.getByUserName(userName);
			}

			if (user != null && !authorized) {

				// get parent
				MerchantStore store = merchantStoreService.getParent(merchantStoreCode);

				// user can be in parent
				MerchantStore st = user.getMerchantStore();
				if (store != null && st.getCode().equals(store.getCode())) {
					authorized = true;
				}
			}

			return authorized;
		} catch (Exception e) {
			throw new ServiceRuntimeException("Cannot authorize user " + userName + " for store " + merchantStoreCode,
					e.getMessage());
		}
	}

	@Override
	public void authorizedGroup(String userName, List<String> groupName) {

		ReadableUser readableUser = findByUserName(userName, languageService.defaultLanguage());

		// unless superadmin
		for (ReadableGroup group : readableUser.getGroups()) {
			if (groupName.contains(group.getName())) {
				return;
			}
		}

		throw new UnauthorizedException("User " + userName + " not authorized");

	}

	@Override
	public String authenticatedUser() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

		if (authentication == null) {
			throw new UnauthorizedException("User Not authorized");
		}

		if (!(authentication instanceof AnonymousAuthenticationToken)) {
			String currentUserName = authentication.getName();
			return currentUserName;
		}
		return null;
	}

	@Override
	public ReadableUser create(PersistableUser user, MerchantStore store) {

		Validate.notNull(store, "MerchantStore must not be null");
		Validate.notNull(user, "User must not be null");
		Validate.notNull(user.getUserName(), "Username must not be null");

		try {

			// Audit SEC-02: a sign-in name is unique on the whole platform, ignoring case, as at
			// signup. Sign-in and the ERP look a user up by name alone, so a second store's user with
			// the same name locked the first one (and the platform admin) out.
			if (userService.existByUserNameIgnoreCase(user.getUserName())) {
				throw new ConflictException("The user name [" + user.getUserName() + "] is already taken");
			}
			
			/**
			 * validate password
			 */
			if (!securityFacade.matchRawPasswords(user.getPassword(), user.getRepeatPassword())) {
				throw new ServiceRuntimeException("Passwords dos not match, make sure password and repeat password are equals");
			}

			/**
			 * Validate new password
			 */
			if (!securityFacade.validateUserPassword(user.getPassword())) {
				throw new ServiceRuntimeException("New password does not apply to format policy");
			}

			String newPasswordEncoded = securityFacade.encodePassword(user.getPassword());

			User userModel = new User();
			userModel = converPersistabletUserToUser(store, languageService.defaultLanguage(), userModel, user);
			if (CollectionUtils.isEmpty(userModel.getGroups())) {
				throw new ServiceRuntimeException("No valid group groups associated with user " + user.getUserName());
			}
			userModel.setAdminPassword(newPasswordEncoded);
			userService.saveOrUpdate(userModel);
			// now build returned object
			User createdUser = userService.getById(userModel.getId());
			return convertUserToReadableUser(createdUser.getDefaultLanguage(), createdUser);
		} catch (ServiceException e) {
			throw new ServiceRuntimeException(
					"Cannot create user " + user.getUserName() + " for store " + store.getCode(), e);
		}
	}

	@Override
	public ReadableUserList getByCriteria(Language language, String drawParam, Criteria criteria) {
		try {
			ReadableUserList readableUserList = new ReadableUserList();
			GenericEntityList<User> userList = userService.listByCriteria(criteria);
			for (User user : userList.getList()) {
				ReadableUser readableUser = this.convertUserToReadableUser(language, user);
				readableUserList.getData().add(readableUser);
			}
			readableUserList.setRecordsTotal(userList.getTotalCount());
			readableUserList.setNumber(userList.getList().size());
			readableUserList.setTotalPages(userList.getTotalPages());
			// readableUserList.setTotalPages(readableUserList.getData().size());
			readableUserList.setRecordsFiltered(Math.toIntExact(userList.getTotalCount()));

			return readableUserList;
		} catch (ServiceException e) {
			throw new ServiceRuntimeException("Cannot get users by criteria user", e);
		}
	}

	@Override
	public void delete(Long id, String merchant) {
		Validate.notNull(id, "User id cannot be null");

		try {
			User user = userService.findByStore(id, merchant);
			if (user == null) {
				// Not in this store, or no such user: same answer, so ids of other stores' users stay private.
				throw new ResourceNotFoundException("User [" + id + "] not found for store [" + merchant + "]");
			}

			// cannot delete superadmin (upstream compared Group objects with a String, so this never matched)
			if (user.getGroups().stream().anyMatch(g -> Constants.GROUP_SUPERADMIN.equals(g.getGroupName()))) {
				throw new ServiceRuntimeException("Cannot delete superadmin user [" + id + "]");
			}

			userService.delete(user);
		} catch (ServiceException e) {
			throw new ServiceRuntimeException("Cannot find user [" + id + "]", e);
		}

	}

	@Override
	public void authorizeUserCreate(String authenticatedUser, PersistableUser user, String storeCode) {
		User actor = getByUserName(authenticatedUser);
		if (actor == null) {
			throw new ForbiddenException("Unknown user");
		}
		if (hasGroup(actor, Constants.GROUP_SUPERADMIN)) {
			return;
		}
		for (PersistableGroup group : user.getGroups()) {
			if (Constants.GROUP_SUPERADMIN.equals(group.getName())) {
				throw new ForbiddenException("Only a platform admin can grant " + Constants.GROUP_SUPERADMIN);
			}
			if (GROUP_RETAILER.equals(group.getName()) && !hasGroup(actor, GROUP_RETAILER)) {
				throw new ForbiddenException("Only a platform admin or a retailer can grant " + GROUP_RETAILER);
			}
		}
		if (!authorizedStore(authenticatedUser, storeCode)) {
			throw new ForbiddenException("Not allowed to add users to store [" + storeCode + "]");
		}
	}

	private static boolean hasGroup(User user, String name) {
		return user.getGroups().stream().anyMatch(group -> name.equals(group.getGroupName()));
	}

	/**
	 * Who may change whom (system audit SEC-01): anyone may edit their own profile but not their
	 * store, and may not add groups to it; a platform admin may edit anyone; an ADMIN (or retailer) may edit users of a store
	 * they manage, never a platform admin, and may not move them to a store they do not manage.
	 */
	private void authorizeUserUpdate(User actor, User target, PersistableUser changes) {
		String currentStore = target.getMerchantStore().getCode();
		String requestedStore = StringUtils.defaultIfBlank(changes.getStore(), currentStore);
		changes.setStore(requestedStore);
		if (hasGroup(actor, Constants.GROUP_SUPERADMIN)) {
			return;
		}
		boolean moving = !requestedStore.equalsIgnoreCase(currentStore);
		List<String> added = changes.getGroups().stream().map(PersistableGroup::getName)
				.filter(name -> !hasGroup(target, name)).collect(Collectors.toList());
		if (actor.getId().equals(target.getId())) {
			if (moving) {
				throw new ForbiddenException("You cannot change your own store");
			}
			if (!added.isEmpty()) {
				throw new ForbiddenException("You cannot give yourself a new group");
			}
			return;
		}
		if (added.contains(Constants.GROUP_SUPERADMIN)
				|| (added.contains(GROUP_RETAILER) && !hasGroup(actor, GROUP_RETAILER))) {
			throw new ForbiddenException("Not allowed to grant " + added);
		}
		boolean manages = hasGroup(actor, Constants.GROUP_ADMIN) || hasGroup(actor, GROUP_RETAILER);
		if (!manages || hasGroup(target, Constants.GROUP_SUPERADMIN)
				|| !authorizedStore(actor.getAdminName(), currentStore)
				|| (moving && !authorizedStore(actor.getAdminName(), requestedStore))) {
			throw new ForbiddenException("Not allowed to change user [" + target.getId() + "]");
		}
	}

	@Override
	public ReadableUser update(Long id, String authenticatedUser, MerchantStore store, PersistableUser user) {
		Validate.notNull(user, "User cannot be null");
		Validate.notNull(store, "store cannot be null");

		try {
			User auth = userService.getByUserName(authenticatedUser);
			if (auth == null) {
				throw new ServiceRuntimeException("Cannot find user [" + authenticatedUser + "]");
			}
			boolean callerIsSuperadmin = isSuperadmin(auth);

			// A store admin edits only the users of the store in the request (that store is checked
			// against the admin's own by the store argument resolver). Users of other stores are not
			// found, so their ids stay private. Only a superadmin reaches any user.
			User userModel = callerIsSuperadmin ? userService.getById(id) : userService.findByStore(id, store.getCode());
			if (userModel == null) {
				throw new ResourceNotFoundException("User [" + id + "] not found for store [" + store.getCode() + "]");
			}
			User adminName = getByUserName(user.getUserName());
			if (adminName != null) {
				if (adminName.getId().longValue() != userModel.getId().longValue()) {
					throw new ServiceRuntimeException(
							"User id [" + userModel.getId() + "] does not match [" + user.getUserName() + "]");
				}
			}
			// SEC-02: a rename cannot take a name another user has in any store, in any case.
			if (StringUtils.isNotBlank(user.getUserName())
					&& userService.existByUserNameIgnoreCase(user.getUserName(), userModel.getId())) {
				throw new ConflictException("The user name [" + user.getUserName() + "] is already taken");
			}
			boolean isActive = userModel.isActive();
			List<Group> originalGroups = userModel.getGroups();
			Group superadmin = originalGroups.stream()
					.filter(group -> Constants.GROUP_SUPERADMIN.equals(group.getGroupName())).findAny().orElse(null);

			authorizeUserUpdate(auth, userModel, user);
						// Only a superadmin changes a superadmin (name, email or password).
			if (superadmin != null && !callerIsSuperadmin) {
				throw new OperationNotAllowedException("Only a superadmin can change user [" + id + "]");
			}

			// The owning store changes only when a superadmin moves another user. A user editing
			// their own profile, or a store admin, cannot move a user to another store.
			String requestedStore = StringUtils.isBlank(user.getStore()) ? store.getCode() : user.getStore();
			boolean editingSelf = auth.getId().longValue() == userModel.getId().longValue();
			if ((editingSelf || !callerIsSuperadmin)
					&& !userModel.getMerchantStore().getCode().equals(requestedStore)) {
				throw new OperationNotAllowedException("User [" + id + "] cannot change owning store");
			}

			// a password is only changed through the password endpoint, by its owner
			user.setPassword(null);

			userModel = converPersistabletUserToUser(store, languageService.defaultLanguage(), userModel, user);

			// if superadmin set original permissions, prevent removing super
			// admin
			if (superadmin != null) {
				userModel.setGroups(originalGroups);
			}

			Group adminGroup = auth.getGroups().stream()
					.filter((group) -> Constants.GROUP_SUPERADMIN.equals(group.getGroupName())
							|| Constants.GROUP_SUPERADMIN.equals(group.getGroupName()))
					.findAny().orElse(null);

			if (adminGroup == null) {
				userModel.setGroups(originalGroups);
				userModel.setActive(isActive);
			}

			userService.update(userModel);
			return this.convertUserToReadableUser(languageService.defaultLanguage(), userModel);
		} catch (ServiceException e) {
			throw new ServiceRuntimeException("Cannot update user [" + user.getUserName() + "]", e);
		}

	}

	@Override
	public void changePassword(Long userId, String authenticatedUser, UserPassword changePassword) {

		Validate.notNull(changePassword, "Change password request must not be null");
		Validate.notNull(changePassword.getPassword(), "Original password request must not be null");
		Validate.notNull(changePassword.getChangePassword(), "New password request must not be null");

		/**
		 * Only admin and superadmin can change other user password
		 */
		User auth = null;
		try {
			auth = userService.getByUserName(authenticatedUser);

			if (auth == null) {
				throw new ServiceRuntimeException("Cannot find user [" + authenticatedUser + "]");
			}

			User userModel = userService.getById(userId);
			if (userModel == null) {
				throw new ServiceRuntimeException("Cannot find user [" + userId + "]");
			}

			if (!auth.getId().equals(userModel.getId()) && !hasGroup(auth, Constants.GROUP_SUPERADMIN)) {
				throw new ForbiddenException("You can only change your own password");
			}

			/**
			 * need to validate if actual password match
			 */

			if (!securityFacade.matchPassword(userModel.getAdminPassword(), changePassword.getPassword())) {
				throw new ServiceRuntimeException("Actual password does not match for user [" + userId + "]");
			}

			/**
			 * Validate new password
			 */
			if (!securityFacade.validateUserPassword(changePassword.getChangePassword())) {
				throw new ServiceRuntimeException("New password does not apply to format policy");
			}

			String newPasswordEncoded = securityFacade.encodePassword(changePassword.getChangePassword());
			userModel.setAdminPassword(newPasswordEncoded);

			userService.update(userModel);

		} catch (ServiceException e) {
			LOGGER.error("Error updating password");
			throw new ServiceRuntimeException(e);
		}

	}

	@Override
	public ReadableUserList listByCriteria(UserCriteria criteria, int page, int count, Language language) {
		try {
			ReadableUserList readableUserList = new ReadableUserList();
			// filtering by userName is not in this implementation

			Page<User> userList = null;

			Optional<String> storeCode = Optional.ofNullable(criteria.getStoreCode());
			if (storeCode.isPresent()) {
				// get store
				MerchantStore store = merchantStoreService.getByCode(storeCode.get());
				if (store != null && (store.isRetailer() != null)) {
					if (store.isRetailer().booleanValue()) {
						// get group stores
						List<MerchantStore> stores = merchantStoreService.findAllStoreNames(store.getCode());
						List<Integer> intList = stores.stream().map(s -> s.getId()).collect(Collectors.toList());
						criteria.setStoreIds(intList);
						// search over store list
						criteria.setStoreCode(null);
					}
				}
			}

			userList = userService.listByCriteria(criteria, page, count);
			List<ReadableUser> readableUsers = new ArrayList<ReadableUser>();
			if (userList != null) {
				readableUsers = userList.getContent().stream().map(user -> convertUserToReadableUser(language, user))
						.collect(Collectors.toList());

				readableUserList.setRecordsTotal(userList.getTotalElements());
				readableUserList.setTotalPages(userList.getTotalPages());
				readableUserList.setNumber(userList.getSize());
				readableUserList.setRecordsFiltered(userList.getSize());
			}

			readableUserList.setData(readableUsers);

			/*
			 * System.out.println(userList.getNumber());
			 * System.out.println(userList.getNumberOfElements());
			 * System.out.println(userList.getSize());
			 * System.out.println(userList.getTotalElements());
			 * System.out.println(userList.getTotalPages());
			 */

			return readableUserList;
		} catch (ServiceException e) {
			throw new ServiceRuntimeException("Cannot get users by criteria user", e);
		}
	}

	@Override
	public void authorizedGroups(String authenticatedUser, PersistableUser user) {
		Validate.notNull(authenticatedUser, "Required authenticated user");
		Validate.notNull(user, "Required persistable user");

		try {
			User currentUser = userService.getByUserName(authenticatedUser);

			boolean isSuperAdmin = false;

			for (Group g : currentUser.getGroups()) {
				if (g.getGroupName().equals("SUPERADMIN")) {
					isSuperAdmin = true;
					break;
				}

			}

			for (PersistableGroup g : user.getGroups()) {
				if (g.getName().equals("SUPERADMIN")) {
					if (!isSuperAdmin) {
						throw new UnauthorizedException("Superadmin group not allowed");
					}
				}
			}

		} catch (ServiceException e) {
			throw new ServiceRuntimeException("Error while looking for authorization", e);
		}

	}

	@Override
	public boolean userInRoles(String userName, List<String> groupNames) {

		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

		List<String> roles = authentication.getAuthorities().stream().filter(x -> groupNames.contains(x.getAuthority()))
				.map(r -> r.getAuthority()).collect(Collectors.toList());

		return roles.size() > 0;

	}

	@Override
	public void updateEnabled(MerchantStore store, PersistableUser user) {
		Validate.notNull(user, "User cannot be null");
		Validate.notNull(store, "MerchantStore cannot be null");
		Validate.notNull(user.getId(), "User.id cannot be null");

		try {
			User modelUser = userService.findByStore(user.getId(), store.getCode());

			if (modelUser == null) {
				throw new ResourceNotFoundException(
						"User with id [" + user.getId() + "] not found for store [" + store.getCode() + "]");
			}

			// A store admin cannot disable a superadmin who belongs to their store.
			if (isSuperadmin(modelUser)) {
				User caller = userService.getByUserName(authenticatedUser());
				if (caller == null || !isSuperadmin(caller)) {
					throw new OperationNotAllowedException("Only a superadmin can change user [" + user.getId() + "]");
				}
			}
			modelUser.setActive(user.isActive());
			userService.saveOrUpdate(modelUser);

		} catch (ServiceException e) {
			throw new ServiceRuntimeException("Error while updating user enable flag", e);
		}

	}

	private static boolean isSuperadmin(User user) {
		return user.getGroups() != null && user.getGroups().stream()
				.anyMatch(g -> Constants.GROUP_SUPERADMIN.equals(g.getGroupName()));
	}

	@Override
	public boolean authorizeStore(MerchantStore store, String path) {
		
		if(store == null) {
			throw new ResourceNotFoundException("MerchantStore is not found");
		}


		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		

		if (!StringUtils.isBlank(path) && path.contains(PRIVATE_PATH)) {
			
			Validate.notNull(authentication, "Don't call ths method if a user is not authenticated");

			try {
				

				String currentPrincipalName = authentication.getName();

				LOGGER.info("Principal " + currentPrincipalName);

				ReadableUser readableUser = findByUserName(currentPrincipalName, languageService.defaultLanguage());
				//ReadableUser readableUser =	  findByUserName(currentPrincipalName, store.getCode(), store.getDefaultLanguage());
				if (readableUser == null) {
					return false;
				}

				// current user match;
				String merchant = readableUser.getMerchant();

				//user store is store request param
				if (store.getCode().equalsIgnoreCase(merchant)) {
					return true;
				}

				//Set<String> roles = authentication.getAuthorities().stream().map(r -> r.getAuthority())
				//		.collect(Collectors.toSet());

				// is superadmin
				for (ReadableGroup group : readableUser.getGroups()) {
					if (Constants.GROUP_SUPERADMIN.equals(group.getName())) {
						return true;
					}
				}

				// Upstream had a parent/child branch here that compared the parent of
				// the user's store with the requested store. It never granted a
				// retailer access to its child stores (its intent), but it did let an
				// admin of a child store reach its parent store whenever that parent
				// itself had a parent. Removed: only the user's own store (or
				// SUPERADMIN) passes. Retailer-to-child access through ?store= stays
				// unsupported, as it effectively was; add it deliberately if needed.
				return false;
			} catch (Exception e) {
				throw new UnauthorizedException("Cannot authorize user " + authentication.getPrincipal().toString()
						+ " for store " + store.getCode(), e.getMessage());
			}

		}

		// Customer routes (/auth/**) used to be refused at a store other than the account's
		// (plan module 1.5). One account now works at every store (ADR 0017); the routes act on
		// the signed-in customer's own account, so the store needs no check here.

		return true;
	}

	@Override
	public ReadableUser findById(Long id, MerchantStore store, Language lang) {
		Validate.notNull(store, "MerchantStore cannot be null");

		User user = userService.getById(id, store);
		if (user == null) {
			throw new ResourceNotFoundException("User [" + id + "] not found");
		}

		return convertUserToReadableUser(lang, user);

	}

	@Override
	public ReadableUser findByUserName(String userName) {
		Validate.notNull(userName, "userName cannot be null");
		User user;
		try {
			user = userService.getByUserName(userName);
			if (user == null) {
				throw new ResourceNotFoundException("User [" + userName + "] not found");
			}

			return this.convertUserToReadableUser(user.getDefaultLanguage(), user);

		} catch (ServiceException e) {
			throw new ServiceRuntimeException("Error while getting user [" + userName + "]", e);
		}

	}

	@Override
	public void sendResetPasswordEmail(ReadableUser user, MerchantStore store, Language language) {
		Validate.notNull(user, "ReadableUser is required");
		Validate.notNull(store, "MerchantStore is required");
		Validate.notNull(language, "Language is required");

		// user already exist ?

		/**
		 * User sends username (unique in the system)
		 * 
		 * UserNameEntity will be the following { userName: "test@test.com" }
		 * 
		 * The system retrieves user using userName (username is unique) if user
		 * exists, system sends an email with reset password link
		 * 
		 * How to retrieve a User from userName
		 * 
		 * userFacade.findByUserName
		 * 
		 * How to send an email
		 * 
		 * 
		 * How to generate a token
		 * 
		 * Generate random token
		 * 
		 * Calculate token expiration date
		 * 
		 * Now + 48 hours
		 * 
		 * How to update User in the database with token
		 * 
		 * user.setPasswordToken
		 * 
		 * Needs to use UserFacade to save to the database
		 * 
		 * All of this done in the facade
		 */

	}

	@Override
	public void requestPasswordReset(String userName, String userContextPath, MerchantStore store, Language language) {
		
		Validate.notNull(userName, "Username cannot be empty");
		Validate.notNull(userContextPath, "Return url cannot be empty");
		
		// The return address is checked before the account is looked up, so its answer says nothing
		// about which user names exist.
		if (!filePathUtils.isValidURL(userContextPath)) {
			throw new ServiceRuntimeException("Request url [" + userContextPath + "] is invalid");
		}

		try {
			// get user by user name
			User user = userService.getByUserName(userName, store.getCode());

			if (user == null) {
				// Audit SEC-06: the same answer as for a real account.
				LOGGER.info("Password reset requested for an unknown admin user in store [{}]", store.getCode());
				return;
			}

			// generates unique token
			String token = UUID.randomUUID().toString();

			Date expiry = DateUtil.addDaysToCurrentDate(2);

			CredentialsReset credsRequest = new CredentialsReset();
			credsRequest.setCredentialsRequest(token);
			credsRequest.setCredentialsRequestExpiry(expiry);
			user.setCredentialsResetRequest(credsRequest);

			userService.saveOrUpdate(user);

			// reset password link
			// this will build http | https ://domain/contextPath
			String baseUrl = userContextPath; 

			// need to add link to controller receiving user reset password
			// request
			String customerResetLink = new StringBuilder().append(baseUrl)
					.append(Constants.SLASH)
					.append(String.format(resetUserLink, store.getCode(), token)).toString();

			queueResetEmail(user, customerResetLink, token, store, lamguageService.toLocale(language, store));

		} catch (Exception e) {
			// Audit BUG-02 / SEC-06: the caller gets the same answer whether or not the account exists
			// and whatever happens next.
			LOGGER.error("Password reset request for an admin user of store [{}] failed", store.getCode(), e);
		}

	}

	@Override
	public void verifyPasswordRequestToken(String token, String store) {
		Validate.notNull(token, "ResetPassword token cannot be null");
		Validate.notNull(store, "Store code cannot be null");

		verifyUserLink(token, store);
		return;
	}

	@Override
	public void resetPassword(String password, String token, String store) {
		Validate.notNull(token, "ResetPassword token cannot be null");
		Validate.notNull(store, "Store code cannot be null");
		Validate.notNull(password, "New password cannot be null");

		User user = verifyUserLink(token, store);// reverify
		user.setAdminPassword(passwordEncoder.encode(password));
		user.setCredentialsResetRequest(null);
		
		try {
			userService.save(user);
		} catch (ServiceException e) {
			throw new ServiceRuntimeException("Error while saving user",e);
		}

	}
	
	private User verifyUserLink(String token, String store) {

		User user = null;
		try {
			user = userService.getByPasswordResetToken(store, token);
			if (user == null) {
				throw new ResourceNotFoundException(
						"Customer not fount for store [" + store + "] and token [" + token + "]");
			}

		} catch (Exception e) {
			throw new ServiceRuntimeException("Cannot verify customer token", e);
		}

		Date tokenExpiry = user.getCredentialsResetRequest().getCredentialsRequestExpiry();

		if (tokenExpiry == null) {
			throw new GenericRuntimeException("No expiry date configured for token [" + token + "]");
		}

		if (!DateUtil.dateBeforeEqualsDate(new Date(), tokenExpiry)) {
			throw new GenericRuntimeException("Ttoken [" + token + "] has expired");
		}

		return user;

	}
	

	/**
	 * Audit BUG-02: the e-mail is queued in the outbox and sent by the job worker, which retries a
	 * failure, instead of being sent inside the request.
	 */
	private void queueResetEmail(User user, String resetLink, String token, MerchantStore store, Locale locale)
			throws Exception {
		try {


			Map<String, String> templateTokens = emailUtils.createEmailObjectsMap(imageUtils.getContextPath(), store,
					messages, locale);
			templateTokens.put(EmailConstants.LABEL_HI, messages.getMessage("label.generic.hi", locale));
			templateTokens.put(EmailConstants.EMAIL_USER_FIRSTNAME, user.getFirstName());
			templateTokens.put(RESET_PASSWORD_LINK, resetLink);
			templateTokens.put(RESET_PASSWORD_TEXT,
					messages.getMessage("email.reset.password.text", new String[] { store.getStorename() }, locale));
			templateTokens.put(EmailConstants.LABEL_LINK_TITLE,
					messages.getMessage("email.link.reset.password.title", locale));
			templateTokens.put(EmailConstants.LABEL_LINK, messages.getMessage("email.link", locale));


			Email email = new Email();
			email.setFrom(store.getStorename());
			email.setFromEmail(store.getStoreEmailAddress());
			email.setSubject(messages.getMessage("email.link.reset.password.title", locale));
			email.setTo(user.getAdminEmail());
			email.setTemplateName(ACCOUNT_PASSWORD_RESET_TPL);
			email.setTemplateTokens(templateTokens);

			queuedEmails.queue(store, email, "password-reset:user:" + user.getId() + ":" + token);

		} catch (Exception e) {
			throw new Exception("Cannot queue the reset e-mail for the user", e);
		}
	}


}
