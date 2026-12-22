package com.lylac.erp.audit.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.organisation.application.OrganisationService;
import com.salesmanager.core.business.services.user.UserService;
import com.salesmanager.core.model.user.User;

/**
 * Admin sign-in history (plan V1.7): success and failure, with IP and user agent, in the append-only
 * audit table. A failure to record never blocks a sign-in.
 */
@Component
public class SignInRecorder {

	private static final Logger LOG = LoggerFactory.getLogger(SignInRecorder.class);

	private final AuditService audit;
	private final UserService users;

	public SignInRecorder(AuditService audit, UserService users) {
		this.audit = audit;
		this.users = users;
	}

	@Transactional(readOnly = true)
	public void succeeded(String userName) {
		record(userName, true);
	}

	@Transactional(readOnly = true)
	public void failed(String userName) {
		record(userName, false);
	}

	private void record(String userName, boolean success) {
		try {
			User user = userName == null ? null : users.getByUserName(userName);
			Integer business = user == null || user.getMerchantStore() == null ? null
					: OrganisationService.businessOf(user.getMerchantStore()).getId();
			audit.recordSignIn(business, user == null ? null : user.getId(), userName, success);
		} catch (Exception e) {
			LOG.warn("Sign-in could not be recorded: {}", e.getMessage());
		}
	}
}
