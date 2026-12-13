package com.salesmanager.core.business.modules.cms.impl;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Fully qualified name of a CMS node: the list of path elements below the root.
 *
 * Replaces {@code org.infinispan.tree.Fqn} (infinispan-tree was removed after Infinispan 9.x).
 * {@link #fromString(String)} parses exactly like the 9.4 {@code Fqn.fromString}: a leading "/" is
 * dropped, the rest is split on "/" with {@link String#split(String)} (so empty elements inside
 * the string are kept and trailing ones are dropped), and null, "" and "/" are the root.
 */
public final class CmsFqn {

	public static final String SEPARATOR = "/";

	public static final CmsFqn ROOT = new CmsFqn(Collections.emptyList());

	private final List<String> elements;

	private CmsFqn(List<String> elements) {
		this.elements = Collections.unmodifiableList(elements);
	}

	public static CmsFqn fromString(String stringRepresentation) {
		if (stringRepresentation == null || stringRepresentation.equals(SEPARATOR) || stringRepresentation.length() == 0) {
			return ROOT;
		}
		String toMatch = stringRepresentation.startsWith(SEPARATOR) ? stringRepresentation.substring(1) : stringRepresentation;
		return new CmsFqn(new ArrayList<>(Arrays.asList(toMatch.split(SEPARATOR))));
	}

	public static CmsFqn fromElements(List<String> elements) {
		return elements.isEmpty() ? ROOT : new CmsFqn(new ArrayList<>(elements));
	}

	/** Same as the 9.4 {@code Fqn.fromRelativeFqn(base, relative)}. */
	public static CmsFqn fromRelative(CmsFqn base, CmsFqn relative) {
		List<String> l = new ArrayList<>(base.elements);
		l.addAll(relative.elements);
		return fromElements(l);
	}

	/**
	 * Inverse of {@link #toPath()}.
	 */
	static CmsFqn fromPath(String path) {
		if (SEPARATOR.equals(path)) {
			return ROOT;
		}
		return new CmsFqn(new ArrayList<>(Arrays.asList(path.substring(1).split(SEPARATOR, -1))));
	}

	public List<String> getElements() {
		return elements;
	}

	public int size() {
		return elements.size();
	}

	public boolean isRoot() {
		return elements.isEmpty();
	}

	public String getLastElement() {
		return isRoot() ? null : elements.get(elements.size() - 1);
	}

	public CmsFqn getParent() {
		return isRoot() ? this : fromElements(elements.subList(0, elements.size() - 1));
	}

	/**
	 * Storage form: "/" followed by the elements joined with "/"; the root is "/". Elements never
	 * contain "/" (they come from {@link #fromString(String)}), so this is one-to-one.
	 */
	public String toPath() {
		return SEPARATOR + String.join(SEPARATOR, elements);
	}

	@Override
	public boolean equals(Object o) {
		return o instanceof CmsFqn && ((CmsFqn) o).elements.equals(elements);
	}

	@Override
	public int hashCode() {
		return elements.hashCode();
	}

	@Override
	public String toString() {
		return toPath();
	}
}
