package com.lylac.erp.gst;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.lylac.erp.gst.application.GstCalculator;
import com.lylac.erp.gst.domain.TaxSnapshot;

/** Golden-file tests of the GST rules (plan phase 4 acceptance): src/test/resources/gst/golden-cases.csv. */
class GstCalculatorGoldenTest {

	static Stream<Arguments> cases() throws Exception {
		List<Arguments> out = new ArrayList<>();
		try (BufferedReader r = new BufferedReader(new InputStreamReader(
				GstCalculatorGoldenTest.class.getResourceAsStream("/gst/golden-cases.csv"), StandardCharsets.UTF_8))) {
			String line;
			while ((line = r.readLine()) != null) {
				if (line.isBlank() || line.startsWith("#")) {
					continue;
				}
				String[] f = line.split(",", -1);
				out.add(Arguments.of((Object) f));
			}
		}
		return out.stream();
	}

	@ParameterizedTest(name = "{index}")
	@MethodSource("cases")
	void matchesTheGoldenCase(String[] f) {
		TaxSnapshot s = GstCalculator.calculate(new GstCalculator.Input("3004", new BigDecimal(f[1]), new BigDecimal(f[2]),
				new BigDecimal(f[3]), f[4], f[5].isEmpty() ? null : f[5], f[6].isEmpty() ? null : f[6],
				Boolean.parseBoolean(f[7]), GstCalculator.Mode.valueOf(f[8])));
		String name = f[0];
		assertEquals(new BigDecimal(f[9]), s.getTaxableValue(), name + " taxable");
		assertEquals(new BigDecimal(f[10]), s.getCgst(), name + " cgst");
		assertEquals(new BigDecimal(f[11]), s.getSgst(), name + " sgst");
		assertEquals(new BigDecimal(f[12]), s.getIgst(), name + " igst");
		assertEquals(new BigDecimal(f[13]), s.getCess(), name + " cess");
		assertEquals(f[14], s.getCategory(), name + " category");
		if ("INCLUSIVE".equals(f[8])) {
			assertEquals(new BigDecimal(f[1]), s.total(), name + ": an inclusive price is exactly taxable plus tax");
		}
	}

	@Test
	void aNegativeValueOrRateIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> GstCalculator.calculate(new GstCalculator.Input("3004",
				new BigDecimal("-1"), BigDecimal.TEN, BigDecimal.ZERO, "TAXABLE", "08", "08", false,
				GstCalculator.Mode.EXCLUSIVE)));
		assertThrows(IllegalArgumentException.class, () -> GstCalculator.calculate(new GstCalculator.Input("3004",
				BigDecimal.TEN, new BigDecimal("-5"), BigDecimal.ZERO, "TAXABLE", "08", "08", false,
				GstCalculator.Mode.EXCLUSIVE)));
	}

	@Test
	void cgstAndSgstAlwaysAddUpToTheTax() {
		for (int paise = 1; paise <= 5000; paise += 7) {
			for (String rate : List.of("5", "12", "18", "28")) {
				for (GstCalculator.Mode mode : GstCalculator.Mode.values()) {
					BigDecimal amount = BigDecimal.valueOf(paise, 2);
					TaxSnapshot s = GstCalculator.calculate(new GstCalculator.Input("3004", amount, new BigDecimal(rate),
							BigDecimal.ZERO, "TAXABLE", "08", "08", false, mode));
					BigDecimal expectedTax = mode == GstCalculator.Mode.INCLUSIVE ? amount.subtract(s.getTaxableValue())
							: amount.multiply(new BigDecimal(rate)).divide(BigDecimal.valueOf(100))
									.setScale(2, java.math.RoundingMode.HALF_UP);
					assertEquals(expectedTax, s.getCgst().add(s.getSgst()), amount + " at " + rate + " " + mode);
					assertEquals(true, s.getCgst().subtract(s.getSgst()).abs().compareTo(new BigDecimal("0.01")) <= 0);
				}
			}
		}
	}
}
