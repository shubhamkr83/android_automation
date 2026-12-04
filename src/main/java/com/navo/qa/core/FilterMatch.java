package com.navo.qa.core;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Checks that what a filtered listing shows matches the filter chosen in the filter sheet, kept free of the driver so
 * they can be unit-tested. Chip texts as the device build shows them: price {@code "1250-1500"}, style
 * {@code "round neck (2243)"} (name and the number of products carrying it).
 */
public final class FilterMatch {

	private static final Pattern RANGE = Pattern.compile("\\s*₹?\\s*(\\d+)\\s*-\\s*₹?\\s*(\\d+)\\s*");
	/** Open-ended top range, {@code "120+"} (seen on a collection's price chips). */
	private static final Pattern OPEN_RANGE = Pattern.compile("\\s*₹?\\s*(\\d+)\\s*\\+\\s*");
	private static final Pattern STYLE = Pattern.compile("\\s*(.*?)\\s*\\((\\d+)\\)\\s*");

	private FilterMatch() {
	}

	/**
	 * A price chip's range, both ends included ({@code "250-500"} holds 250 and 500); {@code to} is null for an
	 * open-ended chip ({@code "120+"} holds 120 and above).
	 */
	public record PriceRange(BigDecimal from, BigDecimal to) {
		public boolean contains(BigDecimal price) {
			return price.compareTo(from) >= 0 && (to == null || price.compareTo(to) <= 0);
		}

		@Override
		public String toString() {
			return "₹" + from.toPlainString() + (to == null ? "+" : "-₹" + to.toPlainString());
		}
	}

	/** Range of a price chip ({@code "1250-1500"}, or open-ended {@code "120+"}); fails on any other text. */
	public static PriceRange priceRange(String chip) {
		Matcher open = OPEN_RANGE.matcher(chip);
		if (open.matches()) {
			return new PriceRange(new BigDecimal(open.group(1)), null);
		}
		Matcher m = RANGE.matcher(chip);
		if (!m.matches()) {
			throw new IllegalArgumentException("Not a price range chip: '" + chip + "'");
		}
		BigDecimal from = new BigDecimal(m.group(1));
		BigDecimal to = new BigDecimal(m.group(2));
		if (from.compareTo(to) > 0) {
			throw new IllegalArgumentException("Price range chip runs backwards: '" + chip + "'");
		}
		return new PriceRange(from, to);
	}

	/** Style name of a style chip ({@code "round neck (2243)"} gives {@code "round neck"}); the text if it has no count. */
	public static String styleName(String chip) {
		Matcher m = STYLE.matcher(chip);
		return m.matches() ? m.group(1) : chip.trim();
	}

	/** Product count of a style chip ({@code "round neck (2243)"} gives 2243); empty if it shows none. */
	public static OptionalInt styleCount(String chip) {
		Matcher m = STYLE.matcher(chip);
		return m.matches() ? OptionalInt.of(Integer.parseInt(m.group(2))) : OptionalInt.empty();
	}

	/** Items whose price lies outside {@code range}, in list order; empty when all are inside. */
	public static <T> List<T> outsideRange(List<T> items, Function<? super T, BigDecimal> price, PriceRange range) {
		List<T> outside = new ArrayList<>();
		for (T item : items) {
			if (!range.contains(price.apply(item))) {
				outside.add(item);
			}
		}
		return outside;
	}

	/**
	 * True when a product's details carry {@code style}: some value equals it, ignoring case and surrounding spaces,
	 * either whole or as one part of a comma-separated value ({@code "Pant, Salwar"} carries {@code "pant"}).
	 */
	public static boolean specsCarry(Collection<String> specValues, String style) {
		String wanted = normalise(style);
		for (String value : specValues) {
			if (normalise(value).equals(wanted)) {
				return true;
			}
			for (String part : value.split(",")) {
				if (normalise(part).equals(wanted)) {
					return true;
				}
			}
		}
		return false;
	}

	/**
	 * For a card whose shown price is outside {@code range}: true when its struck-out MRP is inside it, i.e. the
	 * filter looks like it matched the MRP instead of the price the buyer pays.
	 */
	public static boolean mrpInsteadOfPrice(BigDecimal price, Optional<BigDecimal> mrp, PriceRange range) {
		return !range.contains(price) && mrp.map(range::contains).orElse(false);
	}

	private static String normalise(String text) {
		return text.trim().toLowerCase(Locale.ROOT);
	}
}
