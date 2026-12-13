package com.salesmanager.test.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Calendar;
import java.util.Date;

import org.junit.jupiter.api.Test;
import org.kie.api.runtime.KieSession;
import org.kie.internal.io.ResourceFactory;

import com.salesmanager.core.business.configuration.DroolsBeanFactory;
import com.salesmanager.core.business.modules.integration.shipping.impl.DecisionResponse;
import com.salesmanager.core.business.modules.integration.shipping.impl.ShippingInputParameters;
import com.salesmanager.core.business.modules.order.total.OrderTotalInputParameters;
import com.salesmanager.core.business.modules.order.total.OrderTotalResponse;

/**
 * Characterization tests for the four Drools rule files (stack modernization plan, B1).
 * They record what the rules return today, so the Drools upgrade (B3/B4) can show that
 * the results stay the same. The sessions are built the way the production modules build
 * them: DroolsBeanFactory.getKieSession(classpath resource).
 */
public class DroolsRulesCharacterizationTest {

	private static final String RULES = "com/salesmanager/drools/rules/";

	private KieSession session(String drl) {
		return new DroolsBeanFactory().getKieSession(ResourceFactory.newClassPathResource(RULES + drl));
	}

	private DecisionResponse shipping(String drl, ShippingInputParameters input) {
		KieSession kieSession = session(drl);
		DecisionResponse resp = new DecisionResponse();
		try {
			kieSession.insert(input);
			kieSession.setGlobal("decision", resp);
			kieSession.fireAllRules();
		} finally {
			kieSession.dispose();
		}
		return resp;
	}

	private OrderTotalResponse promo(OrderTotalInputParameters input) {
		KieSession kieSession = session("PromoCoupon.drl");
		OrderTotalResponse resp = new OrderTotalResponse();
		try {
			kieSession.insert(input);
			kieSession.setGlobal("total", resp);
			kieSession.fireAllRules();
		} finally {
			kieSession.dispose();
		}
		return resp;
	}

	private static ShippingInputParameters parcel(long weight, long size, String country, String province) {
		ShippingInputParameters p = new ShippingInputParameters();
		p.setWeight(weight);
		p.setSize(size);
		p.setCountry(country);
		p.setProvince(province);
		return p;
	}

	private static ShippingInputParameters distance(long km) {
		ShippingInputParameters p = new ShippingInputParameters();
		p.setDistance(km);
		return p;
	}

	private static Date date(int year, int month, int day) {
		Calendar c = Calendar.getInstance();
		c.clear();
		c.set(year, month, day);
		return c.getTime();
	}

	// ShippingDecision.drl (used by ShippingDecisionPreProcessorImpl)

	/**
	 * Intended change (owner decision, 2026-12-13): the "Shipping decision Canada Post" rule
	 * was deleted together with the Canada Post module. Before, a small Canadian parcel
	 * selected "canadapost"; now no rule selects a module for it.
	 */
	@Test
	public void shippingDecisionSmallCanadianParcelSelectsNothing() {
		assertNull(shipping("ShippingDecision.drl", parcel(10, 20, "CA", "ON")).getModuleName());
		assertNull(shipping("ShippingDecision.drl", parcel(10, 20, "CA", "QC")).getModuleName());
	}

	@Test
	public void shippingDecisionHeavyQuebecParcelSelectsPriceByDistance() {
		assertEquals("priceByDistance",
				shipping("ShippingDecision.drl", parcel(100, 20, "CA", "QC")).getModuleName());
		assertEquals("priceByDistance",
				shipping("ShippingDecision.drl", parcel(10, 100, "CA", "QC")).getModuleName());
	}

	@Test
	public void shippingDecisionHeavyParcelOutsideQuebecSelectsNothing() {
		assertNull(shipping("ShippingDecision.drl", parcel(100, 20, "CA", "ON")).getModuleName());
	}

	@Test
	public void shippingDecisionOutsideCanadaSelectsNothing() {
		assertNull(shipping("ShippingDecision.drl", parcel(10, 20, "US", "NY")).getModuleName());
		assertNull(shipping("ShippingDecision.drl", parcel(100, 100, "IN", "MH")).getModuleName());
	}

	@Test
	public void shippingDecisionBoundaryWeightAndSizeSelectNothing() {
		// weight 62 and size 66 match neither "< 62 / < 66" nor "> 62 || > 66"
		assertNull(shipping("ShippingDecision.drl", parcel(62, 66, "CA", "QC")).getModuleName());
	}

	// PriceByDistance.drl (used by CustomShippingQuoteRules)

	@Test
	public void priceByDistanceUpTo530Km() {
		assertEquals(PRICE_BY_DISTANCE_AT_OR_UNDER_530, shipping("PriceByDistance.drl", distance(10)).getCustomPrice());
		assertEquals(PRICE_BY_DISTANCE_AT_OR_UNDER_530, shipping("PriceByDistance.drl", distance(530)).getCustomPrice());
	}

	@Test
	public void priceByDistanceFrom531To3550Km() {
		assertEquals("140", shipping("PriceByDistance.drl", distance(531)).getCustomPrice());
		assertEquals("140", shipping("PriceByDistance.drl", distance(3550)).getCustomPrice());
	}

	@Test
	public void priceByDistanceOver3550KmHasNoPrice() {
		assertNull(shipping("PriceByDistance.drl", distance(3551)).getCustomPrice());
	}

	// PriceByDistance2.drl (not referenced by code today; characterized for the upgrade)

	@Test
	public void priceByDistance2Bands() {
		assertEquals("75", shipping("PriceByDistance2.drl", distance(40)).getCustomPrice());
		assertEquals("120", shipping("PriceByDistance2.drl", distance(41)).getCustomPrice());
		assertEquals("120", shipping("PriceByDistance2.drl", distance(80)).getCustomPrice());
		assertEquals("140", shipping("PriceByDistance2.drl", distance(81)).getCustomPrice());
		assertEquals("140", shipping("PriceByDistance2.drl", distance(2550)).getCustomPrice());
		assertNull(shipping("PriceByDistance2.drl", distance(2551)).getCustomPrice());
	}

	// PromoCoupon.drl (used by PromoCodeCalculatorModule)

	@Test
	public void promoCouponBeforeExpiryGivesTenPercent() {
		OrderTotalInputParameters input = new OrderTotalInputParameters();
		input.setPromoCode("Test1234");
		input.setDate(date(2025, Calendar.OCTOBER, 1));
		assertEquals(Double.valueOf(0.10), promo(input).getDiscount());
	}

	@Test
	public void promoCouponAfterExpiryGivesNothing() {
		OrderTotalInputParameters input = new OrderTotalInputParameters();
		input.setPromoCode("Test1234");
		input.setDate(date(2025, Calendar.NOVEMBER, 1));
		assertNull(promo(input).getDiscount());
	}

	@Test
	public void promoCouponWrongCodeGivesNothing() {
		OrderTotalInputParameters input = new OrderTotalInputParameters();
		input.setPromoCode("OTHER");
		input.setDate(date(2025, Calendar.OCTOBER, 1));
		assertNull(promo(input).getDiscount());
	}

	/**
	 * At 530 km or less both rules of PriceByDistance.drl match; the value below is the
	 * one Drools 7 leaves in the response: the 3550 km rule fires last, so 530 km or less
	 * also gives 140, not 75. This is current behaviour, recorded as is.
	 */
	private static final String PRICE_BY_DISTANCE_AT_OR_UNDER_530 = "140";

}
