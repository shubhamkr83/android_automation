package com.navo.qa.unit;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Function;

import org.testng.annotations.Test;

import com.navo.qa.core.FilterMatch;
import com.navo.qa.core.FilterMatch.PriceRange;

public class FilterMatchTest {

	private static BigDecimal rs(int amount) {
		return BigDecimal.valueOf(amount);
	}

	@Test
	public void priceRangeParsesChip() {
		assertEquals(FilterMatch.priceRange("1250-1500"), new PriceRange(rs(1250), rs(1500)));
		assertEquals(FilterMatch.priceRange(" ₹1 - ₹250 "), new PriceRange(rs(1), rs(250)));
	}

	@Test
	public void priceRangeReadsAnOpenEndedChip() {
		PriceRange range = FilterMatch.priceRange("120+");
		assertEquals(range, new PriceRange(rs(120), null));
		assertTrue(range.contains(rs(120)));
		assertTrue(range.contains(rs(5000)));
		assertFalse(range.contains(rs(119)));
	}

	@Test(expectedExceptions = IllegalArgumentException.class)
	public void priceRangeRejectsOtherText() {
		FilterMatch.priceRange("round neck (2243)");
	}

	@Test(expectedExceptions = IllegalArgumentException.class)
	public void priceRangeRejectsBackwardsRange() {
		FilterMatch.priceRange("500-250");
	}

	@Test
	public void rangeIncludesBothEnds() {
		PriceRange range = FilterMatch.priceRange("250-500");
		assertTrue(range.contains(rs(250)));
		assertTrue(range.contains(rs(500)));
		assertTrue(range.contains(rs(375)));
	}

	@Test
	public void rangeExcludesJustOutside() {
		PriceRange range = FilterMatch.priceRange("250-500");
		assertFalse(range.contains(rs(249)));
		assertFalse(range.contains(rs(501)));
		assertFalse(range.contains(new BigDecimal("500.5")));
	}

	@Test
	public void outsideRangeListsOffendersInOrder() {
		PriceRange range = FilterMatch.priceRange("250-500");
		List<Integer> prices = List.of(300, 520, 250, 100, 500);
		Function<Integer, BigDecimal> price = BigDecimal::valueOf;
		assertEquals(FilterMatch.outsideRange(prices, price, range), List.of(520, 100));
		assertEquals(FilterMatch.outsideRange(List.of(250, 500), price, range), List.of());
	}

	@Test
	public void styleChipSplitsNameAndCount() {
		assertEquals(FilterMatch.styleName("round neck (2243)"), "round neck");
		assertEquals(FilterMatch.styleCount("round neck (2243)"), OptionalInt.of(2243));
		assertEquals(FilterMatch.styleName("v-neck (498)"), "v-neck");
	}

	@Test
	public void styleChipWithoutCount() {
		assertEquals(FilterMatch.styleName(" pant "), "pant");
		assertEquals(FilterMatch.styleCount("pant"), OptionalInt.empty());
	}

	@Test
	public void specsCarryIgnoresCaseAndSpaces() {
		assertTrue(FilterMatch.specsCarry(List.of("Georgette", " Round Neck "), "round neck"));
		assertTrue(FilterMatch.specsCarry(List.of("V-neck"), "v-neck"));
	}

	@Test
	public void specsCarryMatchesOnePartOfAList() {
		assertTrue(FilterMatch.specsCarry(List.of("Pant, Salwar"), "salwar"));
	}

	@Test
	public void specsCarryNeedsAWholeValue() {
		assertFalse(FilterMatch.specsCarry(List.of("Round neck"), "neck"));
		assertFalse(FilterMatch.specsCarry(List.of("Straight kurti"), "round neck"));
		assertFalse(FilterMatch.specsCarry(List.of(), "pant"));
	}

	@Test
	public void mrpInsteadOfPriceWhenOnlyMrpInRange() {
		PriceRange range = FilterMatch.priceRange("1250-1500");
		assertTrue(FilterMatch.mrpInsteadOfPrice(rs(1135), Optional.of(rs(1295)), range));
	}

	@Test
	public void mrpInsteadOfPriceNotWhenPriceInRangeOrNoMrp() {
		PriceRange range = FilterMatch.priceRange("1250-1500");
		assertFalse(FilterMatch.mrpInsteadOfPrice(rs(1300), Optional.of(rs(1400)), range));
		assertFalse(FilterMatch.mrpInsteadOfPrice(rs(1135), Optional.empty(), range));
		assertFalse(FilterMatch.mrpInsteadOfPrice(rs(1135), Optional.of(rs(1200)), range));
	}
}
