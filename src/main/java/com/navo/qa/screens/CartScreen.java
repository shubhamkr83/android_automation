package com.navo.qa.screens;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;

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

	/**
	 * Payable total of the bill row ({@code payment_billing_layout}, label "Final Amount"): {@code tvTotalAmountText}
	 * = {@code entity.totalPayable}, re-fetched by the cart after every coupon apply / remove.
	 */
	private static final By PAYABLE_TOTAL = descendant("rvHome", "tvTotalAmountText");
	/**
	 * Coupon strip ({@code payment_coupon_strip_layout}, {@code CouponStripViewHolder}), inserted just above the bill
	 * row when the cart has an eligible or an applied coupon. Its pill reads APPLY (applies the best coupon inline) or
	 * APPLIED (removes it).
	 */
	private static final By COUPON_ACTION = descendant("rvHome", "tvCouponStripAction");
	/** "View all coupons": shown only when more than one coupon is eligible; opens the coupon page. */
	private static final By COUPON_VIEW_ALL = descendant("rvHome", "tvViewAllCoupons");
	private static final String COUPON_APPLY_LABEL = "APPLY";
	private static final String COUPON_APPLIED_LABEL = "APPLIED";
	private static final Duration COUPON_TIMEOUT = Duration.ofSeconds(30);
	private static final int COUPON_TOTAL_SECONDS = 30;

	/** What the coupon strip offers. */
	public enum CouponStrip {
		/** No strip: nothing eligible and nothing applied (or the coupon lookup failed). */
		NONE, APPLY, APPLIED
	}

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

	// ---- Help (CART-08). ----

	/**
	 * "Baat kare" on the Neha bar above the cart's bottom buttons ({@code llAgentButton}): always opens Neha chat
	 * (source cart). The header help {@code layoutHelp} is never tapped: for a repeat buyer it opens WhatsApp
	 * ({@code PaymentWebviewFragment.kt:305-308}), and the account's repeat-buyer flag is not visible on screen.
	 */
	private static final By TALK_TO_AGENT = id("btnTalkToAgent");

	public boolean hasTalkToAgent() {
		return isShown(TALK_TO_AGENT, Duration.ofSeconds(10));
	}

	/** Taps "Baat kare" and returns Neha chat. Sends nothing. */
	public ChatScreen openNehaChat() {
		tap(TALK_TO_AGENT);
		return new ChatScreen().waitLoaded();
	}

	// ---- Empty cart (CART-03). Never taps Place Order. ----

	/**
	 * Remove cross of a cart item row ({@code payment_item_layout}, the only layout with it): {@code PaymentAdapter}
	 * calls {@code removeItem(id)} straight away, with no confirmation dialog.
	 */
	private static final By REMOVE_ITEM = descendant("rvHome", "ibCross");
	/** Empty-cart view of {@code webview_fragment}, shown once the cart has no items. */
	private static final By EMPTY_STATE = id("llEmptyState");
	/** "Explore" inside the empty state: navigates to Home ({@code PaymentWebviewFragment}). */
	private static final By EXPLORE = id("mbExplore");
	private static final int MAX_REMOVALS = 50;

	/**
	 * Removes every item with its row's cross, one at a time, waiting for each tapped cross to leave the
	 * screen, until the empty state shows. Fails if it does not within {@value #MAX_REMOVALS} removals.
	 */
	public CartScreen removeAllItems() {
		for (int removed = 0; removed < MAX_REMOVALS; removed++) {
			By seen = waitForAny(Duration.ofSeconds(20), EMPTY_STATE, REMOVE_ITEM).orElseThrow(
					() -> new IllegalStateException("Cart shows neither an item to remove nor the empty state"));
			if (seen == EMPTY_STATE) {
				return this;
			}
			WebElement cross = clickable(REMOVE_ITEM);
			cross.click();
			waitFor().withMessage("Cart item not removed").until(ExpectedConditions.stalenessOf(cross));
			log.info("Removed a cart item");
		}
		throw new IllegalStateException("Cart still not empty after " + MAX_REMOVALS + " removals");
	}

	public boolean hasEmptyState() {
		return isShown(EMPTY_STATE, Duration.ofSeconds(20));
	}

	/** Taps the empty state's "Explore" and returns Home. */
	public HomeScreen explore() {
		tap(EXPLORE);
		return new HomeScreen().waitLoaded();
	}

	// ---- Coupons (CART-05). Never taps Place Order. ----

	/** The bill's payable total, scrolling the bill row into view. */
	public BigDecimal payableTotal() {
		return waitFor().until(d -> parseRupees(scrollToId("tvTotalAmountText").getText()).orElse(null));
	}

	/**
	 * Waits until the payable total differs from {@code previous} (the cart re-fetches its bill after a coupon change)
	 * and returns it; returns the unchanged total if it did not change within {@value #COUPON_TOTAL_SECONDS} s.
	 */
	public BigDecimal payableTotalChangedFrom(BigDecimal previous) {
		try {
			return waitFor(Duration.ofSeconds(COUPON_TOTAL_SECONDS)).until(d -> {
				BigDecimal now = parseRupees(scrollToId("tvTotalAmountText").getText()).orElse(null);
				return now != null && now.compareTo(previous) != 0 ? now : null;
			});
		} catch (TimeoutException e) {
			return payableTotal();
		}
	}

	/**
	 * State of the coupon strip. The strip sits directly above the bill row, so it is in view once the bill is; it is
	 * given a few seconds because the coupon lookup races the cart load.
	 */
	public CouponStrip couponStrip() {
		SystemDialogs dialogs = new SystemDialogs();
		By seen = SystemDialogs.RATING_NOT_NOW;
		for (int i = 0; i < 3 && seen == SystemDialogs.RATING_NOT_NOW; i++) {
			dialogs.dismissRatingIfShown(Duration.ofSeconds(1));
			payableTotal();
			seen = waitForAny(Duration.ofSeconds(10), COUPON_ACTION, SystemDialogs.RATING_NOT_NOW).orElse(null);
		}
		if (seen == null) {
			return CouponStrip.NONE;
		}
		if (seen != COUPON_ACTION) {
			throw new IllegalStateException("Rating sheet kept covering the cart");
		}
		String label = textOf(COUPON_ACTION).trim();
		if (COUPON_APPLIED_LABEL.equalsIgnoreCase(label)) {
			return CouponStrip.APPLIED;
		}
		if (COUPON_APPLY_LABEL.equalsIgnoreCase(label)) {
			return CouponStrip.APPLY;
		}
		throw new IllegalStateException("Coupon strip pill reads '" + label + "'");
	}

	/** True when the strip offers "View all coupons" (more than one eligible coupon). */
	public boolean hasCouponPage() {
		return isShown(COUPON_VIEW_ALL, Duration.ofSeconds(3));
	}

	/** Opens the coupon page from the strip's "View all coupons". */
	public CouponPageScreen openCouponPage() {
		tap(COUPON_VIEW_ALL);
		return new CouponPageScreen().waitLoaded();
	}

	/**
	 * Applies the strip's best coupon inline (APPLY), waits for the success dialog to show and close, and returns its
	 * text ("'CODE' applied").
	 */
	public String applyCouponInline() {
		requireCouponLabel(COUPON_APPLY_LABEL);
		tap(COUPON_ACTION);
		String shown = new CouponSuccessDialog().waitShownThenClosed();
		waitLoaded();
		return shown;
	}

	/** Removes the applied coupon (taps the APPLIED pill) and waits until the strip offers APPLY again. */
	public CartScreen removeCoupon() {
		requireCouponLabel(COUPON_APPLIED_LABEL);
		tap(COUPON_ACTION);
		waitFor(COUPON_TIMEOUT).until(d -> COUPON_APPLY_LABEL.equalsIgnoreCase(
				scrollToId("tvCouponStripAction").getText().trim()));
		return this;
	}

	private void requireCouponLabel(String expected) {
		payableTotal();
		String label = textOf(COUPON_ACTION).trim();
		if (!expected.equalsIgnoreCase(label)) {
			throw new IllegalStateException("Coupon strip pill reads '" + label + "', expected " + expected);
		}
	}

	/** Amount of a rupee label such as "₹1,23,456" or "₹999.5"; empty when it has no digits. */
	public static Optional<BigDecimal> parseRupees(String text) {
		String number = text == null ? "" : text.replaceAll("[^0-9.]", "");
		if (!number.matches(".*\\d.*")) {
			return Optional.empty();
		}
		return Optional.of(new BigDecimal(number.replaceAll("^\\.+|\\.+$", "")));
	}
}
