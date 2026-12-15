package com.navo.qa.core;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Free delivery, kept free of the driver so it can be unit-tested: when the cart charges delivery, and the hint the
 * cart bill shows under a paid Delivery row.
 *
 * <p>Both key off the cart's "Total Price" (backend {@code cartTotal}, the bill's {@code tvMrpText},
 * {@link Bill.Role#ITEMS_TOTAL}). Backend ({@code backend-api src/lib/cart/cartPricing.ts computeDeliveryFee},
 * {@code pricingConfig.ts DELIVERY_FEE_WAIVER_MIN = 7000}): delivery is charged when 0 &lt; cartTotal &lt; ₹7,000,
 * free at or above. App ({@code sellerprofile/presentation/adapter/FreeDeliveryHint.kt}, bound by
 * {@code PriceDetailsViewHolder.bindDeliveryHint}): the hint shows only when the buyer is eligible, the delivery fee
 * is above 0 and the cart is below the threshold; threshold and eligibility come from Remote Config
 * ({@code free_delivery_unlocked} = 7000, {@code free_delivery_enabled} = true, {@code free_delivery_all_buyers} =
 * true by default, so every buyer is eligible unless RC says otherwise).
 */
public final class FreeDelivery {

	/** Cart value from which delivery is free: RC {@code free_delivery_unlocked} default and backend waiver minimum. */
	public static final int THRESHOLD = 7_000;

	private FreeDelivery() {
	}

	/** Eligibility as {@code FreeDeliveryHint.text}: enabled, and for every buyer or this one is a repeat buyer. */
	public static boolean eligible(boolean enabled, boolean allBuyers, boolean repeatBuyer) {
		return enabled && (allBuyers || repeatBuyer);
	}

	/** True when the backend charges delivery for this cart value ({@code computeDeliveryFee}). */
	public static boolean deliveryCharged(BigDecimal cartTotal) {
		return cartTotal.signum() > 0 && cartTotal.compareTo(BigDecimal.valueOf(THRESHOLD)) < 0;
	}

	/**
	 * The hint the bill should show ({@code FreeDeliveryHint.remaining} + {@code bill_delivery_free_hint}), e.g.
	 * "Free above ₹7,000 (Unlock by adding ₹2,430 more)"; empty when it should be hidden. {@code deliveryFee} is empty
	 * when the bill shows no Delivery row ("FREE" reads as 0).
	 */
	public static Optional<String> hint(Optional<BigDecimal> deliveryFee, BigDecimal cartTotal, boolean eligible) {
		if (!eligible || deliveryFee.isEmpty() || deliveryFee.get().signum() <= 0) {
			return Optional.empty();
		}
		BigDecimal left = BigDecimal.valueOf(THRESHOLD).subtract(cartTotal.max(BigDecimal.ZERO));
		if (left.signum() <= 0) {
			return Optional.empty();
		}
		return Optional.of("Free above ₹" + Milestones.formatInr(THRESHOLD) + " (Unlock by adding ₹"
				+ Milestones.formatInr(left.longValueExact()) + " more)");
	}
}
