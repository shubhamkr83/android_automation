package com.navo.qa.core;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Special Price Store arithmetic, kept free of the driver so it can be unit-tested. Mirrors the app's
 * {@code specialstore/SpecialStorePricing.kt} (percent off, rounded half-up) and {@code SpecialStoreCartState.kt}
 * (rupees still to shop before the store unlocks).
 */
public final class DealPricing {

	private DealPricing() {
	}

	/** Saving as a whole percent of {@code normal}, rounded half-up. */
	public static int offPercent(BigDecimal normal, BigDecimal deal) {
		if (deal.signum() <= 0 || normal.compareTo(deal) <= 0) {
			throw new IllegalArgumentException("No saving between normal " + normal + " and deal " + deal);
		}
		return normal.subtract(deal).multiply(BigDecimal.valueOf(100)).divide(normal, 0, RoundingMode.HALF_UP)
				.intValueExact();
	}

	/** Rupees of regular shopping still needed to unlock the store; 0 once the threshold is reached. */
	public static BigDecimal remaining(BigDecimal threshold, BigDecimal regularTotal) {
		return threshold.subtract(regularTotal).max(BigDecimal.ZERO);
	}
}
