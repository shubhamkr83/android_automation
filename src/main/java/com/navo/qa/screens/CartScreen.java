package com.navo.qa.screens;

import java.time.Duration;
import java.util.Arrays;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

/**
 * Cart ({@code PaymentWebviewFragment}, {@code webview_fragment}): a native list ({@code rvHome}, item rows
 * {@code payment_item_layout}) with "Place Order" ({@code mbPay}) at the bottom.
 *
 * <p><b>Safe path.</b> The cart's {@code mbPay} runs {@code onPayClicked()}: no saved address → address form; total
 * below the minimum order → low-order sheet, whose "continue" calls {@code doPayment()} = {@code routeToPayment()} =
 * navigate to payment details; otherwise straight to payment details. None of these creates a payment link. The only
 * cart path that does is {@code bookAmountClickedAgain()} (payment link → gateway), reached from the "try again"
 * button of {@code OrderConfirmationBottomSheetFragment}, which the cart shows only after a failed payment; nothing
 * here taps it. This class never taps anything on payment details except {@code tvEditItems} (see
 * {@link PaymentDetailsScreen}).
 *
 * <p>Interruptions on entry and after Place Order: see {@link CartInterruptions}.
 */
public class CartScreen extends BaseScreen {

	/**
	 * A cart item row ({@code clCartItem} of {@code payment_item_layout}, inflated only by the cart's
	 * {@code PaymentAdapter}). Not {@code layoutHelp}: that id is also in {@code item_home_popup} and
	 * {@code fragment_post_order}.
	 */
	static final By LANDMARK = descendant("rvHome", "clCartItem");
	private static final By PLACE_ORDER = id("mbPay");
	private static final By ITEM = LANDMARK;
	private static final By BACK = id("tvBack");

	/** Label of {@code mbPay} when the account has no saved address ({@code updateSegment2ButtonForAddress}). */
	private static final String ADD_ADDRESS_LABEL = "Add Address";

	private static final Duration ENTRY_TIMEOUT = Duration.ofSeconds(75);

	public CartScreen waitLoaded() {
		visible(LANDMARK);
		return this;
	}

	/**
	 * Taps a cart entry point and waits for the cart, answering the interruptions in between. {@code tapEntry} may be
	 * run a second time when a dialog closes without opening the cart.
	 */
	static CartScreen enter(Runnable tapEntry) {
		CartScreen cart = new CartScreen();
		CartInterruptions interruptions = new CartInterruptions();
		By[] targets = Arrays.copyOf(CartInterruptions.ON_ENTRY, CartInterruptions.ON_ENTRY.length + 1);
		targets[targets.length - 1] = LANDMARK;
		tapEntry.run();
		boolean retapped = false;
		long deadline = System.nanoTime() + ENTRY_TIMEOUT.toNanos();
		while (System.nanoTime() < deadline) {
			By seen = cart.waitForAny(Duration.ofNanos(deadline - System.nanoTime()), targets).orElse(null);
			if (seen == null) {
				break;
			}
			if (seen == LANDMARK) {
				return cart;
			}
			if (interruptions.handleOnEntry(seen)) {
				if (retapped) {
					throw new IllegalStateException("Cart did not open after re-tapping its entry point");
				}
				retapped = true;
				tapEntry.run();
			}
		}
		throw new IllegalStateException("Cart did not open within " + ENTRY_TIMEOUT.getSeconds() + "s");
	}

	public boolean hasPlaceOrder() {
		return isShown(PLACE_ORDER, Duration.ofSeconds(20));
	}

	/** True once at least one item row is listed. */
	public boolean hasItems() {
		return isShown(ITEM, Duration.ofSeconds(20));
	}

	/**
	 * Taps the cart's "Place Order" and returns payment details, continuing past the low-order sheet. Fails without
	 * tapping when the account has no saved address, and fails if the address form opens anyway.
	 */
	public PaymentDetailsScreen proceedToPaymentDetails() {
		visible(LANDMARK); // only the cart lists item rows: this mbPay is never the payment-details one
		String label = textOf(PLACE_ORDER).trim();
		if (ADD_ADDRESS_LABEL.equalsIgnoreCase(label)) {
			throw new IllegalStateException("Cart button reads '" + label + "': test account has no saved address");
		}
		tap(PLACE_ORDER);
		By[] targets = Arrays.copyOf(CartInterruptions.ON_PLACE_ORDER, CartInterruptions.ON_PLACE_ORDER.length + 1);
		targets[targets.length - 1] = PaymentDetailsScreen.LANDMARK;
		By seen = waitForAny(Duration.ofSeconds(30), targets).orElseThrow(
				() -> new IllegalStateException("Neither payment details nor the low-order sheet opened"));
		if (seen != PaymentDetailsScreen.LANDMARK) {
			// Handled at most once, and it waits until the sheet is gone; after that only payment details may come.
			new CartInterruptions().handleOnPlaceOrder(seen);
		}
		return new PaymentDetailsScreen().waitLoaded();
	}

	/**
	 * Leaves the cart with its own back button, closing the back sheet ({@code CartNegativeBottomDialogFragment} or
	 * {@code BizupOrderBookBottomSheetFragment}) it shows every 6th time, then going back.
	 */
	public void close() {
		tap(BACK);
		if (new CartInterruptions().closeBackSheet(Duration.ofSeconds(3))) {
			log.info("Closed the cart back sheet");
			back();
		}
	}
}
