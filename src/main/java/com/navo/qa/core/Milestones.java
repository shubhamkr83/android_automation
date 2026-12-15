package com.navo.qa.core;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Cart milestones, kept free of the driver so they can be unit-tested: the fixed tier ladder and, for a cart value,
 * the milestone coupon the cart should apply and the copy the cart bar's milestone pill should show.
 *
 * <p>The cart value is the cart's "Total Price" (items total): the bar's "View Parcel" amount, which the app also
 * compares with the tiers ({@code CartBarController}: {@code effectiveTotal = cartTotal}).
 *
 * <p>The ladder is fixed (it does not change by campaign or Remote Config). The Offers sheet lists the tiers but shows
 * only "Shop for ₹X more" for locked ones, so the thresholds are recorded here; read on device 2026-12-02 from the
 * sheet at a ₹4,140 cart (threshold = cart value + X). Free Delivery is a milestone without a coupon.
 */
public final class Milestones {

	/** One rung: what it unlocks as the app labels it, from which cart value, and its coupon (none for delivery). */
	public record Tier(String gift, int threshold, Optional<String> couponCode, int discount) {
		public boolean isCoupon() {
			return couponCode.isPresent();
		}

		/** Offers-sheet headline while locked ({@code CouponTier.unlockHeadline}). */
		public String headline() {
			return isCoupon() ? "Unlock extra " + gift : "Unlock " + gift;
		}

		boolean reachedBy(BigDecimal cartValue) {
			return cartValue.compareTo(BigDecimal.valueOf(threshold)) >= 0;
		}
	}

	/** A milestone coupon as the cart bill shows it: "MILESTONE250 Coupon Applied  - ₹250". */
	public record AppliedCoupon(String code, BigDecimal amount) {
	}

	public static final List<Tier> TIERS = List.of(
			new Tier("Free Delivery", 7_000, Optional.empty(), 0),
			coupon(250, 15_000),
			coupon(400, 25_000),
			coupon(600, 50_000),
			coupon(1_200, 1_00_000),
			coupon(3_200, 2_00_000),
			coupon(8_000, 5_00_000));

	/** Pill copy once every tier is unlocked ({@code cart_bar_all_unlocked}, {@code cart_bar_all_unlocked_sub}). */
	public static final String ALL_UNLOCKED_TITLE = "All rewards unlocked";
	public static final String ALL_UNLOCKED_SUBTITLE = "Place your order now";

	private static final Pattern COUPON_LABEL = Pattern.compile("^(\\S+) Coupon Applied$");

	private Milestones() {
	}

	private static Tier coupon(int discount, int threshold) {
		return new Tier("₹" + formatInr(discount) + " OFF", threshold, Optional.of("MILESTONE" + discount), discount);
	}

	/** The coupon tier the cart should apply: the highest one whose threshold the cart value has reached. */
	public static Optional<Tier> couponFor(BigDecimal cartValue) {
		Tier best = null;
		for (Tier tier : TIERS) {
			if (tier.isCoupon() && tier.reachedBy(cartValue)) {
				best = tier;
			}
		}
		return Optional.ofNullable(best);
	}

	/** The first tier not yet reached (what the pill offers next); empty once every tier is reached. */
	public static Optional<Tier> nextTier(BigDecimal cartValue) {
		return TIERS.stream().filter(t -> !t.reachedBy(cartValue)).findFirst();
	}

	/**
	 * Milestone pill title: the next tier's headline, or {@link #ALL_UNLOCKED_TITLE}. The pills (Home bar, listings,
	 * search) write the free-delivery reward in capitals, "Unlock FREE DELIVERY", while the Offers sheet keeps
	 * "Unlock Free Delivery" (app 2026-12-07, CouponOfferModel.kt unlockHeadlineStyled vs unlockHeadline).
	 */
	public static String pillTitle(BigDecimal cartValue) {
		return nextTier(cartValue)
				.map(t -> t.isCoupon() ? t.headline() : "Unlock " + t.gift().toUpperCase(java.util.Locale.ROOT))
				.orElse(ALL_UNLOCKED_TITLE);
	}

	/** Milestone pill subtitle: "Shop for ₹X more" with X = next threshold - cart value, or the all-unlocked line. */
	public static String pillSubtitle(BigDecimal cartValue) {
		return nextTier(cartValue).map(t -> shopForMore(t, cartValue)).orElse(ALL_UNLOCKED_SUBTITLE);
	}

	/** "Shop for ₹X more" for a tier not yet reached. */
	public static String shopForMore(Tier tier, BigDecimal cartValue) {
		return "Shop for ₹" + formatInr(BigDecimal.valueOf(tier.threshold()).subtract(cartValue).longValueExact())
				+ " more";
	}

	/** The milestone coupon line of a bill (label "CODE Coupon Applied"); empty when the bill shows none. */
	public static Optional<AppliedCoupon> appliedCoupon(Bill bill) {
		List<AppliedCoupon> found = bill.rowsOf(Bill.Role.ADJUSTMENT).stream()
				.map(row -> {
					Matcher m = COUPON_LABEL.matcher(row.label().trim());
					return m.matches() ? new AppliedCoupon(m.group(1), row.amount().abs()) : null;
				})
				.filter(c -> c != null).toList();
		if (found.size() > 1) {
			throw new IllegalStateException("Bill shows " + found.size() + " coupon lines: " + bill);
		}
		return found.stream().findFirst();
	}

	/**
	 * Checks the coupon amounts (0 = none) seen while items were removed, starting with the one before the first
	 * removal: they must never rise, and if the first was a coupon, a strictly lower tier (or none) must show up.
	 * Returns the problem, or empty when the sequence is fine.
	 */
	public static Optional<String> removalProblem(List<Integer> couponsSeen) {
		for (int i = 1; i < couponsSeen.size(); i++) {
			if (couponsSeen.get(i) > couponsSeen.get(i - 1)) {
				return Optional.of("Coupon rose from " + couponsSeen.get(i - 1) + " to " + couponsSeen.get(i)
						+ " while removing items: " + couponsSeen);
			}
		}
		if (!couponsSeen.isEmpty() && couponsSeen.get(0) > 0 && Collections.min(couponsSeen) >= couponsSeen.get(0)) {
			return Optional.of("Coupon never dropped below " + couponsSeen.get(0) + " while removing items: "
					+ couponsSeen);
		}
		return Optional.empty();
	}

	/** Indian digit grouping as the app shows rupees: 195860 → "1,95,860", 4140 → "4,140". */
	public static String formatInr(long amount) {
		String digits = Long.toString(Math.abs(amount));
		if (digits.length() > 3) {
			String head = digits.substring(0, digits.length() - 3);
			StringBuilder grouped = new StringBuilder();
			for (int i = head.length(); i > 0; i -= 2) {
				grouped.insert(0, head.substring(Math.max(0, i - 2), i) + (grouped.length() > 0 ? "," : ""));
			}
			digits = grouped + "," + digits.substring(digits.length() - 3);
		}
		return (amount < 0 ? "-" : "") + digits;
	}
}
