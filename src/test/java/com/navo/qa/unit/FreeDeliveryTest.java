package com.navo.qa.unit;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.math.BigDecimal;
import java.util.Optional;

import org.testng.annotations.Test;

import com.navo.qa.core.FreeDelivery;

public class FreeDeliveryTest {

	private static final Optional<BigDecimal> FEE = Optional.of(BigDecimal.valueOf(749));

	private static Optional<String> hint(Optional<BigDecimal> fee, long cartTotal) {
		return FreeDelivery.hint(fee, BigDecimal.valueOf(cartTotal), true);
	}

	@Test
	public void hintBelowThresholdNamesWhatIsLeft() {
		assertEquals(hint(FEE, 4_570), Optional.of("Free above ₹7,000 (Unlock by adding ₹2,430 more)"));
		assertEquals(hint(FEE, 6_999), Optional.of("Free above ₹7,000 (Unlock by adding ₹1 more)"));
		assertEquals(hint(FEE, 0), Optional.of("Free above ₹7,000 (Unlock by adding ₹7,000 more)"));
	}

	@Test
	public void noHintAtOrAboveThreshold() {
		assertEquals(hint(FEE, 7_000), Optional.empty());
		assertEquals(hint(FEE, 25_000), Optional.empty());
	}

	@Test
	public void noHintWithoutAPaidDelivery() {
		assertEquals(hint(Optional.of(BigDecimal.ZERO), 4_570), Optional.empty(), "FREE delivery");
		assertEquals(hint(Optional.empty(), 4_570), Optional.empty(), "no Delivery row");
	}

	@Test
	public void noHintForAnIneligibleBuyer() {
		assertEquals(FreeDelivery.hint(FEE, BigDecimal.valueOf(4_570), false), Optional.empty());
		assertTrue(FreeDelivery.eligible(true, true, false));
		assertTrue(FreeDelivery.eligible(true, false, true));
		assertFalse(FreeDelivery.eligible(true, false, false));
		assertFalse(FreeDelivery.eligible(false, true, true));
	}

	@Test
	public void deliveryChargedOnlyBelowThresholdOnANonEmptyCart() {
		assertFalse(FreeDelivery.deliveryCharged(BigDecimal.ZERO));
		assertTrue(FreeDelivery.deliveryCharged(BigDecimal.ONE));
		assertTrue(FreeDelivery.deliveryCharged(BigDecimal.valueOf(6_999)));
		assertFalse(FreeDelivery.deliveryCharged(BigDecimal.valueOf(7_000)));
		assertFalse(FreeDelivery.deliveryCharged(BigDecimal.valueOf(50_000)));
	}
}
