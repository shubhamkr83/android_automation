package com.navo.qa.unit;

import static org.testng.Assert.assertEquals;

import java.util.OptionalInt;

import org.testng.annotations.Test;

import com.navo.qa.screens.ProductScreen;

public class CartCountTest {

	@Test
	public void readsCountLabelsOfTheCartPill() {
		assertEquals(ProductScreen.parseCount("01 item"), OptionalInt.of(1));
		assertEquals(ProductScreen.parseCount("04 items"), OptionalInt.of(4));
		assertEquals(ProductScreen.parseCount("12 items"), OptionalInt.of(12));
		assertEquals(ProductScreen.parseCount("3"), OptionalInt.of(3));
	}

	@Test
	public void emptyWhenNoDigits() {
		assertEquals(ProductScreen.parseCount("items"), OptionalInt.empty());
		assertEquals(ProductScreen.parseCount(""), OptionalInt.empty());
		assertEquals(ProductScreen.parseCount(null), OptionalInt.empty());
	}
}
