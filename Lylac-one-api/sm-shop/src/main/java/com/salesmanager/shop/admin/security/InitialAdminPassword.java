package com.salesmanager.shop.admin.security;

/**
 * Chooses the password of the superadmin created on an empty database (QA-BUG-019).
 * Local development keeps the documented "password"; every other profile needs
 * LYLAC_ADMIN_INITIAL_PASSWORD, at least 12 characters and not the old default.
 */
public final class InitialAdminPassword {

	static final String DEV_DEFAULT = "password";
	static final int MIN_LENGTH = 12;

	private InitialAdminPassword() {
	}

	public static String resolve(String configured, boolean devProfile) {
		String value = configured == null ? "" : configured.trim();
		if (value.isEmpty()) {
			if (devProfile) {
				return DEV_DEFAULT;
			}
			throw new IllegalStateException("Set LYLAC_ADMIN_INITIAL_PASSWORD (at least " + MIN_LENGTH
					+ " characters) before starting on an empty database outside the dev profile");
		}
		if (!devProfile && (value.length() < MIN_LENGTH || DEV_DEFAULT.equalsIgnoreCase(value))) {
			throw new IllegalStateException("LYLAC_ADMIN_INITIAL_PASSWORD must have at least " + MIN_LENGTH
					+ " characters and must not be the old default");
		}
		return value;
	}
}
