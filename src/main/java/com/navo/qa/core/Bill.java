package com.navo.qa.core;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * A bill as a screen shows it: its rows in screen order, each with the label shown, the signed amount shown and what
 * the row is. Built by the cart and payment-details screens; checked by {@link BillMath}.
 */
public record Bill(List<Row> rows) {

	/** What a bill row is. */
	public enum Role {
		/** Sum of the item lines ("Total Price"). */
		ITEMS_TOTAL,
		/** Added to the items total by its sign: delivery (+), discounts and coupons (-), any other shown line. */
		ADJUSTMENT,
		/** Running total of items and adjustments, before tax ("Gross Amount"). */
		SUBTOTAL,
		/** Charged on top of the subtotal ("GST"). */
		TAX,
		/** What the bill comes to ("Final Amount", payment page header). */
		TOTAL
	}

	public record Row(String label, BigDecimal amount, Role role) {
		@Override
		public String toString() {
			return label + (role == Role.ADJUSTMENT ? "" : " [" + role + "]") + " = " + amount.toPlainString();
		}
	}

	public Bill {
		rows = List.copyOf(rows);
	}

	public List<Row> rowsOf(Role role) {
		return rows.stream().filter(r -> r.role() == role).collect(Collectors.toList());
	}

	/** Amount of the single row with this role; empty when the bill does not show one. Fails if it shows several. */
	public Optional<BigDecimal> single(Role role) {
		List<Row> found = rowsOf(role);
		if (found.size() > 1) {
			throw new IllegalStateException("Bill shows " + found.size() + " " + role + " rows: " + this);
		}
		return found.stream().findFirst().map(Row::amount);
	}

	/** Amount of the single row with this role; fails when the bill does not show it. */
	public BigDecimal required(Role role) {
		return single(role).orElseThrow(() -> new IllegalStateException("Bill shows no " + role + " row: " + this));
	}

	@Override
	public String toString() {
		return rows.stream().map(Row::toString).collect(Collectors.joining(", ", "{", "}"));
	}
}
