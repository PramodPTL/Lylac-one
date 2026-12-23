package com.salesmanager.core.business.modules.utils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.FactoryBean;
import org.springframework.context.EnvironmentAware;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

/**
 * The key that encrypts stored payment and shipping settings (ADR 0040). It comes from
 * {@code LYLAC_ENCRYPTION_KEY}: 16, 24 or 32 ASCII characters. Outside the {@code dev} profile the
 * application does not start without one, or with the key that used to be committed.
 */
public class EncryptionKey implements FactoryBean<String>, EnvironmentAware {

	private static final Logger LOGGER = LoggerFactory.getLogger(EncryptionKey.class);

	/** Not a secret: it lets a local database stay readable between runs. */
	private static final String DEV_KEY = "local-dev-only!!";
	/** SHA-256 of the old committed key, which is in the Git history and so is no longer a secret. */
	private static final String RETIRED = "ba0bc2ed59774a6b5946782d1d8382bbb267b9d7103e1ead510b0d4f285e415f";

	private Environment environment;
	private String configured;

	public void setConfigured(String configured) {
		this.configured = configured;
	}

	@Override
	public void setEnvironment(Environment environment) {
		this.environment = environment;
	}

	@Override
	public String getObject() {
		String key = environment.getProperty("LYLAC_ENCRYPTION_KEY", configured == null ? "" : configured);
		return resolve(key, environment.acceptsProfiles(Profiles.of("dev")));
	}

	static String resolve(String key, boolean devProfile) {
		String problem = problemWith(key);
		if (problem == null) {
			return key;
		}
		if (!devProfile) {
			throw new IllegalStateException("The encryption key (LYLAC_ENCRYPTION_KEY) " + problem
					+ ". Set it to 16, 24 or 32 random ASCII characters (ADR 0040).");
		}
		LOGGER.warn("LYLAC_ENCRYPTION_KEY {}; using the fixed local key (dev profile only)", problem);
		return DEV_KEY;
	}

	private static String problemWith(String key) {
		if (key == null || key.isBlank()) {
			return "is not set";
		}
		int length = key.getBytes(StandardCharsets.UTF_8).length;
		if (length != 16 && length != 24 && length != 32) {
			return "is not 16, 24 or 32 bytes long";
		}
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
			return RETIRED.equals(HexFormat.of().formatHex(digest)) ? "is the old committed key" : null;
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	@Override
	public Class<?> getObjectType() {
		return String.class;
	}
}
