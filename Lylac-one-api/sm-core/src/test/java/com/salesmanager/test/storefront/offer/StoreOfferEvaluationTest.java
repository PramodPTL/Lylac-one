package com.salesmanager.test.storefront.offer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.salesmanager.core.business.repositories.storefront.offer.OrderProductDiscountRepository;
import com.salesmanager.core.business.repositories.storefront.offer.StoreOfferRedemptionRepository;
import com.salesmanager.core.business.repositories.storefront.offer.StoreOfferRepository;
import com.salesmanager.core.business.services.storefront.PromotionGuard;
import com.salesmanager.core.business.services.storefront.StorefrontFeatures;
import com.salesmanager.core.business.services.storefront.offer.StoreOfferService;
import com.salesmanager.core.business.services.storefront.offer.StoreOfferService.Evaluation;
import com.salesmanager.core.business.services.storefront.offer.StoreOfferService.Line;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.storefront.offer.StoreOffer;

/**
 * The rules of §9.2 on one offer, without a database: eligible lines, minimum order, dates in India
 * time with the end minute included, limits and sign-in, and the order of the refusals.
 */
class StoreOfferEvaluationTest {

	private static final Instant START = LocalDateTime.of(2027, 1, 1, 0, 0).atZone(StoreOfferService.INDIA).toInstant();
	private static final Instant END = LocalDateTime.of(2027, 1, 31, 23, 59).atZone(StoreOfferService.INDIA).toInstant();
	private static final Instant DURING = START.plusSeconds(86_400);

	private final StoreOfferRepository offers = mock(StoreOfferRepository.class);
	private final StoreOfferRedemptionRepository redemptions = mock(StoreOfferRedemptionRepository.class);
	private StoreOfferService service;
	private StoreOffer offer;
	private MerchantStore store;

	@BeforeEach
	void setUp() {
		service = new StoreOfferService(offers, redemptions, mock(OrderProductDiscountRepository.class),
				mock(PromotionGuard.class), mock(StorefrontFeatures.class));
		store = new MerchantStore();
		store.setId(1);
		offer = new StoreOffer();
		offer.setId(7L);
		offer.setMerchantId(1);
		offer.setCode("SAVE10");
		offer.setTitle("10% off");
		offer.setKind(StoreOffer.Kind.PERCENT);
		offer.setValue(new BigDecimal("10"));
		offer.setStartsAt(START);
		offer.setEndsAt(END);
		offer.setStatus(StoreOffer.Status.ACTIVE);
		offer.setUsedCount(0);
		when(offers.findByStoreAndCode(any(), anyString())).thenReturn(Optional.empty());
		when(offers.findByStoreAndCode(1, "SAVE10")).thenReturn(Optional.of(offer));
	}

	private static Line otc(String sku, String value, Long... categories) {
		return new Line(sku, (long) sku.hashCode(), new BigDecimal(value), Set.of(categories), true);
	}

	private static Line rx(String sku, String value) {
		return new Line(sku, (long) sku.hashCode(), new BigDecimal(value), Set.of(), false);
	}

	private Evaluation evaluate(List<Line> lines, Long customer, Instant now) {
		return service.evaluate(store, "SAVE10", lines, customer, now);
	}

	@Test
	void aPrescriptionLineIsNeverDiscounted() {
		Evaluation e = evaluate(List.of(otc("OTC", "200.00"), rx("RX", "500.00")), null, DURING);
		assertTrue(e.valid());
		assertEquals(new BigDecimal("20.00"), e.application().total());
		assertNull(e.application().discountBySku().get("RX"));
		Evaluation onlyRx = evaluate(List.of(rx("RX", "500.00")), null, DURING);
		assertEquals("OFFER_NO_ELIGIBLE_ITEMS", onlyRx.errorCode());
	}

	@Test
	void theMinimumCountsEveryLineBeforeDiscountAndSaysHowMuchIsMissing() {
		offer.setMinOrder(new BigDecimal("600.00"));
		Evaluation shortBy = evaluate(List.of(otc("OTC", "200.00"), rx("RX", "350.00")), null, DURING);
		assertEquals("OFFER_MIN_ORDER", shortBy.errorCode());
		assertEquals(new BigDecimal("50.00"), shortBy.amountToUnlock());
		// prescription lines count toward the minimum but are not discounted
		Evaluation met = evaluate(List.of(otc("OTC", "200.00"), rx("RX", "400.00")), null, DURING);
		assertTrue(met.valid());
		assertEquals(new BigDecimal("20.00"), met.application().total());
	}

	@Test
	void categoriesIncludeTheirSubcategories() {
		offer.getCategoryIds().add(5L);
		Evaluation e = evaluate(List.of(otc("IN", "100.00", 5L, 9L), otc("OUT", "100.00", 3L)), null, DURING);
		assertTrue(e.valid());
		assertEquals(Set.of("IN"), e.application().discountBySku().keySet());
	}

	@Test
	void flatAndCappedOffersAddUp() {
		offer.setKind(StoreOffer.Kind.FLAT);
		offer.setValue(new BigDecimal("500.00"));
		assertEquals(new BigDecimal("300.00"), evaluate(List.of(otc("A", "100.00"), otc("B", "200.00")), null, DURING)
				.application().total());
		offer.setKind(StoreOffer.Kind.PERCENT);
		offer.setValue(new BigDecimal("50"));
		offer.setMaxDiscount(new BigDecimal("100.00"));
		Evaluation capped = evaluate(List.of(otc("A", "100.00"), otc("B", "200.00")), null, DURING);
		assertEquals(new BigDecimal("100.00"), capped.application().total());
		assertEquals(new BigDecimal("33.33"), capped.application().discountBySku().get("A"));
		assertEquals(new BigDecimal("66.67"), capped.application().discountBySku().get("B"));
	}

	@Test
	void datesAreIndiaTimeAndTheEndMinuteIsIncluded() {
		List<Line> lines = List.of(otc("A", "100.00"));
		assertEquals("OFFER_NOT_STARTED", evaluate(lines, null, START.minusSeconds(1)).errorCode());
		assertTrue(evaluate(lines, null, START).valid());
		assertTrue(evaluate(lines, null, END.plusSeconds(59)).valid(), "23:59:59 on the last day still counts");
		assertEquals("OFFER_ENDED", evaluate(lines, null, END.plusSeconds(60)).errorCode());
		offer.setStatus(StoreOffer.Status.ENDED);
		assertEquals("OFFER_ENDED", evaluate(lines, null, DURING).errorCode());
	}

	@Test
	void limitsAndSignIn() {
		List<Line> lines = List.of(otc("A", "100.00"));
		offer.setTotalLimit(3);
		offer.setUsedCount(3);
		assertEquals("OFFER_USED_UP", evaluate(lines, null, DURING).errorCode());
		offer.setUsedCount(2);
		assertTrue(evaluate(lines, null, DURING).valid());

		offer.setCustomerLimit(1);
		assertEquals("OFFER_SIGN_IN", evaluate(lines, null, DURING).errorCode());
		when(redemptions.usesByCustomer(7L, 41L)).thenReturn(1L);
		assertEquals("OFFER_CUSTOMER_LIMIT", evaluate(lines, 41L, DURING).errorCode());
		assertTrue(evaluate(lines, 42L, DURING).valid());
	}

	@Test
	void anotherStoresCodeIsNotValidHere() {
		MerchantStore other = new MerchantStore();
		other.setId(2);
		Evaluation e = service.evaluate(other, "SAVE10", List.of(otc("A", "100.00")), null, DURING);
		assertFalse(e.valid());
		assertEquals("OFFER_NOT_FOUND", e.errorCode());
		assertEquals("This code is not valid at this pharmacy.", e.message());
	}
}
