package com.lylac.erp.accounting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.lylac.erp.accounting.application.ChartTemplate;
import com.lylac.erp.accounting.application.PostingService;
import com.lylac.erp.accounting.domain.PostingRoles;

class AccountingUnitTest {

	@Test
	void regularChartHasInputAndOutputGstAndNoCompositionTax() {
		Set<String> roles = roles("REGULAR");
		assertTrue(roles.containsAll(Set.of(PostingRoles.INPUT_CGST, PostingRoles.OUTPUT_IGST, PostingRoles.STOCK,
				PostingRoles.COGS, PostingRoles.PAYABLE, PostingRoles.RECEIVABLE)));
		assertFalse(roles.contains(PostingRoles.COMPOSITION_TAX));
	}

	@Test
	void compositionChartCannotTakeInputCreditOrChargeGst() {
		Set<String> roles = roles("COMPOSITION");
		assertFalse(roles.contains(PostingRoles.INPUT_CGST));
		assertFalse(roles.contains(PostingRoles.OUTPUT_CGST));
		assertTrue(roles.contains(PostingRoles.COMPOSITION_TAX));
		assertTrue(roles.contains(PostingRoles.COMPOSITION_TAX_PAYABLE));
	}

	@Test
	void everyTemplateHasUniqueCodesAndRolesAndParentsThatExist() {
		for (String scheme : List.of("REGULAR", "COMPOSITION", "UNREGISTERED")) {
			List<ChartTemplate.Line> lines = ChartTemplate.forScheme(scheme);
			Set<String> codes = new HashSet<>();
			Set<String> roles = new HashSet<>();
			for (ChartTemplate.Line l : lines) {
				assertTrue(codes.add(l.code()), scheme + " code " + l.code());
				if (l.role() != null) {
					assertTrue(roles.add(l.role()), scheme + " role " + l.role());
				}
				if (l.parent() == null) {
					assertTrue(l.group());
				} else {
					assertTrue(codes.contains(l.parent()), "parent before child: " + l.code());
				}
				if (l.group()) {
					assertNull(l.role(), "groups take no postings");
				}
			}
		}
	}

	@Test
	void moneyRoundsHalfUpToPaise() {
		assertEquals(new BigDecimal("10.13"), PostingService.money(new BigDecimal("10.125")));
		assertEquals(new BigDecimal("0.00"), PostingService.money(null));
	}

	private static Set<String> roles(String scheme) {
		return ChartTemplate.forScheme(scheme).stream().map(ChartTemplate.Line::role).filter(r -> r != null)
				.collect(Collectors.toSet());
	}
}
