package com.navo.qa.unit;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertThrows;

import java.math.BigDecimal;

import org.testng.annotations.Test;

import com.navo.qa.core.DealPricing;

public class DealPricingTest {

	private static BigDecimal rs(int rupees) {
		return BigDecimal.valueOf(rupees);
	}

	/** Prices and percents read on the phone (2026-12-31), plus an exact half that must round up. */
	@Test
	public void offPercentMatchesTheApp() {
		assertEquals(DealPricing.offPercent(rs(210), rs(99)), 53);
		assertEquals(DealPricing.offPercent(rs(200), rs(99)), 51);
		assertEquals(DealPricing.offPercent(rs(190), rs(99)), 48);
		assertEquals(DealPricing.offPercent(rs(315), rs(199)), 37);
		assertEquals(DealPricing.offPercent(rs(200), rs(175)), 13);
	}

	@Test
	public void offPercentNeedsASaving() {
		assertThrows(IllegalArgumentException.class, () -> DealPricing.offPercent(rs(99), rs(99)));
		assertThrows(IllegalArgumentException.class, () -> DealPricing.offPercent(rs(99), rs(0)));
	}

	@Test
	public void remainingStopsAtZero() {
		assertEquals(DealPricing.remaining(rs(10_000), rs(0)), rs(10_000));
		assertEquals(DealPricing.remaining(rs(10_000), rs(9_999)), rs(1));
		assertEquals(DealPricing.remaining(rs(10_000), rs(10_000)), rs(0));
		assertEquals(DealPricing.remaining(rs(10_000), rs(12_000)), rs(0));
	}
}
