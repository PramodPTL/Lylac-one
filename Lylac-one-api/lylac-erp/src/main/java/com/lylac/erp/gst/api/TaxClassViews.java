package com.lylac.erp.gst.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.lylac.erp.gst.application.TaxClassService;
import com.lylac.erp.gst.domain.TaxClassRate;

/** What the tax class screens read and send (GST fix plan phase 2). */
public final class TaxClassViews {

	private TaxClassViews() {
	}

	public record RateView(Long id, BigDecimal rate, BigDecimal cessRate, String category, LocalDate effectiveFrom,
			LocalDate effectiveTo, String note) {
		static RateView of(TaxClassRate r) {
			return r == null ? null : new RateView(r.getId(), r.getRate(), r.getCessRate(), r.getCategory(),
					r.getEffectiveFrom(), r.getEffectiveTo(), r.getNote());
		}
	}

	public record ClassView(Long id, String code, String name, String hsnPrefixes, boolean active, RateView current,
			List<RateView> rates) {
		static ClassView of(TaxClassService.ClassView v) {
			return new ClassView(v.taxClass().getId(), v.taxClass().getCode(), v.taxClass().getName(),
					v.taxClass().getHsnPrefixes(), v.taxClass().isActive(), RateView.of(v.current()),
					v.rates().stream().map(RateView::of).toList());
		}
	}

	public record NewClass(String code, String name, String hsnPrefixes, Boolean active) {
	}

	public record NewRate(BigDecimal rate, BigDecimal cessRate, String category, LocalDate effectiveFrom, String note) {
	}

	public record EndRate(LocalDate effectiveTo) {
	}

	/** Products to put in one class, from a date (default today); {@code hsnCode} given sets it for all of them. */
	public record Assignment(List<Long> productIds, Long taxClassId, String hsnCode, LocalDate effectiveFrom) {
	}
}
