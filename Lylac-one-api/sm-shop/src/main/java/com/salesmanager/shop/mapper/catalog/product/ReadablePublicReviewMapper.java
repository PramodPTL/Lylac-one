package com.salesmanager.shop.mapper.catalog.product;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.salesmanager.core.model.catalog.product.review.ProductReview;
import com.salesmanager.core.model.catalog.product.review.ProductReviewDescription;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.mapper.Mapper;
import com.salesmanager.shop.model.catalog.product.ReadablePublicReview;

/**
 * Builds the public view of a product review (storefront plan R0, P1). It copies the rating, the
 * text, the month and the reviewer's first name, and nothing else from the customer record.
 */
@Component
public class ReadablePublicReviewMapper implements Mapper<ProductReview, ReadablePublicReview> {

  @Override
  public ReadablePublicReview convert(ProductReview source, MerchantStore store, Language language) {
    return merge(source, new ReadablePublicReview(), store, language);
  }

  @Override
  public ReadablePublicReview merge(ProductReview source, ReadablePublicReview target, MerchantStore store,
      Language language) {
    target.setId(source.getId());
    if (source.getReviewRating() != null) {
      target.setRating((int) Math.round(source.getReviewRating()));
    }
    target.setText(text(source.getDescriptions(), language));
    target.setMonth(month(source.getReviewDate()));
    target.setFirstName(firstName(source.getCustomer()));
    // R4 ties reviews to delivered orders; until then no review is verified or answered.
    target.setVerified(false);
    target.setEdited(false);
    return target;
  }

  public static String month(Date date) {
    return date == null ? null : new SimpleDateFormat("yyyy-MM").format(date);
  }

  public static String firstName(Customer customer) {
    if (customer == null || customer.getBilling() == null) {
      return null;
    }
    String first = customer.getBilling().getFirstName();
    if (first == null || first.isBlank()) {
      return null;
    }
    // only the first word: a full name typed into the first-name box must not leak the surname
    return first.trim().split("\\s+")[0];
  }

  private static String text(Set<ProductReviewDescription> descriptions, Language language) {
    if (descriptions == null || descriptions.isEmpty()) {
      return null;
    }
    ProductReviewDescription chosen = null;
    for (ProductReviewDescription description : descriptions) {
      if (chosen == null) {
        chosen = description;
      }
      if (language != null && description.getLanguage() != null
          && language.getId().equals(description.getLanguage().getId())) {
        chosen = description;
        break;
      }
    }
    return chosen.getDescription();
  }
}
