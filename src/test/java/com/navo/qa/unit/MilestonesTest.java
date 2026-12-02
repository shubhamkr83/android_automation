package com.navo.qa.unit;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.testng.annotations.Test;

import com.navo.qa.core.Bill;
import com.navo.qa.core.Bill.Role;
import com.navo.qa.core.Milestones;
import com.navo.qa.core.Milestones.AppliedCoupon;
import com.navo.qa.core.Milestones.Tier;

public class MilestonesTest {

	private static BigDecimal rs(long amount) {
		return BigDecimal.valueOf(amount);
	}

	private static Optional<Integer> couponDiscount(long cartValue) {
		return Milestones.couponFor(rs(cartValue)).map(Tier::discount);
	}

	@Test
	public void couponIsTheHighestTierReached() {
		assertEquals(couponDiscount(0), Optional.empty());
		assertEquals(couponDiscount(7_000), Optional.empty(), "Free Delivery is not a coupon");
		assertEquals(couponDiscount(14_999), Optional.empty());
		assertEquals(couponDiscount(15_000), Optional.of(250));
		assertEquals(couponDiscount(24_999), Optional.of(250));
		assertEquals(couponDiscount(25_000), Optional.of(400));
		assertEquals(couponDiscount(49_999), Optional.of(400));
		assertEquals(couponDiscount(50_000), Optional.of(600));
		assertEquals(couponDiscount(1_00_000), Optional.of(1_200));
		assertEquals(couponDiscount(4_99_999), Optional.of(3_200));
		assertEquals(couponDiscount(9_00_000), Optional.of(8_000));
		assertEquals(Milestones.couponFor(rs(19_020)).flatMap(Tier::couponCode), Optional.of("MILESTONE250"));
	}

	@Test
	public void pillCopyMatchesWhatTheDeviceShowed() {
		// Seen on device: ₹4,140 cart and ₹19,020 cart.
		assertEquals(Milestones.pillTitle(rs(4_140)), "Unlock Free Delivery");
		assertEquals(Milestones.pillSubtitle(rs(4_140)), "Shop for ₹2,860 more");
		assertEquals(Milestones.pillTitle(rs(19_020)), "Unlock extra ₹400 OFF");
		assertEquals(Milestones.pillSubtitle(rs(19_020)), "Shop for ₹5,980 more");
		assertEquals(Milestones.shopForMore(Milestones.TIERS.get(6), rs(4_140)), "Shop for ₹4,95,860 more");
	}

	@Test
	public void pillAtAThresholdOffersTheNextTier() {
		assertEquals(Milestones.pillTitle(rs(15_000)), "Unlock extra ₹400 OFF");
		assertEquals(Milestones.pillSubtitle(rs(15_000)), "Shop for ₹10,000 more");
		assertEquals(Milestones.pillTitle(rs(14_999)), "Unlock extra ₹250 OFF");
		assertEquals(Milestones.pillSubtitle(rs(14_999)), "Shop for ₹1 more");
	}

	@Test
	public void pillAboveTheTopTierShowsAllUnlocked() {
		assertEquals(Milestones.pillTitle(rs(5_00_000)), Milestones.ALL_UNLOCKED_TITLE);
		assertEquals(Milestones.pillSubtitle(rs(5_00_000)), Milestones.ALL_UNLOCKED_SUBTITLE);
	}

	@Test
	public void readsTheCouponLineOfABill() {
		Bill bill = new Bill(List.of(new Bill.Row("Total Price", rs(19_020), Role.ITEMS_TOTAL),
				new Bill.Row("Delivery", rs(0), Role.ADJUSTMENT),
				new Bill.Row("MILESTONE250 Coupon Applied", rs(-250), Role.ADJUSTMENT),
				new Bill.Row("Gross Amount", rs(18_770), Role.SUBTOTAL)));
		assertEquals(Milestones.appliedCoupon(bill), Optional.of(new AppliedCoupon("MILESTONE250", rs(250))));

		Bill none = new Bill(List.of(new Bill.Row("Total Price", rs(4_140), Role.ITEMS_TOTAL),
				new Bill.Row("Delivery", rs(749), Role.ADJUSTMENT)));
		assertEquals(Milestones.appliedCoupon(none), Optional.empty());
	}

	@Test
	public void formatsRupeesTheIndianWay() {
		assertEquals(Milestones.formatInr(1), "1");
		assertEquals(Milestones.formatInr(999), "999");
		assertEquals(Milestones.formatInr(4_140), "4,140");
		assertEquals(Milestones.formatInr(10_860), "10,860");
		assertEquals(Milestones.formatInr(1_95_860), "1,95,860");
		assertEquals(Milestones.formatInr(12_34_56_789), "12,34,56,789");
	}

	@Test
	public void removalSequenceMustNotRiseAndMustDropFromItsTopCoupon() {
		assertEquals(Milestones.removalProblem(List.of(400, 400, 250, 0)), Optional.empty());
		assertEquals(Milestones.removalProblem(List.of(250, 250, 0)), Optional.empty());
		assertEquals(Milestones.removalProblem(List.of(0, 0)), Optional.empty());
		assertTrue(Milestones.removalProblem(List.of(400, 250, 400, 0)).isPresent(), "a rise fails");
		assertTrue(Milestones.removalProblem(List.of(0, 250)).isPresent(), "a rise from none fails");
		assertTrue(Milestones.removalProblem(List.of(400, 400, 400)).isPresent(), "no drop fails");
	}
}
