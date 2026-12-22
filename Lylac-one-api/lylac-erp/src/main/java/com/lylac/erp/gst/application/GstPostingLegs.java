package com.lylac.erp.gst.application;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.lylac.erp.accounting.application.PostingService.Leg;
import com.lylac.erp.accounting.domain.PostingRoles;
import com.lylac.erp.gst.domain.TaxSnapshot;

/**
 * Journal legs for the GST of documents (plan V4.5): output tax on sales is a credit to the output
 * accounts, input tax on purchases a debit to the input accounts. Cess goes with IGST's account
 * until a cess account is needed.
 */
public final class GstPostingLegs {

	private GstPostingLegs() {
	}

	public static List<Leg> output(List<TaxSnapshot> lines, String description) {
		Totals t = totals(lines);
		List<Leg> legs = new ArrayList<>();
		add(legs, Leg.credit(PostingRoles.OUTPUT_CGST, t.cgst, description));
		add(legs, Leg.credit(PostingRoles.OUTPUT_SGST, t.sgst, description));
		add(legs, Leg.credit(PostingRoles.OUTPUT_IGST, t.igst.add(t.cess), description));
		return legs;
	}

	public static List<Leg> input(List<TaxSnapshot> lines, String description) {
		Totals t = totals(lines);
		List<Leg> legs = new ArrayList<>();
		add(legs, Leg.debit(PostingRoles.INPUT_CGST, t.cgst, description));
		add(legs, Leg.debit(PostingRoles.INPUT_SGST, t.sgst, description));
		add(legs, Leg.debit(PostingRoles.INPUT_IGST, t.igst.add(t.cess), description));
		return legs;
	}

	private static void add(List<Leg> legs, Leg leg) {
		if (leg.debit().signum() != 0 || leg.credit().signum() != 0) {
			legs.add(leg);
		}
	}

	private record Totals(BigDecimal cgst, BigDecimal sgst, BigDecimal igst, BigDecimal cess) {
	}

	private static Totals totals(List<TaxSnapshot> lines) {
		BigDecimal c = BigDecimal.ZERO;
		BigDecimal s = BigDecimal.ZERO;
		BigDecimal i = BigDecimal.ZERO;
		BigDecimal x = BigDecimal.ZERO;
		for (TaxSnapshot l : lines) {
			c = c.add(l.getCgst());
			s = s.add(l.getSgst());
			i = i.add(l.getIgst());
			x = x.add(l.getCess());
		}
		return new Totals(c, s, i, x);
	}
}
