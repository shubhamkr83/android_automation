package com.navo.qa.screens;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;

import com.navo.qa.core.BaseScreen;
import com.navo.qa.core.Waits;
import com.navo.qa.core.Bill;
import com.navo.qa.core.BillMath;
import com.navo.qa.core.Milestones;
import com.navo.qa.core.Milestones.Tier;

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

	/** Outline of the cart's help button: always in {@code webview_fragment}, never on Home, whose feed shares {@code rvHome}. */
	static final By CART_ONLY = id("ivHelpStroke");
	/** The cart's loading placeholder, over everything until the cart data arrives. */
	private static final By SHIMMER = id("profileShimmerLayout");

	/**
	 * True once a cart opened by a deep link shows an item or its empty state, dismissing the rating sheet if it covers
	 * it. The entry dialogs of {@link #enter} belong to the app's own cart buttons and do not show here.
	 */
	public boolean opensWithOrWithoutItems() {
		long deadline = Waits.deadline(ENTRY_TIMEOUT);
		By seen;
		while ((seen = waitForAnyUntil(deadline, LANDMARK, EMPTY_STATE, SystemDialogs.RATING_NOT_NOW)
				.orElse(null)) == SystemDialogs.RATING_NOT_NOW) {
			new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(2));
		}
		return seen != null;
	}

	/** True while the cart screen is open and still shows its loading placeholder. */
	public boolean isStillLoading() {
		return isPresent(CART_ONLY) && isShown(SHIMMER, Duration.ofSeconds(1));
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
		long deadline = Waits.deadline(ENTRY_TIMEOUT);
		while (System.nanoTime() < deadline) {
			By seen = cart.waitForAnyUntil(deadline, targets).orElse(null);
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
		By seen = tapPlaceOrder();
		if (seen != PaymentDetailsScreen.LANDMARK) {
			// Handled at most once, and it waits until the sheet is gone; after that only payment details may come.
			new CartInterruptions().handleOnPlaceOrder(seen);
		}
		return new PaymentDetailsScreen().waitLoaded();
	}

	/**
	 * Where the cart's "Place Order" stopped: the low-order sheet (left open, its "Pay ₹X" not tapped) or payment
	 * details. Exactly one is present.
	 */
	public record PlaceOrderStop(Optional<LowOrderSheet> lowOrderSheet, Optional<PaymentDetailsScreen> paymentDetails) {
	}

	/**
	 * Taps "Place Order" like {@link #proceedToPaymentDetails()} but stops at the low-order sheet when it shows, without
	 * tapping anything on it. Fails on the address form.
	 */
	public PlaceOrderStop placeOrderStoppingAtLowOrderSheet() {
		By seen = tapPlaceOrder();
		if (seen == PaymentDetailsScreen.LANDMARK) {
			return new PlaceOrderStop(Optional.empty(), Optional.of(new PaymentDetailsScreen().waitLoaded()));
		}
		if (seen != CartInterruptions.LOW_ORDER_CONTINUE) {
			new CartInterruptions().handleOnPlaceOrder(seen); // address form: throws
		}
		return new PlaceOrderStop(Optional.of(new LowOrderSheet().waitLoaded()), Optional.empty());
	}

	/** Taps the cart's "Place Order" and returns what opened: payment details or one of {@code ON_PLACE_ORDER}. */
	private By tapPlaceOrder() {
		for (int i = 0; i < MAX_ITEM_PAGES && !isPresent(LANDMARK); i++) {
			dragListBackward(LIST, 0.5); // e.g. after reading the bill
		}
		visible(LANDMARK); // only the cart lists item rows: this mbPay is never the payment-details one
		String label = textOf(PLACE_ORDER).trim();
		if (ADD_ADDRESS_LABEL.equalsIgnoreCase(label)) {
			throw new IllegalStateException("Cart button reads '" + label + "': test account has no saved address");
		}
		tap(PLACE_ORDER);
		By[] targets = Arrays.copyOf(CartInterruptions.ON_PLACE_ORDER, CartInterruptions.ON_PLACE_ORDER.length + 1);
		targets[targets.length - 1] = PaymentDetailsScreen.LANDMARK;
		return waitForAny(Duration.ofSeconds(30), targets).orElseThrow(
				() -> new IllegalStateException("Neither payment details nor the low-order sheet opened"));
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

	private static final Duration BACK_TIMEOUT = Duration.ofSeconds(30);

	/**
	 * Taps the cart's back button once and reports where it led: true when a back sheet opened over the cart, false
	 * when Home came back. Home is recognised by its cart bar (its feed id {@code rvHome} is also the cart's list), so
	 * use it only on a cart with items opened from Home. Fails when neither shows.
	 */
	public boolean backShowsSheet() {
		tap(BACK);
		long deadline = Waits.deadline(BACK_TIMEOUT);
		while (System.nanoTime() < deadline) {
			By seen = waitForAnyUntil(deadline, CartInterruptions.LEAVE_PARCEL_SHEET, CartInterruptions.ORDER_BOOK_SHEET,
					HomeScreen.CART_PILL, SystemDialogs.RATING_NOT_NOW).orElse(null);
			if (seen == null) {
				break;
			}
			if (seen != SystemDialogs.RATING_NOT_NOW) {
				return seen != HomeScreen.CART_PILL;
			}
			new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1));
		}
		throw new IllegalStateException("Cart back showed neither a back sheet nor Home with its cart bar");
	}

	/** Closes the open back sheet with its cross and waits for the cart under it. */
	public CartScreen closeBackSheet() {
		tap(CartInterruptions.BACK_SHEET_CLOSE);
		waitGone(CartInterruptions.BACK_SHEET_CLOSE);
		return waitLoaded();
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
			By seen = waitForAny(Duration.ofSeconds(20), EMPTY_STATE, REMOVE_ITEM, SystemDialogs.RATING_NOT_NOW).orElseThrow(
					() -> new IllegalStateException("Cart shows neither an item to remove nor the empty state"));
			if (seen == SystemDialogs.RATING_NOT_NOW) {
				// The rating sheet covered the empty cart on device (2026-12-15); clear it and look again.
				new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(2));
				removed--;
				continue;
			}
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

	// ---- Cart math (CART-09, CART-10). Read-only except opening an item's product page. ----

	private static final By LIST = id("rvHome");
	/** Fields of an item row ({@code payment_item_layout}), looked up inside one {@code clCartItem}. */
	private static final By ITEM_NAME = id("tvProductName");
	/** Price per piece, "₹130". */
	private static final By ITEM_PRICE = id("tvRateText");
	/** Pieces per set, "10 Pcs". */
	private static final By ITEM_PIECES = id("tvSetText");
	/** Sets ordered, "1". */
	private static final By ITEM_QTY = id("tvQtyText");
	/** Line amount ("Estimate"), "₹1,300" = price × pieces × sets. */
	private static final By ITEM_LINE_AMOUNT = id("tvEstimateText");
	/** Item image: the only part of a row that opens the product page ({@code paymentItemClicked}). */
	private static final By ITEM_IMAGE = id("ivItem");
	/** Item count of the list header, "8 items in Parcel" (the bill reuses this id lower down). */
	private static final By LIST_ITEM_COUNT = descendant("rvHome", "tvItemCount");
	/** Address row at the very top of the list: scrolling it into view returns the list to its start. */
	private static final String LIST_TOP_ID = "tvChnageAddress";
	private static final int MAX_ITEM_PAGES = 30;

	/**
	 * Bill block ({@code payment_billing_layout}, "Price Details"): flat label / value views, no row containers. Each
	 * entry is {label id, value id, role}; rows the app hides (GONE) are simply absent.
	 */
	private static final String BILL_ID = "layoutPriceDetails";
	private static final String BILL_HEADER_ID = "tvPriceDetails";
	private static final String BILL_TOTAL_ID = "tvTotalAmountText";
	private static final By BILL_ITEM_COUNT = descendant(BILL_ID, "tvItemCount");
	private static final Object[][] BILL_ROWS = {
			{ "tvMrp", "tvMrpText", Bill.Role.ITEMS_TOTAL },
			{ "tvDelivery", "tvDeliveryText", Bill.Role.ADJUSTMENT },
			{ "tvDiscountedAmount", "tvDiscountedAmountText", Bill.Role.ADJUSTMENT },
			{ "tvSaleDiscountedAmount", "tvSaleDiscountedAmountText", Bill.Role.ADJUSTMENT },
			{ "tvSeriesCouponDiscount", "tvSeriesCouponDiscountText", Bill.Role.ADJUSTMENT },
			{ "tvGrossAmount", "tvGrossAmountText", Bill.Role.SUBTOTAL },
			{ "tvGST", "tvGstText", Bill.Role.TAX },
			// Labelled "Final Amount" by the app; tvFinalAmount / tvFinalAmountText are hidden in this build.
			{ "tvTotalAmount", "tvTotalAmountText", Bill.Role.TOTAL } };
	/**
	 * Rupee texts in the bill block that are not amount lines: the struck-out delivery fee, and the hint under a paid
	 * Delivery row, 'Free above ₹7,000 (Unlock by adding ₹X more)' (app 2026-12-07, PriceDetailsViewHolder).
	 */
	private static final Set<String> BILL_NON_LINES = Set.of("tvDeliveryStrikeText", "tvDeliveryHint");
	/** Every value view inside the bill block, to catch a line this class does not map. */
	private static final By BILL_TEXTS = By.xpath("//*[@resource-id='" + rid(BILL_ID) + "']//*[@text!='']");

	/** Value of the bill's Delivery row: "₹749" or "FREE" ({@code PriceDetailsViewHolder.bind}); GONE without a fee. */
	private static final By DELIVERY_FEE = descendant(BILL_ID, "tvDeliveryText");
	/** Free-delivery hint under a paid Delivery row ({@code PriceDetailsViewHolder.bindDeliveryHint}); GONE otherwise. */
	private static final By DELIVERY_HINT = descendant(BILL_ID, "tvDeliveryHint");

	/** The bill's Delivery value (FREE = 0; empty when the row is hidden) and the hint under it (empty when hidden). */
	public record Delivery(Optional<BigDecimal> fee, Optional<String> hint) {
	}

	/**
	 * The bill's Delivery row and free-delivery hint. Call right after {@link #bill()} (which brings the whole bill
	 * block on screen) so both come from the same bill.
	 */
	public Delivery delivery() {
		dragForwardUntilPresent(id(BILL_TOTAL_ID));
		Optional<BigDecimal> fee = all(DELIVERY_FEE).stream().findFirst().map(WebElement::getText)
				.map(BillMath::signedAmount);
		Optional<String> hint = all(DELIVERY_HINT).stream().findFirst().map(e -> e.getText().trim())
				.filter(t -> !t.isEmpty());
		return new Delivery(fee, hint);
	}

	/** One item row as shown. */
	public record ItemRow(String name, BigDecimal pricePerPiece, int piecesPerSet, int quantity,
			BigDecimal lineAmount) {
	}

	/** Number of items in the cart per the list header ("8 items in Parcel"). Call with the list at its top. */
	public int itemCount() {
		return parseInt(textOf(LIST_ITEM_COUNT), "list header item count");
	}

	/** Waits until the list header shows fewer than {@code previous} items, and returns the new count. */
	public int waitItemCountBelow(int previous) {
		return waitFor().withMessage("Cart item count did not drop below " + previous).until(d -> {
			int now = itemCount();
			return now < previous ? now : null;
		});
	}

	/** Number of items per the bill header ("(8 items)"). */
	public int billItemCount() {
		dragForwardUntilPresent(id(BILL_HEADER_ID));
		return parseInt(textOf(BILL_ITEM_COUNT), "bill item count");
	}

	/**
	 * Every item row, top to bottom: returns the list to its start, then reads the complete rows on screen and drags
	 * the list on by half its height (screens overlap; {@link #appendScrolled} drops the overlap) until a screen adds
	 * no row.
	 */
	public List<ItemRow> items() {
		scrollToId(LIST_TOP_ID);
		List<ItemRow> rows = new ArrayList<>();
		for (int page = 0; page < MAX_ITEM_PAGES; page++) {
			List<ItemRow> onScreen = itemsOnScreen();
			int before = rows.size();
			rows = appendScrolled(rows, onScreen);
			if (page > 0 && rows.size() == before) {
				return rows;
			}
			dragListForward(LIST, 0.5);
		}
		throw new IllegalStateException("Cart list still adding rows after " + MAX_ITEM_PAGES + " screens: " + rows);
	}

	/** Rows whose five fields are all on screen, in screen order; a row cut by the screen edge is left out. */
	private List<ItemRow> itemsOnScreen() {
		List<ItemRow> rows = new ArrayList<>();
		for (WebElement row : all(ITEM)) {
			readRow(row).ifPresent(rows::add);
		}
		return rows;
	}

	/** The row's five fields; empty when it is cut by the screen edge. */
	private static Optional<ItemRow> readRow(WebElement row) {
		List<String> fields = new ArrayList<>();
		for (By field : List.of(ITEM_NAME, ITEM_PRICE, ITEM_PIECES, ITEM_QTY, ITEM_LINE_AMOUNT)) {
			row.findElements(field).stream().findFirst().map(WebElement::getText).ifPresent(fields::add);
		}
		if (fields.size() != 5) {
			return Optional.empty();
		}
		// parseRupees: the special-price line reads "₹99/pc", every other line "₹130".
		BigDecimal price = parseRupees(fields.get(1))
				.orElseThrow(() -> new IllegalStateException("No price in the cart row " + fields));
		return Optional.of(new ItemRow(fields.get(0).trim(), price,
				parseInt(fields.get(2), "pieces per set"), parseInt(fields.get(3), "quantity"),
				BillMath.signedAmount(fields.get(4))));
	}

	// ---- Special Price Store line (STORE-04, STORE-05) ----

	/** Blue "₹99 Store" badge on the image of the one special-price line ({@code CartItemViewHolder}). */
	private static final By DEAL_BADGE = id("tvDealBadge");

	/** The special-price line: its row (price per piece = the deal price) and its badge text. */
	public record DealLine(ItemRow item, String badge) {
	}

	/** Every special-price line, read while scrolling the whole list; the app allows at most one. */
	public List<DealLine> dealLines() {
		toListTop();
		List<ItemRow> seen = new ArrayList<>();
		List<DealLine> deals = new ArrayList<>();
		for (int page = 0; page < MAX_ITEM_PAGES; page++) {
			int before = seen.size();
			rowsWithBadges().forEach((item, badge) -> {
				if (!seen.contains(item)) {
					seen.add(item);
					badge.ifPresent(text -> deals.add(new DealLine(item, text)));
				}
			});
			if (page > 0 && seen.size() == before) {
				return deals;
			}
			dragListForward(LIST, 0.5);
		}
		throw new IllegalStateException("Cart list still adding rows after " + MAX_ITEM_PAGES + " screens: " + seen);
	}

	/** Complete rows on screen with their deal badge; read again when the cart redraws meanwhile (it does on opening). */
	private Map<ItemRow, Optional<String>> rowsWithBadges() {
		return waitFor().withMessage("Cart rows kept redrawing").until(d -> {
			Map<ItemRow, Optional<String>> rows = new LinkedHashMap<>();
			for (WebElement row : all(ITEM)) {
				Optional<String> badge = row.findElements(DEAL_BADGE).stream().findFirst().map(b -> b.getText().trim());
				readRow(row).ifPresent(item -> rows.put(item, badge));
			}
			return rows;
		});
	}

	/** Removes the first line on the cart's first screen that is not the special-price one, and waits for it to go. */
	public CartScreen removeFirstRegularItem() {
		toListTop();
		WebElement cross = all(ITEM).stream().filter(row -> row.findElements(DEAL_BADGE).isEmpty())
				.flatMap(row -> row.findElements(id("ibCross")).stream()).findFirst()
				.orElseThrow(() -> new IllegalStateException("No regular line on the cart's first screen"));
		cross.click();
		waitFor().withMessage("Cart item not removed").until(ExpectedConditions.stalenessOf(cross));
		return this;
	}

	/**
	 * {@code collected} followed by the rows of {@code page} below the longest run that ends {@code collected} and
	 * starts {@code page} (the part both screens show).
	 */
	public static <T> List<T> appendScrolled(List<T> collected, List<T> page) {
		int overlap = Math.min(collected.size(), page.size());
		while (overlap > 0 && !collected.subList(collected.size() - overlap, collected.size())
				.equals(page.subList(0, overlap))) {
			overlap--;
		}
		List<T> merged = new ArrayList<>(collected);
		merged.addAll(page.subList(overlap, page.size()));
		return merged;
	}

	/**
	 * The bill as shown, in screen order. Brings the whole block on screen (its header, then its last line; the block is
	 * shorter than the screen) and fails on a rupee value it does not map, so a new kind of line cannot go unchecked.
	 */
	public Bill bill() {
		// The rating sheet can pop up over the cart a moment after it opens, hiding the list.
		new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(2));
		dragForwardUntilPresent(id(BILL_HEADER_ID));
		dragForwardUntilPresent(id(BILL_TOTAL_ID));
		if (!isPresent(id(BILL_HEADER_ID))) {
			throw new IllegalStateException("Cart bill does not fit on the screen");
		}
		Map<String, String> shown = new LinkedHashMap<>();
		for (WebElement e : all(BILL_TEXTS)) {
			String resourceId = e.getAttribute("resource-id");
			shown.put(resourceId.substring(resourceId.indexOf(":id/") + 4), e.getText());
		}
		List<Bill.Row> rows = new ArrayList<>();
		Set<String> mapped = new HashSet<>(BILL_NON_LINES);
		for (Object[] line : BILL_ROWS) {
			String labelId = (String) line[0];
			String valueId = (String) line[1];
			mapped.add(labelId);
			mapped.add(valueId);
			if (shown.containsKey(valueId)) {
				rows.add(new Bill.Row(shown.getOrDefault(labelId, labelId).trim(),
						BillMath.signedAmount(shown.get(valueId)), (Bill.Role) line[2]));
			}
		}
		shown.forEach((viewId, text) -> {
			if (!mapped.contains(viewId) && text.contains("₹")) {
				throw new IllegalStateException("Cart bill line not mapped: " + viewId + " = '" + text + "'");
			}
		});
		return new Bill(rows);
	}

	/** The first item row on screen; call with the list at its top (as the cart opens). */
	public ItemRow firstItem() {
		visible(ITEM);
		return itemsOnScreen().stream().findFirst()
				.orElseThrow(() -> new IllegalStateException("No complete item row on the cart screen"));
	}

	/**
	 * Taps the image of the first item row on screen (the one {@link #firstItem()} read) and returns its product page;
	 * fails if no product page opens.
	 */
	public ProductScreen openFirstItemProduct() {
		WebElement row = visible(ITEM);
		row.findElement(ITEM_IMAGE).click();
		ProductScreen product = new ProductScreen();
		if (!product.isLoaded(Duration.ofSeconds(20))) {
			throw new IllegalStateException("Tapping the first cart item's image did not open its product page");
		}
		return product;
	}

	// ---- Milestones (CART-12). Quantity changes and removals only; never taps Place Order. ----

	/** Qty dropdown of an item row: opens the "Select Quantity" sheet (one chip per orderable set count). */
	private static final By ITEM_QTY_BUTTON = id("mbQty");
	/**
	 * Chips "1".."max" ({@code QuantityBottomSheetFragment.setUI}, max = {@code CartItemViewHolder} maxItem). They sit
	 * in a single-line strip ({@code hsvChips}, quantity_bottomsheet_fragment.xml:43-60) of 57dp chips, wider than the
	 * screen with 10 chips, so chips past its right edge are missing from the dump until the strip is dragged.
	 */
	private static final By QTY_OPTIONS = children("chipgroupQty");
	private static final By QTY_STRIP = id("hsvChips");
	private static final int MAX_CHIP_PAGES = 8;
	/** The quantity sheet's own APPLY (sets the row's quantity) and close cross. */
	private static final By QTY_APPLY = id("mbApply");
	private static final By QTY_CLOSE = id("ivClose");
	private static final Duration BILL_UPDATE_TIMEOUT = Duration.ofSeconds(60);

	/** One chip of the quantity sheet: its set count and whether it is the selected (current) one. */
	public record QuantityOption(int sets, boolean checked) {
	}

	/**
	 * Raises the quantity of the first item row on the cart's first screen that can take more sets to the next option
	 * its sheet offers (one chip right of the selected one), so the cart value grows in small steps. Returns false
	 * (changing nothing) when no row on that screen can be raised.
	 */
	public boolean raiseAQuantityOneOption() {
		toListTop();
		visible(ITEM);
		int rows = all(ITEM).size();
		for (int i = 0; i < rows; i++) {
			List<WebElement> buttons = all(ITEM).get(i).findElements(ITEM_QTY_BUTTON);
			if (buttons.isEmpty()) {
				continue; // row cut by the screen edge
			}
			buttons.get(0).click();
			visible(QTY_OPTIONS);
			List<QuantityOption> options = readQuantityOptions();
			int current = options.stream().filter(QuantityOption::checked).mapToInt(QuantityOption::sets).findFirst()
					.orElse(0);
			Optional<QuantityOption> next = options.stream().filter(o -> o.sets() > current).findFirst();
			tap(QTY_CLOSE); // reading dragged the strip to its end: reopen so the next chip can be reached from the start
			waitGone(QTY_OPTIONS);
			if (next.isPresent()) {
				all(ITEM).get(i).findElements(ITEM_QTY_BUTTON).get(0).click();
				visible(QTY_OPTIONS);
				qtyChip(next.get().sets()).orElseThrow(() -> new IllegalStateException(
						"Quantity chip " + next.get().sets() + " not found in " + options)).click();
				tap(QTY_APPLY);
				waitGone(QTY_OPTIONS);
				log.info("Raised a cart item from " + current + " to " + next.get().sets() + " sets");
				return true;
			}
		}
		return false;
	}

	/**
	 * Every option the first item row's quantity sheet offers, left to right, read without changing anything: the sheet
	 * is closed with its cross. Call with the list at its top.
	 */
	public List<QuantityOption> firstItemQuantityOptions() {
		openFirstItemQuantitySheet();
		List<QuantityOption> options = readQuantityOptions();
		tap(QTY_CLOSE);
		waitGone(QTY_OPTIONS);
		return options;
	}

	/**
	 * Opens the quantity sheet of the first item row on screen that has a Qty button and picks {@code sets} with APPLY.
	 * Returns false (closing the sheet, changing nothing) when the sheet offers no such option (item at its maximum).
	 * Call with the list at its top.
	 */
	public boolean setFirstItemQuantity(int sets) {
		openFirstItemQuantitySheet();
		Optional<WebElement> option = qtyChip(sets);
		if (option.isEmpty()) {
			tap(QTY_CLOSE);
			waitGone(QTY_OPTIONS);
			return false;
		}
		option.get().click();
		tap(QTY_APPLY);
		waitGone(QTY_OPTIONS);
		log.info("Set the first cart item to " + sets + " sets");
		return true;
	}

	private void openFirstItemQuantitySheet() {
		WebElement button = all(ITEM).stream().flatMap(row -> row.findElements(ITEM_QTY_BUTTON).stream()).findFirst()
				.orElseThrow(() -> new IllegalStateException("No cart item row with a Qty button on screen"));
		button.click();
		visible(QTY_OPTIONS);
	}

	/** Chips on screen, left to right (a chip cut by the strip's edge included). */
	private List<QuantityOption> chipsOnScreen() {
		List<QuantityOption> chips = new ArrayList<>();
		for (WebElement chip : all(QTY_OPTIONS)) {
			chips.add(new QuantityOption(parseInt(chip.getText(), "quantity option"),
					"true".equals(chip.getAttribute("checked"))));
		}
		return chips;
	}

	/**
	 * Every chip of the open sheet: reads the chips on screen and drags the strip on by half its width (screens overlap;
	 * {@link #appendScrolled} drops the overlap) until a drag adds no chip. Leaves the strip at its end.
	 */
	private List<QuantityOption> readQuantityOptions() {
		List<QuantityOption> options = new ArrayList<>();
		for (int page = 0; page < MAX_CHIP_PAGES; page++) {
			int before = options.size();
			options = appendScrolled(options, chipsOnScreen());
			if (page > 0 && options.size() == before) {
				return options;
			}
			dragRowForward(QTY_STRIP, 0.5);
		}
		throw new IllegalStateException("Quantity strip still adding chips after " + MAX_CHIP_PAGES + " drags: " + options);
	}

	/**
	 * The chip reading {@code sets}, fully on screen, dragging the strip towards its end until it is; empty when the
	 * strip reaches its end without it. A chip cut by the strip's edge (narrower than the widest chip on screen) is not
	 * tapped: a tap on its sliver could miss and APPLY would then keep the old quantity.
	 */
	private Optional<WebElement> qtyChip(int sets) {
		String wanted = Integer.toString(sets);
		List<QuantityOption> previous = List.of();
		for (int page = 0; page < MAX_CHIP_PAGES; page++) {
			List<WebElement> chips = all(QTY_OPTIONS);
			int widest = chips.stream().mapToInt(c -> c.getRect().getWidth()).max().orElse(0);
			Optional<WebElement> chip = chips.stream().filter(c -> c.getText().trim().equals(wanted))
					.filter(c -> c.getRect().getWidth() >= widest * 0.9).findFirst();
			if (chip.isPresent()) {
				return chip;
			}
			List<QuantityOption> now = chipsOnScreen();
			if (now.equals(previous)) {
				return Optional.empty(); // the drag moved nothing: strip at its end
			}
			previous = now;
			dragRowForward(QTY_STRIP, 0.5);
		}
		return Optional.empty();
	}

	/** The first item row once it shows {@code sets} sets (the cart re-fetches after a quantity change). */
	public ItemRow firstItemWithQuantity(int sets) {
		toListTop();
		return waitFor(BILL_UPDATE_TIMEOUT).withMessage("First cart item never showed " + sets + " sets")
				.until(d -> itemsOnScreen().stream().findFirst().filter(r -> r.quantity() == sets).orElse(null));
	}

	/** The bill once its Total Price no longer reads {@code previousItemsTotal} (no milestone-coupon condition). */
	public Bill billOnceItemsTotalChangedFrom(BigDecimal previousItemsTotal) {
		return waitFor(BILL_UPDATE_TIMEOUT).withMessage("Cart bill still on Total Price " + previousItemsTotal)
				.until(d -> {
					Bill bill = bill();
					return bill.required(Bill.Role.ITEMS_TOTAL).compareTo(previousItemsTotal) != 0 ? bill : null;
				});
	}

	/** Removes the first item row (its cross; no confirmation) and waits for that row to go. */
	public CartScreen removeFirstItem() {
		toListTop();
		WebElement cross = clickable(REMOVE_ITEM);
		cross.click();
		waitFor().withMessage("Cart item not removed").until(ExpectedConditions.stalenessOf(cross));
		log.info("Removed a cart item");
		return this;
	}

	/** Drags the list back to its top (UiScrollable gives up on this list over long distances). */
	public void toListTop() {
		for (int i = 0; i < MAX_ITEM_PAGES && !isPresent(id(LIST_TOP_ID)); i++) {
			dragListBackward(LIST, 0.6);
		}
		visible(id(LIST_TOP_ID));
	}

	/**
	 * The bill once its items total no longer reads {@code previousItemsTotal} (the cart re-fetches its bill after a
	 * quantity change or removal) and its coupon is the one Milestones expects for that total (the coupon can arrive
	 * in a later response). Fails if that is not so after {@code BILL_UPDATE_TIMEOUT}.
	 */
	public Bill billAfterChange(BigDecimal previousItemsTotal) {
		return waitFor(BILL_UPDATE_TIMEOUT).withMessage("Cart bill still on Total Price " + previousItemsTotal
				+ " or without its milestone coupon").until(d -> {
					Bill bill = bill();
					return bill.required(Bill.Role.ITEMS_TOTAL).compareTo(previousItemsTotal) != 0
							&& couponSettled(bill) ? bill : null;
				});
	}

	/** The bill once its coupon is the one Milestones expects for its Total Price (see billAfterChange). */
	public Bill billWithSettledCoupon() {
		return waitFor(BILL_UPDATE_TIMEOUT).withMessage("Cart bill never showed its milestone coupon").until(d -> {
			Bill bill = bill();
			return couponSettled(bill) ? bill : null;
		});
	}

	private static boolean couponSettled(Bill bill) {
		Optional<Integer> expected = Milestones.couponFor(bill.required(Bill.Role.ITEMS_TOTAL)).map(Tier::discount);
		return Milestones.appliedCoupon(bill).map(c -> c.amount().intValueExact()).equals(expected);
	}

	/**
	 * Drags the list forward until {@code target} is on screen. UiScrollable ({@code scrollToId}) gives up on this list
	 * over longer distances (seen on device: NoSuchElement from the list top to the bill).
	 */
	private void dragForwardUntilPresent(By target) {
		for (int i = 0; i < MAX_ITEM_PAGES && !isPresent(target); i++) {
			if (isPresent(SystemDialogs.RATING_NOT_NOW)) {
				new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1)); // it hides the whole list
			}
			dragListForward(LIST, 0.5);
		}
		if (!isPresent(target)) {
			throw new IllegalStateException("Cart list never showed " + target + " after " + MAX_ITEM_PAGES + " drags");
		}
	}

	private static int parseInt(String text, String what) {
		String digits = text == null ? "" : text.replaceAll("[^0-9]", "");
		if (digits.isEmpty()) {
			throw new IllegalStateException("No number in " + what + ": '" + text + "'");
		}
		return Integer.parseInt(digits);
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
