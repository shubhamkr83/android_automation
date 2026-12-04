package com.navo.qa.core;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Function;

/**
 * Order checks for lists read off the screen (e.g. sorted listing cards), kept free of the driver so they can be
 * unit-tested.
 */
public final class Ordering {

	private Ordering() {
	}

	/**
	 * Index {@code i} of the first neighbours that break {@code order}: {@code items[i]} sorts strictly after
	 * {@code items[i + 1]}. Equal neighbours keep the order. Empty when the whole list is in order.
	 */
	public static <T> OptionalInt firstBreak(List<T> items, Comparator<? super T> order) {
		for (int i = 0; i + 1 < items.size(); i++) {
			if (order.compare(items.get(i), items.get(i + 1)) > 0) {
				return OptionalInt.of(i);
			}
		}
		return OptionalInt.empty();
	}

	/**
	 * Empty when {@code items} is in {@code order}; otherwise the first offending neighbours with their 1-based
	 * positions, e.g. {@code "#2 A ₹200 then #3 B ₹194"}.
	 */
	public static <T> Optional<String> describeBreak(List<T> items, Comparator<? super T> order) {
		OptionalInt i = firstBreak(items, order);
		if (i.isEmpty()) {
			return Optional.empty();
		}
		int at = i.getAsInt();
		return Optional.of("#" + (at + 1) + " " + items.get(at) + " then #" + (at + 2) + " " + items.get(at + 1));
	}

	/**
	 * Merges one screen of a scrolled list into {@code seen}, the list read so far, and returns how many items it
	 * added. The screen overlaps the end of {@code seen}: the overlap is a run of {@code seen}'s last items (by
	 * {@code key}) found in a row on the screen, and the items after it are appended. The overlap is looked for at the
	 * screen's top first and only then further down (a top card may not have been read before), and at each start the
	 * longest run wins. So a screen that starts with the overlap is never aligned to a later, longer run of the same
	 * keys, which would drop the cards between. Items are not told apart by key alone, so a list that repeats a key (two
	 * products with the same name and price) keeps both; a run of identical items is taken to overlap as far as it
	 * can, which is inherently ambiguous. With no overlap at all, the whole screen is appended.
	 */
	public static <T, K> int appendAfterOverlap(List<T> seen, List<T> screen, Function<? super T, K> key) {
		List<K> read = seen.stream().<K>map(key).toList();
		List<K> shown = screen.stream().<K>map(key).toList();
		for (int j = 0; j < shown.size(); j++) {
			for (int k = Math.min(read.size(), shown.size() - j); k > 0; k--) {
				if (shown.subList(j, j + k).equals(read.subList(read.size() - k, read.size()))) {
					List<T> after = screen.subList(j + k, screen.size());
					seen.addAll(after);
					return after.size();
				}
			}
		}
		seen.addAll(screen);
		return screen.size();
	}
}
