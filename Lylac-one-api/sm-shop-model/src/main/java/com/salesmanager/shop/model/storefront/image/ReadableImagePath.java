package com.salesmanager.shop.model.storefront.image;

import java.io.Serializable;

/** Where an uploaded store picture is served, as a path without a host (storefront plan §12). */
public class ReadableImagePath implements Serializable {

  private static final long serialVersionUID = 1L;

  private String path;

  public ReadableImagePath() {}

  public ReadableImagePath(String path) {
    this.path = path;
  }

  public String getPath() {
    return path;
  }

  public void setPath(String path) {
    this.path = path;
  }
}
