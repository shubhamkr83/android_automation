package com.navo.qa.screens;

import java.math.BigDecimal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;
import com.navo.qa.core.BillMath;

/**
 * Low-order sheet ({@code LowOrderBottomSheetFragment}, {@code low_order_bottomsheet_fragment}) after the cart's "Place
 * Order", shown only when {@code PaymentWebviewFragment.shouldShowLowOrderSheet()}: cart totalPayable &lt; the server's
 * {@code discount_threshold_ui}, India zone, RC {@code low_order_value}, not a repeat buyer, a non-zero
 * {@code discount_value_ui}, and not yet shown this app session ({@code lovViewed}).
 *
 * <p>Read-only: its "Pay ₹X" ({@link CartInterruptions#LOW_ORDER_CONTINUE}) is never tapped here, and "Add more" is
 * never tapped. {@link #dismiss()} closes it with Back (the DialogFragment is cancelable).
 */
public class LowOrderSheet extends BaseScreen {

	/** "₹{totalPayable}/₹{minimum}" ({@code LowOrderBottomSheetFragment.initUI}, lines 136-139). */
	private static final By PROGRESS_LABEL = descendant("clBottomSheetRoot", "tvProgressLabel");
	private static final Pattern PROGRESS = Pattern.compile("^₹([\\d,]+)/₹([\\d,]+)$");

	/** Cart total compared with the minimum, and the minimum, as the sheet's progress label shows them. */
	public record Progress(BigDecimal cartTotal, BigDecimal minimum) {
	}

	public LowOrderSheet waitLoaded() {
		visible(CartInterruptions.LOW_ORDER_CONTINUE);
		return this;
	}

	/**
	 * Amount of the sheet's pay button: "Pay ₹{bookingAmount}" (English) or "₹{bookingAmount} में बुक करें" (Hindi),
	 * {@code LowOrderBottomSheetFragment.initUI} lines 116 / 126.
	 */
	public BigDecimal payAmount() {
		String text = textOf(CartInterruptions.LOW_ORDER_CONTINUE);
		return CartScreen.parseRupees(text)
				.orElseThrow(() -> new IllegalStateException("No amount on the low-order pay button: '" + text + "'"));
	}

	public Progress progress() {
		String text = textOf(PROGRESS_LABEL).trim();
		Matcher m = PROGRESS.matcher(text);
		if (!m.matches()) {
			throw new IllegalStateException("Low-order progress label is not '₹total/₹minimum': '" + text + "'");
		}
		return new Progress(BillMath.signedAmount(m.group(1)), BillMath.signedAmount(m.group(2)));
	}

	/** Closes the sheet with Back and returns the cart. */
	public CartScreen dismiss() {
		back();
		waitGone(CartInterruptions.LOW_ORDER_SHEET);
		return new CartScreen().waitLoaded();
	}
}
