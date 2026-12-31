package com.lylac.erp.catalog.domain;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/**
 * The fixed list of unit names (units plan, decision 5): a new base unit or pack is chosen from it, so "TAB",
 * "TABS" and "TABLET" never become three units. Names saved before the list keep working where they are.
 *
 * <p>Each name is marked as a base unit (the smallest thing sold, in which stock is counted), a pack, or both, and
 * carries its GST unit quantity code (UQC) for the HSN summary. <b>The GST codes are to be confirmed by a CA</b>
 * against the GST portal's list before the report is used; see ADR 0055.
 */
public enum UnitCode {

	TABLET(true, false, "TBS"),
	CAPSULE(true, false, "NOS"),
	BOTTLE(true, false, "BTL"),
	TUBE(true, false, "TUB"),
	SACHET(true, false, "NOS"),
	VIAL(true, false, "NOS"),
	AMPOULE(true, false, "NOS"),
	PIECE(true, false, "NOS"),
	TIN(true, true, "NOS"),
	JAR(true, true, "NOS"),
	BOX(true, true, "BOX"),
	STRIP(true, true, "NOS"),
	CARTON(false, true, "NOS"),
	/** What a product is counted in until its base unit is set; kept so that older products keep working. */
	UNIT(true, false, "OTH");

	/** The GST codes above have not been checked by a CA. */
	public static final boolean GST_CODES_CONFIRMED = false;

	private final boolean base;
	private final boolean pack;
	private final String gstCode;

	UnitCode(boolean base, boolean pack, String gstCode) {
		this.base = base;
		this.pack = pack;
		this.gstCode = gstCode;
	}

	public boolean isBase() {
		return base;
	}

	public boolean isPack() {
		return pack;
	}

	public String getGstCode() {
		return gstCode;
	}

	/** The listed unit of that name, whatever its case and spaces. */
	public static Optional<UnitCode> of(String name) {
		if (name == null || name.isBlank()) {
			return Optional.empty();
		}
		String code = name.trim().toUpperCase(Locale.ROOT);
		return Arrays.stream(values()).filter(u -> u.name().equals(code)).findFirst();
	}

	/** The GST unit code of a base unit; a name not on the list (saved before it) counts as other. */
	public static String gstCodeOf(String unit) {
		return of(unit).map(UnitCode::getGstCode).orElse("OTH");
	}
}
