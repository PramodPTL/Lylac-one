package com.salesmanager.shop.store.api;

/** The most rows one request to a public list can ask for (system audit BE-10). */
public final class PageSize {

  /** The admin's product ordering screen asks for this many. */
  public static final int MAX = 200;

  private PageSize() {}

  public static int cap(int requested) {
    return Math.min(requested, MAX);
  }
}
