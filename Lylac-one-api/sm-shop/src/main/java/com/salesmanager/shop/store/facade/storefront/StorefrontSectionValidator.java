package com.salesmanager.shop.store.facade.storefront;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import com.salesmanager.core.business.services.catalog.category.CategoryService;
import com.salesmanager.core.business.services.storefront.PromotionGuard;
import com.salesmanager.core.business.services.catalog.product.ProductService;
import com.salesmanager.core.business.services.catalog.product.manufacturer.ManufacturerService;
import com.salesmanager.core.business.services.catalog.product.relationship.ProductRelationshipService;
import com.salesmanager.core.model.catalog.category.Category;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.manufacturer.Manufacturer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.shop.model.storefront.homepage.PersistableStoreHomepageSection;
import com.salesmanager.shop.store.api.exception.ServiceRuntimeException;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Checks home page sections saved by the new editor, with settings version 1 (storefront plan
 * §7.5). A problem answers 400 naming the section by position, and nothing is saved. Sections in
 * today's format (no version) keep today's lighter checks.
 *
 * <p>Ids must exist, be visible and belong to the store. Links are typed; there is no free web
 * address, so a banner cannot send a pharmacy's customer elsewhere.
 */
@Component
public class StorefrontSectionValidator {

  public static final int PRODUCT_ROWS_MAX = 8;

  private static final Set<String> COMMON = Set.of("v", "startsAt", "endsAt", "audience");
  private static final Set<String> AUDIENCES = Set.of("ALL", "GUEST", "SIGNED_IN");
  private static final Set<String> LINK_TYPES =
      Set.of("PRODUCT", "CATEGORY", "BRAND", "OFFERS", "ARTICLE", "ABOUT", "SEARCH", "CALL", "WHATSAPP");
  private static final Set<String> QUICK_ACTIONS = Set.of("WHATSAPP", "CALL", "BUY_AGAIN", "CATEGORIES", "OFFERS",
      "ORDERS");
  private static final Set<String> SOURCES = Set.of("FEATURED", "GROUP", "BEST_SELLERS", "BRAND", "NEWEST", "CATEGORY");
  private static final Set<String> STORE_INFO = Set.of("about", "contact", "hours", "licences", "policies");
  private static final Pattern GROUP_CODE = Pattern.compile("[A-Za-z0-9_-]{1,50}");

  /** Settings keys each type takes beyond the common ones. */
  private static final Map<String, Set<String>> KEYS = Map.ofEntries(
      Map.entry("HERO", Set.of("ctaText", "link")),
      Map.entry("BANNER_CAROUSEL", Set.of("slides", "autoplay")),
      Map.entry("BANNER", Set.of("ctaText", "link")),
      Map.entry("QUICK_ACTIONS", Set.of("actions")),
      Map.entry("CATEGORIES", Set.of("categoryIds", "limit")),
      Map.entry("HEALTH_CONCERNS", Set.of("categoryIds")),
      Map.entry("PRODUCT_ROW", Set.of("source", "categoryId", "brandId", "groupCode", "limit")),
      Map.entry("BRANDS", Set.of("brandIds", "limit")),
      Map.entry("BUY_AGAIN", Set.of("limit")),
      Map.entry("RECENTLY_VIEWED", Set.of("limit")),
      Map.entry("OFFER", Set.of()),
      // the store's live offer codes (storefront plan R3); hidden while the offers switch is off
      Map.entry("OFFERS", Set.of("limit")),
      Map.entry("REVIEWS", Set.of("limit")),
      Map.entry("ARTICLES", Set.of("articleIds", "limit")),
      Map.entry("FEATURES", Set.of("features")),
      Map.entry("FAQ", Set.of("items")),
      Map.entry("SEARCH_TERMS", Set.of("terms")),
      Map.entry("STORE_INFO", Set.of("show")),
      // today's "Shop at <store>" list with its category rows, so the editor can keep or move it
      Map.entry("CATALOGUE", Set.of()));

  private static final Set<String> SLIDE_KEYS =
      Set.of("image", "mobileImage", "alt", "title", "text", "ctaText", "link", "startsAt", "endsAt");

  private static final ObjectMapper JSON = new ObjectMapper();

  private final CategoryService categoryService;
  private final ManufacturerService manufacturerService;
  private final ProductService productService;
  private final ProductRelationshipService relationshipService;
  private final PromotionGuard promotionGuard;
  private final com.salesmanager.core.business.services.storefront.article.ArticleService articleService;

  public StorefrontSectionValidator(CategoryService categoryService, ManufacturerService manufacturerService,
      ProductService productService, ProductRelationshipService relationshipService, PromotionGuard promotionGuard,
      com.salesmanager.core.business.services.storefront.article.ArticleService articleService) {
    this.categoryService = categoryService;
    this.manufacturerService = manufacturerService;
    this.productService = productService;
    this.relationshipService = relationshipService;
    this.promotionGuard = promotionGuard;
    this.articleService = articleService;
  }

  /** The types this server knows; a stored section of any other type is kept as it is on save. */
  public static boolean isKnownType(String type) {
    return KEYS.containsKey(type) || isLegacyType(type);
  }

  /** Types the admin wrote before version 1 settings, which keep today's checks. */
  public static boolean isLegacyType(String type) {
    return type != null && (type.equals("IMAGE") || type.matches(".*(OFFER|PROMOTION|DISCOUNT).*"));
  }

  /** Whether the section's settings say version 1 or later (the new editor). */
  public static boolean isVersioned(String configuration) {
    if (StringUtils.isBlank(configuration)) {
      return false;
    }
    try {
      JsonNode node = JSON.readTree(configuration);
      return node.isObject() && node.path("v").isNumber() && node.path("v").asInt() >= 1;
    } catch (JacksonException e) {
      return false;
    }
  }

  /** Checks every versioned section, and the limit on product rows switched on. */
  public void check(List<PersistableStoreHomepageSection> sections, MerchantStore store) {
    int productRows = 0;
    for (int i = 0; i < sections.size(); i++) {
      PersistableStoreHomepageSection section = sections.get(i);
      if (!isVersioned(section.getConfiguration())) {
        continue;
      }
      String where = "Section " + (i + 1) + " (" + section.getSectionType() + ")";
      checkOne(section, store, where);
      if ("PRODUCT_ROW".equals(section.getSectionType()) && section.isActive()) {
        productRows++;
      }
    }
    if (productRows > PRODUCT_ROWS_MAX) {
      throw invalid("A home page can have at most " + PRODUCT_ROWS_MAX + " product rows switched on.");
    }
  }

  private void checkOne(PersistableStoreHomepageSection section, MerchantStore store, String where) {
    String type = section.getSectionType();
    Set<String> keys = KEYS.get(type);
    if (keys == null) {
      throw invalid(where + ": unknown section type.");
    }
    JsonNode settings = JSON.readTree(section.getConfiguration());
    for (Iterator<String> it = settings.propertyNames().iterator(); it.hasNext();) {
      String key = it.next();
      if (!COMMON.contains(key) && !keys.contains(key)) {
        throw invalid(where + ": unknown setting \"" + key + "\".");
      }
    }
    checkDates(settings, where);
    if (settings.has("audience") && !AUDIENCES.contains(settings.path("audience").asText())) {
      throw invalid(where + ": audience must be ALL, GUEST or SIGNED_IN.");
    }
    text(settings, "ctaText", 40, where);

    switch (type) {
      case "HERO", "BANNER" -> link(settings.get("link"), store, where);
      case "BANNER_CAROUSEL" -> carousel(settings, store, where, section);
      case "QUICK_ACTIONS" -> enumList(settings, "actions", QUICK_ACTIONS, 1, 6, where);
      case "CATEGORIES" -> {
        categories(settings, "categoryIds", 0, 50, store, where);
        limit(settings, 1, 24, where);
      }
      case "HEALTH_CONCERNS" -> categories(settings, "categoryIds", 1, 16, store, where);
      case "PRODUCT_ROW" -> productRow(settings, store, where);
      case "BRANDS" -> {
        brands(settings, "brandIds", 0, 50, store, where);
        limit(settings, 1, 24, where);
      }
      case "BUY_AGAIN", "RECENTLY_VIEWED" -> limit(settings, 1, 20, where);
      case "OFFERS" -> limit(settings, 1, 12, where);
      case "REVIEWS" -> limit(settings, 3, 10, where);
      case "ARTICLES" -> {
        // chosen library articles, which must be published; none chosen shows the latest (§9.4)
        java.util.Set<Long> chosen = ids(settings, "articleIds", 0, 12, where);
        if (!articleService.allLive(chosen)) {
          throw invalid(where + ": choose published articles from the library.");
        }
        limit(settings, 1, 12, where);
      }
      case "OFFER" -> {
        if (StringUtils.isBlank(section.getTitle())) {
          throw invalid(where + ": an offer needs a title.");
        }
      }
      case "FAQ" -> faq(settings, where);
      case "SEARCH_TERMS" -> terms(settings, where);
      case "STORE_INFO" -> enumList(settings, "show", STORE_INFO, 0, 5, where);
      case "FEATURES" -> features(settings, where);
      default -> {
        // CATALOGUE takes no settings beyond the common ones
      }
    }
  }

  private void checkDates(JsonNode settings, String where) {
    LocalDateTime starts = dateTime(settings, "startsAt", where);
    LocalDateTime ends = dateTime(settings, "endsAt", where);
    if (starts != null && ends != null && !ends.isAfter(starts)) {
      throw invalid(where + ": the end must be after the start.");
    }
  }

  private static LocalDateTime dateTime(JsonNode node, String key, String where) {
    if (!node.has(key) || node.get(key).isNull()) {
      return null;
    }
    String value = node.get(key).asText();
    if (!value.matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}")) {
      throw invalid(where + ": " + key + " must look like 2027-01-10T09:00 (India time).");
    }
    try {
      return LocalDateTime.parse(value);
    } catch (DateTimeParseException e) {
      throw invalid(where + ": " + key + " is not a real date and time.");
    }
  }

  private void carousel(JsonNode settings, MerchantStore store, String where, PersistableStoreHomepageSection section) {
    JsonNode slides = settings.get("slides");
    if (slides == null || !slides.isArray() || slides.isEmpty() || slides.size() > 8) {
      throw invalid(where + ": a carousel needs 1 to 8 slides.");
    }
    if (settings.has("autoplay") && !settings.get("autoplay").isBoolean()) {
      throw invalid(where + ": autoplay must be true or false.");
    }
    int n = 0;
    for (JsonNode slide : slides) {
      n++;
      String at = where + ", slide " + n;
      if (!slide.isObject()) {
        throw invalid(at + ": not a slide.");
      }
      for (Iterator<String> it = slide.propertyNames().iterator(); it.hasNext();) {
        String key = it.next();
        if (!SLIDE_KEYS.contains(key)) {
          throw invalid(at + ": unknown setting \"" + key + "\".");
        }
      }
      image(slide, "image", at);
      image(slide, "mobileImage", at);
      text(slide, "alt", 255, at);
      text(slide, "title", 255, at);
      text(slide, "text", 500, at);
      text(slide, "ctaText", 40, at);
      boolean hasTitle = StringUtils.isNotBlank(slide.path("title").asText(""));
      if (StringUtils.isNotBlank(slide.path("image").asText("")) && !hasTitle
          && StringUtils.isBlank(slide.path("alt").asText(""))) {
        throw invalid(at + ": a picture without a title needs a description (alt text).");
      }
      if (StringUtils.isBlank(slide.path("image").asText("")) && !hasTitle) {
        throw invalid(at + ": a slide needs a picture or a title.");
      }
      checkDates(slide, at);
      link(slide.get("link"), store, at);
    }
  }

  private void productRow(JsonNode settings, MerchantStore store, String where) {
    String source = settings.path("source").asText("");
    if (!SOURCES.contains(source)) {
      throw invalid(where + ": source must be one of " + String.join(", ", SOURCES) + ".");
    }
    limit(settings, 4, 12, where);
    switch (source) {
      case "CATEGORY" -> category(required(settings, "categoryId", where), store, where);
      case "BRAND" -> brand(required(settings, "brandId", where), store, where);
      case "GROUP" -> {
        String code = settings.path("groupCode").asText("");
        if (!GROUP_CODE.matcher(code).matches()) {
          throw invalid(where + ": choose a product group.");
        }
        if (relationshipService.getGroupDefinition(store, code).isEmpty()) {
          throw invalid(where + ": product group \"" + code + "\" does not exist in this store.");
        }
      }
      default -> {
        // FEATURED, BEST_SELLERS and NEWEST need nothing more
      }
    }
  }

  private void faq(JsonNode settings, String where) {
    JsonNode items = settings.get("items");
    if (items == null || !items.isArray() || items.isEmpty() || items.size() > 20) {
      throw invalid(where + ": an FAQ needs 1 to 20 questions.");
    }
    for (JsonNode item : items) {
      if (!item.isObject() || StringUtils.isBlank(item.path("question").asText(""))
          || StringUtils.isBlank(item.path("answer").asText(""))) {
        throw invalid(where + ": each question needs its answer.");
      }
      text(item, "question", 255, where);
      text(item, "answer", 1000, where);
    }
  }

  private void terms(JsonNode settings, String where) {
    JsonNode terms = settings.get("terms");
    if (terms == null || !terms.isArray() || terms.isEmpty() || terms.size() > 6) {
      throw invalid(where + ": add 1 to 6 suggested search terms.");
    }
    for (JsonNode term : terms) {
      if (!term.isString() || StringUtils.isBlank(term.asText()) || term.asText().length() > 40) {
        throw invalid(where + ": each search term is 1 to 40 characters.");
      }
    }
  }

  private void features(JsonNode settings, String where) {
    JsonNode features = settings.get("features");
    if (features == null) {
      return;
    }
    if (!features.isArray() || features.size() > 8) {
      throw invalid(where + ": up to 8 features.");
    }
  }

  private void link(JsonNode link, MerchantStore store, String where) {
    if (link == null || link.isNull()) {
      return;
    }
    if (!link.isObject()) {
      throw invalid(where + ": a link must name a type, such as {\"type\":\"CATEGORY\",\"id\":42}.");
    }
    String type = link.path("type").asText("");
    if (!LINK_TYPES.contains(type)) {
      throw invalid(where + ": links can go to a product, category, brand, offers, article, about page, search, "
          + "call or WhatsApp only.");
    }
    switch (type) {
      case "PRODUCT" -> product(required(link, "id", where), store, where);
      case "CATEGORY" -> category(required(link, "id", where), store, where);
      case "BRAND" -> brand(required(link, "id", where), store, where);
      case "SEARCH" -> {
        String term = link.path("term").asText("");
        if (StringUtils.isBlank(term) || term.length() > 100) {
          throw invalid(where + ": a search link needs a term of up to 100 characters.");
        }
      }
      // a published library article (release R5)
      case "ARTICLE" -> {
        long id = required(link, "id", where);
        if (!articleService.allLive(java.util.List.of(id))) {
          throw invalid(where + ": article " + id + " is not a published library article.");
        }
      }
      default -> {
        // OFFERS, ABOUT, CALL and WHATSAPP need nothing more
      }
    }
  }

  private void categories(JsonNode settings, String key, int min, int max, MerchantStore store, String where) {
    ids(settings, key, min, max, where).forEach(id -> category(id, store, where));
  }

  private void brands(JsonNode settings, String key, int min, int max, MerchantStore store, String where) {
    ids(settings, key, min, max, where).forEach(id -> brand(id, store, where));
  }

  private void category(long id, MerchantStore store, String where) {
    Category category = categoryService.getById(id, store.getId());
    if (category == null || category.getMerchantStore() == null
        || !store.getId().equals(category.getMerchantStore().getId()) || !category.isVisible()) {
      throw invalid(where + ": category " + id + " is not a visible category of this store.");
    }
  }

  private void brand(long id, MerchantStore store, String where) {
    Manufacturer brand = manufacturerService.getById(id);
    if (brand == null || brand.getMerchantStore() == null || !store.getId().equals(brand.getMerchantStore().getId())) {
      throw invalid(where + ": brand " + id + " is not a brand of this store.");
    }
  }

  private void product(long id, MerchantStore store, String where) {
    Product product = productService.retrieveById(id, store).orElse(null);
    if (!com.salesmanager.shop.store.facade.product.ProductVisibility.isPublishedIn(product, store, new java.util.Date())) {
      throw invalid(where + ": product " + id + " is not published in this store.");
    }
    // a banner never leads to a product that may not be promoted (§9.1, decision S1)
    if (!promotionGuard.promotable(java.util.List.of(id)).contains(id)) {
      throw invalid(where + ": product " + id + " cannot be promoted: it needs a prescription, has a drug schedule "
          + "or has no pharmacy details yet.");
    }
  }

  private static long required(JsonNode node, String key, String where) {
    JsonNode value = node.get(key);
    if (value == null || !value.canConvertToLong() || !value.isIntegralNumber() || value.asLong() <= 0) {
      throw invalid(where + ": " + key + " is required.");
    }
    return value.asLong();
  }

  private static Set<Long> ids(JsonNode node, String key, int min, int max, String where) {
    JsonNode list = node.get(key);
    if (list == null || list.isNull()) {
      if (min > 0) {
        throw invalid(where + ": choose at least " + min + ".");
      }
      return Set.of();
    }
    if (!list.isArray() || list.size() < min || list.size() > max) {
      throw invalid(where + ": choose " + min + " to " + max + ".");
    }
    Set<Long> ids = new HashSet<>();
    for (JsonNode id : list) {
      if (!id.isIntegralNumber() || id.asLong() <= 0) {
        throw invalid(where + ": " + key + " must be a list of ids.");
      }
      ids.add(id.asLong());
    }
    return ids;
  }

  private static void enumList(JsonNode node, String key, Set<String> allowed, int min, int max, String where) {
    JsonNode list = node.get(key);
    if (list == null || list.isNull()) {
      if (min > 0) {
        throw invalid(where + ": choose at least " + min + ".");
      }
      return;
    }
    if (!list.isArray() || list.size() < min || list.size() > max) {
      throw invalid(where + ": choose " + min + " to " + max + ".");
    }
    Set<String> seen = new HashSet<>();
    for (JsonNode value : list) {
      if (!allowed.contains(value.asText()) || !seen.add(value.asText())) {
        throw invalid(where + ": " + key + " can hold each of " + String.join(", ", allowed) + " once.");
      }
    }
  }

  private static void limit(JsonNode node, int min, int max, String where) {
    if (!node.has("limit")) {
      return;
    }
    JsonNode limit = node.get("limit");
    if (!limit.isIntegralNumber() || limit.asInt() < min || limit.asInt() > max) {
      throw invalid(where + ": limit must be from " + min + " to " + max + ".");
    }
  }

  private static void text(JsonNode node, String key, int max, String where) {
    JsonNode value = node.get(key);
    if (value == null || value.isNull()) {
      return;
    }
    if (!value.isString() || value.asText().length() > max) {
      throw invalid(where + ": " + key + " can have at most " + max + " characters.");
    }
  }

  private static void image(JsonNode node, String key, String where) {
    JsonNode value = node.get(key);
    if (value == null || value.isNull() || value.asText("").isEmpty()) {
      return;
    }
    Predicate<String> ok = s -> s.startsWith("/static/") || s.startsWith("https://");
    if (!value.isString() || value.asText().length() > 500 || !ok.test(value.asText())) {
      throw invalid(where + ": " + key + " must be an uploaded picture.");
    }
  }

  private static ServiceRuntimeException invalid(String message) {
    return new ServiceRuntimeException("400", message);
  }
}
