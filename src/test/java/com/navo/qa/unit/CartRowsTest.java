package com.navo.qa.unit;

import static org.testng.Assert.assertEquals;

import java.util.List;

import org.testng.annotations.Test;

import com.navo.qa.screens.CartScreen;

public class CartRowsTest {

	@Test
	public void appendsOnlyRowsBelowTheOverlap() {
		assertEquals(CartScreen.appendScrolled(List.of("A", "B", "C"), List.of("B", "C", "D", "E")),
				List.of("A", "B", "C", "D", "E"));
	}

	@Test
	public void keepsRepeatedRowsOutsideTheOverlap() {
		assertEquals(CartScreen.appendScrolled(List.of("A", "A", "B"), List.of("A", "B", "C")),
				List.of("A", "A", "B", "C"));
	}

	@Test
	public void pageWithNothingNewAddsNothing() {
		assertEquals(CartScreen.appendScrolled(List.of("A", "B"), List.of("B")), List.of("A", "B"));
		assertEquals(CartScreen.appendScrolled(List.of("A", "B"), List.of()), List.of("A", "B"));
		assertEquals(CartScreen.appendScrolled(List.of(), List.of("A", "B")), List.of("A", "B"));
	}
}
