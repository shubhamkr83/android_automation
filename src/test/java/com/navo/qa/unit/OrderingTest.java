package com.navo.qa.unit;

import static org.testng.Assert.assertEquals;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Function;

import org.testng.annotations.Test;

import com.navo.qa.core.Ordering;

public class OrderingTest {

	private static final Comparator<Integer> ASCENDING = Comparator.naturalOrder();
	private static final Comparator<Integer> DESCENDING = ASCENDING.reversed();

	@Test
	public void ascendingAcceptsEqualNeighbours() {
		assertEquals(Ordering.firstBreak(List.of(1, 2, 2, 3), ASCENDING), OptionalInt.empty());
	}

	@Test
	public void ascendingFindsFirstDrop() {
		assertEquals(Ordering.firstBreak(List.of(1, 3, 2, 1), ASCENDING), OptionalInt.of(1));
	}

	@Test
	public void descendingAcceptsEqualNeighbours() {
		assertEquals(Ordering.firstBreak(List.of(9, 9, 5, 5, 1), DESCENDING), OptionalInt.empty());
	}

	@Test
	public void descendingFindsFirstRise() {
		assertEquals(Ordering.firstBreak(List.of(9, 5, 6), DESCENDING), OptionalInt.of(1));
	}

	@Test
	public void emptyAndSingleAreInOrder() {
		assertEquals(Ordering.firstBreak(List.<Integer>of(), ASCENDING), OptionalInt.empty());
		assertEquals(Ordering.firstBreak(List.of(7), DESCENDING), OptionalInt.empty());
	}

	/** Listing seen on device: sorted by pre-discount price, so the shown prices 200 then 194 break low to high. */
	@Test
	public void shownPricesSortedByMrpBreakAscending() {
		List<BigDecimal> shown = List.of(new BigDecimal("167"), new BigDecimal("200"), new BigDecimal("194"));
		assertEquals(Ordering.firstBreak(shown, Comparator.naturalOrder()), OptionalInt.of(1));
	}

	@Test
	public void describeNamesOffendingNeighboursWithPositions() {
		assertEquals(Ordering.describeBreak(List.of("a", "c", "b"), Comparator.<String>naturalOrder()),
				Optional.of("#2 c then #3 b"));
		assertEquals(Ordering.describeBreak(List.of("a", "b"), Comparator.<String>naturalOrder()), Optional.empty());
	}

	@Test
	public void appendAfterOverlapMergesOverlappingScreensInOrder() {
		List<String> seen = new ArrayList<>();
		assertEquals(Ordering.appendAfterOverlap(seen, List.of("A|1", "B|2", "C|3"), Function.identity()), 3);
		assertEquals(Ordering.appendAfterOverlap(seen, List.of("B|2", "C|3", "D|4"), Function.identity()), 1);
		assertEquals(Ordering.appendAfterOverlap(seen, List.of("C|3", "D|4"), Function.identity()), 0);
		assertEquals(seen, List.of("A|1", "B|2", "C|3", "D|4"));
	}

	@Test
	public void appendAfterOverlapKeepsRepeatedKeys() {
		// Two different products with the same name and price, side by side and again further down.
		List<String> seen = new ArrayList<>();
		assertEquals(Ordering.appendAfterOverlap(seen, List.of("A", "K", "K", "B"), Function.identity()), 4);
		assertEquals(Ordering.appendAfterOverlap(seen, List.of("K", "B", "C", "K"), Function.identity()), 2);
		assertEquals(Ordering.appendAfterOverlap(seen, List.of("C", "K", "K", "D"), Function.identity()), 2);
		assertEquals(seen, List.of("A", "K", "K", "B", "C", "K", "K", "D"));
	}

	@Test
	public void appendAfterOverlapKeepsARunThatContinuesOnTheNextScreen() {
		// A run of identical cards (seen on device: 5+ in a row) spills over from one screen to the next.
		List<String> seen = new ArrayList<>(List.of("A", "K", "K"));
		assertEquals(Ordering.appendAfterOverlap(seen, List.of("K", "K", "K", "B"), Function.identity()), 2);
		assertEquals(seen, List.of("A", "K", "K", "K", "B"));
	}

	@Test
	public void appendAfterOverlapAlignsAtTheScreenTopBeforeALongerRunFurtherDown() {
		// The screen starts with seen's last two cards; a longer run of the same card further down is new, not the
		// overlap, so nothing between them is lost.
		List<String> seen = new ArrayList<>(List.of("P", "K", "K", "K"));
		assertEquals(Ordering.appendAfterOverlap(seen, List.of("K", "K", "B", "K", "K", "K", "C"), Function.identity()),
				5);
		assertEquals(seen, List.of("P", "K", "K", "K", "B", "K", "K", "K", "C"));
	}

	@Test
	public void appendAfterOverlapSkipsAnItemAboveTheOverlap() {
		// The top card was not read on the earlier screen (cut off), so the overlap starts one item in.
		List<String> seen = new ArrayList<>(List.of("A", "B", "C"));
		assertEquals(Ordering.appendAfterOverlap(seen, List.of("X", "B", "C", "D"), Function.identity()), 1);
		assertEquals(seen, List.of("A", "B", "C", "D"));
	}

	@Test
	public void appendAfterOverlapAppendsAScreenWithNoOverlap() {
		List<String> seen = new ArrayList<>(List.of("A", "B"));
		assertEquals(Ordering.appendAfterOverlap(seen, List.of("C", "D"), Function.identity()), 2);
		assertEquals(seen, List.of("A", "B", "C", "D"));
	}
}
