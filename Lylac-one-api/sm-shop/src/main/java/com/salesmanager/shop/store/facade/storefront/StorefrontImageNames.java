package com.salesmanager.shop.store.facade.storefront;

import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Locale;
import java.util.regex.Pattern;

import com.salesmanager.shop.constants.Constants;

/**
 * Names and addresses for store pictures (storefront plan §12). A stored file is named
 * {@code <random>-<cleaned name>}, so a second {@code banner.jpg} never replaces the first, and its
 * address is saved as a path without a host, so moving host does not break pictures.
 */
public final class StorefrontImageNames {

  /** 12 hexadecimal characters, a hyphen, then the cleaned name. */
  public static final Pattern UNIQUE_NAME = Pattern.compile("[0-9a-f]{12}-[a-z0-9][a-z0-9._-]*");

  /** Long enough to stay unique, short enough for CATEGORY.CATEGORY_IMAGE (100 characters). */
  private static final int BASE_MAX = 40;
  private static final SecureRandom RANDOM = new SecureRandom();

  private StorefrontImageNames() {}

  /** A unique stored name that keeps the uploaded name's extension, which decides the served type. */
  public static String uniqueName(String uploaded) {
    String name = uploaded == null ? "" : uploaded.trim().toLowerCase(Locale.ROOT);
    name = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1);
    int dot = name.lastIndexOf('.');
    String extension = dot >= 0 ? name.substring(dot + 1).replaceAll("[^a-z0-9]", "") : "";
    String base = (dot >= 0 ? name.substring(0, dot) : name).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
    if (base.isEmpty()) {
      base = "image";
    }
    if (base.length() > BASE_MAX) {
      base = base.substring(0, BASE_MAX).replaceAll("-+$", "");
    }
    byte[] random = new byte[6];
    RANDOM.nextBytes(random);
    return HexFormat.of().formatHex(random) + "-" + base + (extension.isEmpty() ? "" : "." + extension);
  }

  /** The path a store picture is served at, without a host: {@code /static/files/<store>/IMAGE/<name>}. */
  public static String path(String storeCode, String storedName) {
    return Constants.STATIC_URI + Constants.FILES_URI + "/" + storeCode + "/IMAGE/" + storedName;
  }

  /** Whether a stored name was made by {@link #uniqueName}, so its content never changes. */
  public static boolean isUnique(String storedName) {
    return storedName != null && UNIQUE_NAME.matcher(storedName).matches();
  }
}
