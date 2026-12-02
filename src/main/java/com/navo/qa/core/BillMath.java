package com.navo.qa.core;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Bill arithmetic, kept free of the driver so it can be unit-tested. Amounts are compared within
 * {@link #TOLERANCE} (rupee rounding: the app rounds each line it shows).
 */
public final class BillMath {

	/** Rounding allowance between a shown total and the sum of the shown lines. */
	public static final BigDecimal TOLERANCE = BigDecimal.ONE;
	private static final String FREE = "FREE";
	/** One amount: an optional minus before or after the rupee sign, then digits with optional grouping and decimals. */
	private static final Pattern AMOUNT = Pattern
			.compile("^([-−])?\\s*₹?\\s*([-−])?(\\d[\\d,]*(?:\\.\\d+)?)$");

	private BillMath() {
	}

	/**
	 * Signed amount of a bill value as shown: "₹1,300" = 1300, "- ₹250" / "-₹250" / "−₹250" = -250, "₹-250" = -250, "FREE" = 0.
	 * Fails on text that is none of these, so an unexpected value cannot be read as zero.
	 */
	public static BigDecimal signedAmount(String shown) {
		String text = shown == null ? "" : shown.trim();
		if (FREE.equalsIgnoreCase(text)) {
			return BigDecimal.ZERO;
		}
		Matcher m = AMOUNT.matcher(text);
		if (!m.matches()) {
			throw new IllegalArgumentException("Not a bill amount: '" + shown + "'");
		}
		BigDecimal amount = new BigDecimal(m.group(3).replace(",", ""));
		return m.group(1) != null || m.group(2) != null ? amount.negate() : amount;
	}

	public static BigDecimal sum(Collection<BigDecimal> amounts) {
		return amounts.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
	}

	/** Items total plus every adjustment row by its sign: what the subtotal row should read. */
	public static BigDecimal expectedSubtotal(Bill bill) {
		return bill.required(Bill.Role.ITEMS_TOTAL).add(sum(bill.rowsOf(Bill.Role.ADJUSTMENT).stream()
				.map(Bill.Row::amount).toList()));
	}

	/** Expected subtotal plus every tax row: what the total row should read. */
	public static BigDecimal expectedTotal(Bill bill) {
		return expectedSubtotal(bill).add(sum(bill.rowsOf(Bill.Role.TAX).stream().map(Bill.Row::amount).toList()));
	}

	/**
	 * Empty when the bill adds up: its subtotal row (if shown) equals {@link #expectedSubtotal(Bill)} and its total row
	 * equals {@link #expectedTotal(Bill)}, each within {@link #TOLERANCE}; otherwise what does not add up.
	 */
	public static Optional<String> mismatch(Bill bill) {
		BigDecimal expectedSubtotal = expectedSubtotal(bill);
		Optional<BigDecimal> subtotal = bill.single(Bill.Role.SUBTOTAL);
		if (subtotal.isPresent() && !withinTolerance(subtotal.get(), expectedSubtotal)) {
			return Optional.of("Subtotal shows " + subtotal.get().toPlainString() + " but items total + adjustments = "
					+ expectedSubtotal.toPlainString() + " in " + bill);
		}
		BigDecimal expectedTotal = expectedTotal(bill);
		BigDecimal total = bill.required(Bill.Role.TOTAL);
		if (!withinTolerance(total, expectedTotal)) {
			return Optional.of("Total shows " + total.toPlainString() + " but items total + adjustments + tax = "
					+ expectedTotal.toPlainString() + " in " + bill);
		}
		return Optional.empty();
	}

	/** Amount of one item line: price per piece × pieces per set × sets ordered. */
	public static BigDecimal lineAmount(BigDecimal pricePerPiece, int piecesPerSet, int quantity) {
		return pricePerPiece.multiply(BigDecimal.valueOf((long) piecesPerSet * quantity));
	}

	/**
	 * True when what is paid adds up to the bill total: advance + pay on delivery = total - wallet used. The wallet
	 * amount counts by size, whether it is shown with a minus or not.
	 */
	public static boolean splitAddsUp(BigDecimal total, BigDecimal walletUsed, BigDecimal advance,
			BigDecimal payOnDelivery) {
		return withinTolerance(advance.add(payOnDelivery), total.subtract(walletUsed.abs()));
	}

	public static boolean withinTolerance(BigDecimal shown, BigDecimal expected) {
		return shown.subtract(expected).abs().compareTo(TOLERANCE) <= 0;
	}
}
