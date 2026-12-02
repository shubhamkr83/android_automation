package com.navo.qa.unit;

import static org.testng.Assert.assertEquals;

import java.math.BigDecimal;
import java.util.Optional;

import org.testng.annotations.Test;

import com.navo.qa.screens.CartScreen;

public class RupeesTest {

	@Test
	public void readsIndianFormattedAmounts() {
		assertEquals(CartScreen.parseRupees("₹999"), Optional.of(new BigDecimal("999")));
		assertEquals(CartScreen.parseRupees("₹1,23,456"), Optional.of(new BigDecimal("123456")));
		assertEquals(CartScreen.parseRupees("₹ 2,499.5"), Optional.of(new BigDecimal("2499.5")));
		assertEquals(CartScreen.parseRupees("Rs.100"), Optional.of(new BigDecimal("100")));
	}

	@Test
	public void emptyWhenNoDigits() {
		assertEquals(CartScreen.parseRupees("₹"), Optional.empty());
		assertEquals(CartScreen.parseRupees(""), Optional.empty());
		assertEquals(CartScreen.parseRupees(null), Optional.empty());
	}
}
