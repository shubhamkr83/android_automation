package com.navo.qa.core;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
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
	 * Appends to {@code seen} each item of {@code screen} (in its order) whose key is not in {@code seen} yet, and
	 * returns how many it added. For merging overlapping screens of a scrolled list into one list in list order.
	 */
	public static <T, K> int appendNew(List<T> seen, List<T> screen, Function<? super T, K> key) {
		Set<K> keys = new HashSet<>();
		for (T item : seen) {
			keys.add(key.apply(item));
		}
		int added = 0;
		for (T item : screen) {
			if (keys.add(key.apply(item))) {
				seen.add(item);
				added++;
			}
		}
		return added;
	}
}
