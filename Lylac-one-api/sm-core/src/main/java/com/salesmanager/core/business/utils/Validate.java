package com.salesmanager.core.business.utils;

/**
 * Argument checks used by the services, facades and mappers.
 *
 * <p>Replaces {@code org.jsoup.helper.Validate}, which the code used without declaring jsoup:
 * jsoup 1.7.2 only reached the classpath through Drools 7 {@code kie-ci} (Maven wagon), which
 * Drools 10 no longer needs. The methods keep the jsoup 1.7.2 behaviour exactly: every failed
 * check throws {@link IllegalArgumentException}, with the given message or the same default
 * message as jsoup.
 *
 * <p>Behaviour and messages follow {@code org.jsoup.helper.Validate} from jsoup 1.7.2
 * (Copyright (c) Jonathan Hedley, MIT License, https://jsoup.org/license).
 */
public final class Validate {

	private Validate() {
	}

	public static void notNull(Object obj) {
		if (obj == null) {
			throw new IllegalArgumentException("Object must not be null");
		}
	}

	public static void notNull(Object obj, String msg) {
		if (obj == null) {
			throw new IllegalArgumentException(msg);
		}
	}

	public static void isTrue(boolean val, String msg) {
		if (!val) {
			throw new IllegalArgumentException(msg);
		}
	}

	public static void notEmpty(String string, String msg) {
		if (string == null || string.length() == 0) {
			throw new IllegalArgumentException(msg);
		}
	}

}
