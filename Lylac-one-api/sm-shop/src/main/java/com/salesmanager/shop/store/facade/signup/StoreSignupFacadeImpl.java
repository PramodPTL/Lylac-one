package com.salesmanager.shop.store.facade.signup;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.env.Environment;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.catalog.product.manufacturer.ManufacturerService;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.reference.country.CountryService;
import com.salesmanager.core.business.services.reference.language.LanguageService;
import com.salesmanager.core.business.services.reference.zone.ZoneService;
import com.salesmanager.core.business.services.user.UserService;
import com.salesmanager.core.business.utils.StoreSlugs;
import com.salesmanager.core.model.catalog.product.manufacturer.Manufacturer;
import com.salesmanager.core.model.catalog.product.manufacturer.ManufacturerDescription;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.country.Country;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.core.model.reference.zone.Zone;
import com.salesmanager.shop.model.marketplace.ReadableStoreSignup;
import com.salesmanager.shop.model.marketplace.SignupStore;
import com.salesmanager.shop.model.references.MeasureUnit;
import com.salesmanager.shop.model.references.PersistableAddress;
import com.salesmanager.shop.model.references.WeightUnit;
import com.salesmanager.shop.model.security.PersistableGroup;
import com.salesmanager.shop.model.security.ReadableGroup;
import com.salesmanager.shop.model.store.PersistableMerchantStore;
import com.salesmanager.shop.model.user.PersistableUser;
import com.salesmanager.shop.model.user.ReadableUser;
import com.salesmanager.shop.store.controller.security.facade.SecurityFacade;
import com.salesmanager.shop.store.controller.store.facade.StoreFacade;
import com.salesmanager.shop.store.controller.user.facade.UserFacade;

@Service
public class StoreSignupFacadeImpl implements StoreSignupFacade {

	/** Seeded admin groups a self-registered store owner receives. Never taken from the request. */
	static final List<String> OWNER_GROUPS = List.of("ADMIN_RETAILER", "ADMIN_STORE", "ADMIN_CATALOGUE",
			"ADMIN_ORDER");

	private static final String LANGUAGE = "en";
	private static final String CURRENCY = "INR";

	private static final Set<String> RESERVED_CODES = Set.of(MerchantStore.DEFAULT_STORE, "ADMIN");
	private static final Pattern CODE_PATTERN = Pattern.compile("^[A-Z0-9_]{3,50}$");
	private static final Pattern EMAIL_PATTERN = Pattern
			.compile("^[a-z0-9_.+-]+@[a-z0-9-]{2,}[.][a-z0-9-.]{2,}$");

	private static final Logger LOGGER = LoggerFactory.getLogger(StoreSignupFacadeImpl.class);

	private final StoreFacade storeFacade;
	private final UserFacade userFacade;
	private final SecurityFacade securityFacade;
	private final MerchantStoreService merchantStoreService;
	private final UserService userService;
	private final CountryService countryService;
	private final ZoneService zoneService;
	private final LanguageService languageService;
	private final ManufacturerService manufacturerService;
	private final TransactionTemplate transactionTemplate;
	private final boolean enabled;

	/*
	 * Not the uniqueness guarantee (the row lock in register() is). It keeps one
	 * signup per instance in a transaction, so that requests waiting for the row
	 * lock do not use up the connection pool: the id generators need a second
	 * connection while the first is held.
	 */
	private final ReentrantLock instanceLock = new ReentrantLock();

	public StoreSignupFacadeImpl(StoreFacade storeFacade, UserFacade userFacade, SecurityFacade securityFacade,
			MerchantStoreService merchantStoreService, UserService userService, CountryService countryService,
			ZoneService zoneService, LanguageService languageService, ManufacturerService manufacturerService,
			@Qualifier("transactionManager") PlatformTransactionManager transactionManager,
			Environment environment) {
		this.storeFacade = storeFacade;
		this.userFacade = userFacade;
		this.securityFacade = securityFacade;
		this.merchantStoreService = merchantStoreService;
		this.userService = userService;
		this.countryService = countryService;
		this.zoneService = zoneService;
		this.languageService = languageService;
		this.manufacturerService = manufacturerService;
		this.transactionTemplate = new TransactionTemplate(transactionManager);
		// from the Environment, not @Value: the legacy PropertyPlaceholderConfigurer of
		// shopizer-core-config.xml does not see application.properties or LYLAC_SIGNUP_ENABLED
		this.enabled = environment.getProperty("lylac.signup.enabled", Boolean.class, false);
	}

	@Override
	public boolean isEmailRegistered(String email) {
		return userService.existByUserNameIgnoreCase(email);
	}

	@Override
	public ReadableStoreSignup signup(SignupStore request) {
		if (!enabled) {
			throw new SignupException(HttpStatus.FORBIDDEN, "Store registration is not open");
		}
		Signup signup = validate(request);

		instanceLock.lock();
		try {
			return transactionTemplate.execute(status -> register(signup));
		} catch (SignupException e) {
			throw e;
		} catch (DataIntegrityViolationException e) {
			// The message can quote row values, so only its type is logged.
			LOGGER.warn("Signup for store {} hit a database constraint ({})", signup.code,
					e.getClass().getSimpleName());
			throw rejected("The email or store code is already in use");
		} catch (RuntimeException e) {
			LOGGER.error("Signup for store {} failed", signup.code, e);
			throw new SignupException(HttpStatus.INTERNAL_SERVER_ERROR,
					"Registration failed. Please try again later");
		} finally {
			instanceLock.unlock();
		}
	}

	/** Runs in one transaction: any exception removes both the store and the user. */
	private ReadableStoreSignup register(Signup signup) {
		// Signups from every instance queue on this row, so the checks below stay true until commit.
		if (merchantStoreService.lockByCode(MerchantStore.DEFAULT_STORE) == null) {
			throw new IllegalStateException("Default store is missing");
		}
		if (userService.existByUserNameIgnoreCase(signup.email)) {
			throw rejected("email: is already registered");
		}
		if (RESERVED_CODES.contains(signup.code) || merchantStoreService.existByCodeIgnoreCase(signup.code)) {
			throw rejected("code: is already in use");
		}
		// the web address name is made from the code (ADR 0009) and must be free too
		if (merchantStoreService.isStoreSlugTaken(StoreSlugs.fromCode(signup.code), null)) {
			throw rejected("code: is already in use");
		}

		storeFacade.create(toStore(signup, resolveState(signup)));
		MerchantStore store = storeFacade.get(signup.code);
		createDefaultManufacturer(store);

		ReadableUser owner = userFacade.create(toOwner(signup), store);

		// The user populator silently skips group names it cannot find.
		List<String> assigned = owner.getGroups().stream().map(ReadableGroup::getName).collect(Collectors.toList());
		if (!assigned.containsAll(OWNER_GROUPS)) {
			throw new IllegalStateException("Owner groups " + OWNER_GROUPS + " are not all seeded, got " + assigned);
		}

		return new ReadableStoreSignup(store.getCode(), store.getStorename(), owner.getId(), signup.email);
	}

	/** The product form requires a manufacturer, and a new store has none: seed the same one the DEFAULT store has. */
	private void createDefaultManufacturer(MerchantStore store) {
		try {
			Language language = languageService.getByCode(LANGUAGE);
			Manufacturer manufacturer = new Manufacturer();
			manufacturer.setCode(MerchantStore.DEFAULT_STORE);
			manufacturer.setMerchantStore(store);
			ManufacturerDescription description = new ManufacturerDescription();
			description.setLanguage(language);
			description.setName(MerchantStore.DEFAULT_STORE);
			description.setDescription(MerchantStore.DEFAULT_STORE);
			description.setManufacturer(manufacturer);
			manufacturer.getDescriptions().add(description);
			manufacturerService.create(manufacturer);
		} catch (ServiceException e) {
			throw new IllegalStateException("Cannot create the default manufacturer", e);
		}
	}

	/** Returns the zone code for a country with zones, or the free text otherwise. */
	private String resolveState(Signup signup) {
		try {
			Country country = countryService.getByCode(signup.country);
			if (country == null) {
				throw rejected("country: is not a known country");
			}
			List<Zone> zones = zoneService.getZones(country, languageService.defaultLanguage());
			if (zones == null || zones.isEmpty()) {
				// free text, but it must not match a zone of another country
				if (zoneService.getByCode(signup.state) != null) {
					throw rejected("stateProvince: does not belong to the country");
				}
				return signup.state;
			}
			return zones.stream().map(Zone::getCode).filter(code -> code.equalsIgnoreCase(signup.state)).findFirst()
					.orElseThrow(() -> rejected("stateProvince: does not belong to the country"));
		} catch (ServiceException e) {
			throw new IllegalStateException("Cannot read country reference data", e);
		}
	}

	private static PersistableMerchantStore toStore(Signup signup, String state) {
		PersistableAddress address = new PersistableAddress();
		address.setAddress(signup.address);
		address.setCity(signup.city);
		address.setPostalCode(signup.postalCode);
		address.setStateProvince(state);
		address.setCountry(signup.country);

		PersistableMerchantStore store = new PersistableMerchantStore();
		store.setCode(signup.code);
		store.setName(signup.storeName);
		store.setEmail(signup.email);
		store.setPhone(signup.phone);
		store.setAddress(address);
		store.setDefaultLanguage(LANGUAGE);
		store.setSupportedLanguages(new ArrayList<>(List.of(LANGUAGE)));
		store.setCurrency(CURRENCY);
		store.setWeight(WeightUnit.KG);
		store.setDimension(MeasureUnit.CM);
		store.setRetailer(false);
		return store;
	}

	private static PersistableUser toOwner(Signup signup) {
		PersistableUser user = new PersistableUser();
		user.setUserName(signup.email);
		user.setEmailAddress(signup.email);
		user.setFirstName(signup.firstName);
		user.setLastName(signup.lastName);
		user.setPassword(signup.password);
		user.setRepeatPassword(signup.repeatPassword);
		user.setDefaultLanguage(LANGUAGE);
		user.setActive(true);
		user.setGroups(OWNER_GROUPS.stream().map(PersistableGroup::new).collect(Collectors.toList()));
		return user;
	}

	/** Checks everything that needs no database, and reports every failing field at once. */
	private Signup validate(SignupStore request) {
		List<String> errors = new ArrayList<>();
		Signup s = new Signup();
		s.firstName = text(errors, "firstName", request.getFirstName(), 100);
		s.lastName = text(errors, "lastName", request.getLastName(), 100);
		// 60 is the length of the store email column
		s.email = text(errors, "email", request.getEmail(), 60).toLowerCase(Locale.ROOT);
		s.storeName = text(errors, "name", request.getName(), 100);
		// the storefront upper-cases the store code taken from the URL
		s.code = text(errors, "code", request.getCode(), 50).toUpperCase(Locale.ROOT);
		s.phone = text(errors, "phone", request.getPhone(), 50);
		s.address = text(errors, "address", request.getAddress(), 255);
		s.city = text(errors, "city", request.getCity(), 100);
		s.postalCode = text(errors, "postalCode", request.getPostalCode(), 15);
		s.state = text(errors, "stateProvince", request.getStateProvince(), 100);
		s.country = text(errors, "country", request.getCountry(), 2).toUpperCase(Locale.ROOT);
		s.password = request.getPassword();
		s.repeatPassword = request.getRepeatPassword();

		if (!s.email.isEmpty() && !EMAIL_PATTERN.matcher(s.email).matches()) {
			errors.add("email: is not a valid email address");
		}
		if (!s.code.isEmpty() && !CODE_PATTERN.matcher(s.code).matches()) {
			errors.add("code: must be 3 to 50 letters, digits or underscores");
		}
		if (s.password == null || s.password.isEmpty()) {
			errors.add("password: is required");
		} else if (!securityFacade.validateUserPassword(s.password)) {
			errors.add("password: must be 6 to 12 characters with an upper case letter, a lower case letter and a digit");
		}
		if (s.repeatPassword == null || s.repeatPassword.isEmpty()) {
			errors.add("repeatPassword: is required");
		} else if (s.password != null && !securityFacade.matchRawPasswords(s.password, s.repeatPassword)) {
			errors.add("repeatPassword: does not match the password");
		}

		if (!errors.isEmpty()) {
			throw rejected(String.join("; ", errors));
		}
		return s;
	}

	private static String text(List<String> errors, String field, String value, int maxLength) {
		String trimmed = value == null ? "" : value.trim();
		if (trimmed.isEmpty()) {
			errors.add(field + ": is required");
		} else if (trimmed.length() > maxLength) {
			errors.add(field + ": must be at most " + maxLength + " characters");
		}
		return trimmed;
	}

	private static SignupException rejected(String message) {
		return new SignupException(HttpStatus.BAD_REQUEST, message);
	}

	/** Normalized request values. */
	private static final class Signup {
		private String firstName;
		private String lastName;
		private String email;
		private String password;
		private String repeatPassword;
		private String storeName;
		private String code;
		private String phone;
		private String address;
		private String city;
		private String postalCode;
		private String state;
		private String country;
	}
}
