package com.salesmanager.shop.store.facade.customer;

import java.security.Principal;
import java.util.Date;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import jakarta.inject.Inject;

import com.salesmanager.core.business.utils.Validate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.modules.email.Email;
import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.business.services.reference.language.LanguageService;
import com.salesmanager.core.business.services.system.EmailService;
import com.salesmanager.core.model.common.CredentialsReset;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.constants.EmailConstants;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;
import com.salesmanager.shop.store.api.exception.RestApiException;
import com.salesmanager.shop.store.api.exception.ServiceRuntimeException;
import com.salesmanager.shop.store.api.exception.UnauthorizedException;
import com.salesmanager.shop.store.controller.customer.facade.v1.CustomerFacade;
import com.salesmanager.shop.utils.DateUtil;
import com.salesmanager.shop.utils.EmailUtils;
import com.salesmanager.shop.utils.FilePathUtils;
import com.salesmanager.shop.utils.ImageFilePath;
import com.salesmanager.shop.utils.LabelUtils;

@Service("customerFacadev1")
public class CustomerFacadeImpl implements CustomerFacade {

	private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(CustomerFacadeImpl.class);

	@Autowired
	private com.salesmanager.shop.store.controller.customer.facade.CustomerFacade customerFacade;

	@Autowired
	private CustomerService customerService;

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

	private static final String resetCustomerLink = "customer/%s/reset/%s"; // front
																			// url

	private static final String ACCOUNT_PASSWORD_RESET_TPL = "email_template_password_reset_request_customer.ftl";

	private static final String RESET_PASSWORD_LINK = "RESET_PASSWORD_LINK";

	private static final String RESET_PASSWORD_TEXT = "RESET_PASSWORD_TEXT";

	@Override
	public void authorize(Customer customer, Principal principal) {

		Validate.notNull(customer, "Customer cannot be null");
		Validate.notNull(principal, "Principal cannot be null");

		if (!principal.getName().equals(customer.getNick())) {
			throw new UnauthorizedException(
					"User [" + principal.getName() + "] unauthorized for customer [" + customer.getId() + "]");
		}

	}

	@Override
	public void requestPasswordReset(String customerName, String customerContextPath, MerchantStore store,
			Language language) {

		try {
			// get customer by user name
			// One account for every store (ADR 0017): look the sign-in name up across the platform.
			Customer customer = customerService.getByNick(customerName);

			if (customer == null) {
				// Answer the same as for a real account, so the reset form cannot be used to
				// find out which emails are registered (plan module 2.5).
				LOGGER.info("Password reset requested for an unknown customer in store [{}]", store.getCode());
				return;
			}

			// generates unique token
			String token = UUID.randomUUID().toString();

			Date expiry = DateUtil.addDaysToCurrentDate(2);

			CredentialsReset credsRequest = new CredentialsReset();
			credsRequest.setCredentialsRequest(token);
			credsRequest.setCredentialsRequestExpiry(expiry);
			customer.setCredentialsResetRequest(credsRequest);

			customerService.saveOrUpdate(customer);

			// reset password link
			// this will build http | https ://domain/contextPath
			String baseUrl = filePathUtils.buildBaseUrl(customerContextPath, store);

			// need to add link to controller receiving user reset password
			// request
			String customerResetLink = new StringBuilder().append(baseUrl)
					.append(String.format(resetCustomerLink, store.getCode(), token)).toString();

			queueResetEmail(customer, customerResetLink, token, store, lamguageService.toLocale(language, store));

		} catch (Exception e) {
			// Audit BUG-02 / SEC-06: the caller gets the same answer whether or not the account exists
			// and whatever happens next, so the form cannot tell which emails are registered.
			LOGGER.error("Password reset request for a customer of store [{}] failed", store.getCode(), e);
		}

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
		 * Update User in the database with token
		 * 
		 * Send reset token email
		 */

	}

	/**
	 * Audit BUG-02: the e-mail is queued in the outbox and sent by the job worker, which retries a
	 * failure. It used to be sent here, inside the request ({@code @Async} on a private method did
	 * nothing), so a mail failure became the caller's error and told them the account existed.
	 */
	private void queueResetEmail(Customer customer, String resetLink, String token, MerchantStore store,
			Locale locale) throws Exception {
		try {

			// creation of a user, send an email
			String[] storeEmail = { store.getStoreEmailAddress() };

			Map<String, String> templateTokens = emailUtils.createEmailObjectsMap(imageUtils.getContextPath(), store,
					messages, locale);
			templateTokens.put(EmailConstants.LABEL_HI, messages.getMessage("label.generic.hi", locale));
			templateTokens.put(EmailConstants.EMAIL_CUSTOMER_FIRSTNAME, customer.getBilling().getFirstName());
			templateTokens.put(RESET_PASSWORD_LINK, resetLink);
			templateTokens.put(RESET_PASSWORD_TEXT,
					messages.getMessage("email.reset.password.text", new String[] { store.getStorename() }, locale));
			templateTokens.put(EmailConstants.LABEL_LINK_TITLE,
					messages.getMessage("email.link.reset.password.title", locale));
			templateTokens.put(EmailConstants.LABEL_LINK, messages.getMessage("email.link", locale));
			templateTokens.put(EmailConstants.EMAIL_CONTACT_OWNER,
					messages.getMessage("email.contactowner", storeEmail, locale));

			Email email = new Email();
			email.setFrom(store.getStorename());
			email.setFromEmail(store.getStoreEmailAddress());
			email.setSubject(messages.getMessage("email.link.reset.password.title", locale));
			email.setTo(customer.getEmailAddress());
			email.setTemplateName(ACCOUNT_PASSWORD_RESET_TPL);
			email.setTemplateTokens(templateTokens);

			queuedEmails.queue(store, email, "password-reset:customer:" + customer.getId() + ":" + token);

		} catch (Exception e) {
			throw new Exception("Cannot queue the reset e-mail for the customer", e);
		}
	}

	@Override
	public void verifyPasswordRequestToken(String token, String store) {
		Validate.notNull(token, "ResetPassword token cannot be null");
		Validate.notNull(store, "Store code cannot be null");

		verifyCustomerLink(token, store);
		return;
	}

	@Override
	public void resetPassword(String password, String token, String store) {
		Validate.notNull(token, "ResetPassword token cannot be null");
		Validate.notNull(store, "Store code cannot be null");
		Validate.notNull(password, "New password cannot be null");

		Customer customer = verifyCustomerLink(token, store);// reverify
		customer.setPassword(passwordEncoder.encode(password));
		// A reset link works once (plan module 2.5).
		customer.getCredentialsResetRequest().setCredentialsRequest(null);
		customer.getCredentialsResetRequest().setCredentialsRequestExpiry(null);
		try {
			customerService.save(customer);
			// audit SEC-03: tokens issued before the reset stop working
			customerService.revokeTokens(customer.getId());
		} catch (ServiceException e) {
			throw new ServiceRuntimeException("Error while saving customer",e);
		}

	}

	private Customer verifyCustomerLink(String token, String store) {

		Customer customer = null;
		try {
			customer = customerService.getByPasswordResetToken(token);
			if (customer == null) {
				throw new ResourceNotFoundException(
						"Customer not fount for store [" + store + "] and token [" + token + "]");
			}

		} catch (Exception e) {
			throw new ServiceRuntimeException("Cannot verify customer token", e);
		}

		Date tokenExpiry = customer.getCredentialsResetRequest().getCredentialsRequestExpiry();

		// RestApiException answers 400; GenericRuntimeException came back as 500.
		if (tokenExpiry == null) {
			throw new RestApiException("400", "This reset link is no longer valid");
		}

		if (!DateUtil.dateBeforeEqualsDate(new Date(), tokenExpiry)) {
			throw new RestApiException("400", "This reset link has expired");
		}

		return customer;

	}

	@Override
	public boolean customerExists(String userName, MerchantStore store) {
	    return Optional.ofNullable(customerService.getByNick(userName))
	            .isPresent();
	}

}
