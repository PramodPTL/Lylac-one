package com.salesmanager.shop.model.storefront.offer;

import java.math.BigDecimal;

/** The offer an order used: code, title, discount and whether the use was given back (RELEASED). */
public record ReadableOrderOffer(String code, String title, BigDecimal discount, String status) {
}
