package com.navo.qa.tests.cart;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.OptionalInt;

import org.testng.SkipException;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import com.navo.qa.core.AppControl;
import com.navo.qa.core.Bill;
import com.navo.qa.flows.CartFlow;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.CartBar;
import com.navo.qa.screens.CartScreen;
import com.navo.qa.screens.ChatScreen;
import com.navo.qa.screens.HomeScreen;
import com.navo.qa.screens.LanguageScreen.Language;
import com.navo.qa.screens.LowOrderSheet;
import com.navo.qa.screens.PaymentDetailsScreen;
import com.navo.qa.screens.ProductScreen;
import com.navo.qa.tests.BaseTest;

/**
 * Cart flows up to payment details, the last safe screen. They write to the test account's cart (adds stay there)
 * and need an account with a saved delivery address. Nothing here taps Pay now / Confirm Order.
 */
public class CartTest extends BaseTest {

	/**
	 * Keeps the shared test account's cart small (see {@link CartFlow#trimCart()}), once per run. Regression runs
	 * only: smoke adds one item a run and must stay fast. TestNG runs BaseTest.startDriver first.
	 */
	@BeforeClass(groups = "regression")
	public void trimCart() {
		AppControl.restart();
		CartFlow.trimCart();
	}

	@Test(groups = { "smoke", "regression" }, description = "PDP-01: Add on a product page shows the cart pill with one more item")
	public void addToCartShowsCartPill() {
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded();
		ProductScreen product = CartFlow.openAddableProduct(home);
		int expected = product.cartCountBeforeAdd() + 1;

		product.addToCart();
		assertTrue(product.hasCartPill(), "Cart pill shown after Add");
		assertEquals(product.cartItemsShown(expected), OptionalInt.of(expected), "Cart pill item count after Add");
	}

	@Test(groups = { "smoke", "regression" }, description = "PDP-02: the product page cart pill opens the cart")
	public void productPageOpensCart() {
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded();
		ProductScreen product = CartFlow.openAddableProduct(home);
		product.addToCart();
		assertTrue(product.hasCartPill(), "Cart pill shown after Add");

		CartScreen cart = product.openCart();
		assertTrue(cart.hasPlaceOrder(), "Cart shows Place Order");
	}

	/**
	 * The pill's place-order icon has its own listener, with the same action as the pill's
	 * (ProductDescriptionPage.kt:388-393). With items in the cart and a product that is not one of them, the pill shrinks
	 * to that icon beside "Add" (ProductDescriptionPage.kt:645-689); nothing is added here.
	 */
	@Test(groups = "regression", description = "PDP-02: with items in the cart, the product page's place-order icon beside Add opens the cart")
	public void productPagePlaceOrderIconOpensCart() {
		ProductScreen product = CartFlow.openAddableProduct(CartFlow.homeWithCartItem());
		assertTrue(product.isPlaceOrderIconShown(Duration.ofSeconds(10)), "Place-order icon shown beside Add");

		CartScreen cart = product.openCartFromPlaceOrderIcon();
		assertTrue(cart.hasItems(), "Cart lists at least one item");
		assertTrue(cart.hasPlaceOrder(), "Cart shows Place Order");
	}

	@Test(groups = { "smoke", "regression" }, description = "CART-01: Home cart pill opens the cart with items; Back returns Home")
	public void homeCartPillOpensCart() {
		HomeScreen home = CartFlow.homeWithCartItem();

		CartScreen cart = home.openCart();
		assertTrue(cart.hasItems(), "Cart lists at least one item");
		assertTrue(cart.hasPlaceOrder(), "Cart shows Place Order");

		cart.close();
		assertTrue(home.isLoaded(Duration.ofSeconds(15)), "Back on Home");
	}

	/** Cart Backs between two back sheets, and the first Back after a fresh install that shows one. */
	private static final int BACK_SHEET_EVERY = 6;
	private static final int FIRST_BACK_SHEET = 2;

	/**
	 * Back shows a sheet when the saved {@code cartNegativeFlowCount % 6 == 2} and the cart has items
	 * (PaymentWebviewFragment.kt:353-378; system Back the same, MainActivity.kt:1679-1707). Opening the cart adds 1
	 * (PaymentWebviewFragment.kt:173-174) and so does the sheet itself (CartNegativeBottomDialogFragment.kt:57,
	 * BizupOrderBookBottomSheetFragment.kt:61), so with the sheet's cross, which stays in the cart, every Back moves
	 * the count on by 1: sheets come on Backs 2, 8, 14... The count survives restarts and stops at 60, after which no
	 * sheet shows, so this starts from cleared app data (count 0). Ends logged in.
	 */
	@Test(groups = "regression", description = "CART-01: the cart's back sheet shows on the 2nd Back after a fresh install and then on every 6th, not in between; its cross stays in the cart")
	public void cartBackSheetShowsEverySixthBack() {
		LoginFlow.freshLogin(Language.ENGLISH);
		HomeScreen home = CartFlow.homeWithCartItem();
		CartScreen cart = home.openCart();

		int last = FIRST_BACK_SHEET + BACK_SHEET_EVERY;
		for (int press = 1; press <= last; press++) {
			boolean sheet = cart.backShowsSheet();
			assertEquals(sheet, press % BACK_SHEET_EVERY == FIRST_BACK_SHEET, "Back sheet shown on cart Back " + press);
			if (sheet) {
				cart.closeBackSheet();
				assertTrue(cart.hasItems(), "Still in the cart after closing the back sheet (Back " + press + ")");
			} else {
				// The live-hours sheet makes Home show a one-time coachmark on the next visit, the Back right after it.
				if (press == FIRST_BACK_SHEET + 1) {
					home.dismissLiveCoachmarkIfShown(Duration.ofSeconds(5));
				}
				cart = home.openCart();
			}
		}
		assertFalse(cart.backShowsSheet(), "The Back after the second sheet returns Home");
	}

	@Test(groups = { "smoke", "regression" }, description = "CART-06: cart Place Order reaches payment details; Edit items returns to the cart")
	public void cartReachesPaymentDetailsAndBack() {
		CartScreen cart = CartFlow.homeWithCartItem().openCart();
		assertTrue(cart.hasItems(), "Cart lists at least one item");

		PaymentDetailsScreen details = cart.proceedToPaymentDetails();
		assertTrue(details.hasChangeAddress(), "Payment details: change address");
		assertTrue(details.hasPayButton(), "Payment details: Pay / Confirm Order button shown (not tapped)");
		assertTrue(details.hasEditItems(), "Payment details: edit items");
		assertTrue(details.hasBillHeader(), "Payment details: bill header");

		cart = details.editItems();
		assertTrue(cart.hasPlaceOrder(), "Back in the cart after Edit items");
	}

	/**
	 * The low-order sheet's "Pay ₹X" is the cart's booking amount (bill "Final Amount", {@code tvTotalAmountText} =
	 * {@code bookingAmount}), and the sheet only shows below its minimum. Whether it should show is not knowable from
	 * the cart (the minimum is the server's {@code discount_threshold_ui}, plus RC, repeat-buyer and once-per-session
	 * gates), so this checks only "if shown, its amounts are right" and skips when it does not show. Nothing on the sheet
	 * is tapped: it is closed with Back.
	 */
	@Test(groups = { "regression" }, description = "CART-06: the low-order sheet, when Place Order shows it, offers 'Pay ₹X' with X = the cart's booking amount and shows a cart total below its minimum")
	public void lowOrderSheetPaysTheBookingAmount() {
		CartScreen cart = CartFlow.homeWithCartItem().openCart();
		assertTrue(cart.hasItems(), "Cart lists at least one item");
		BigDecimal booking = cart.bill().required(Bill.Role.TOTAL);

		CartScreen.PlaceOrderStop stop = cart.placeOrderStoppingAtLowOrderSheet();
		if (stop.lowOrderSheet().isEmpty()) {
			assertTrue(stop.paymentDetails().orElseThrow().editItems().hasPlaceOrder(), "Back in the cart after Edit items");
			throw new SkipException("Low-order sheet not shown (cart total at or above the server minimum, repeat buyer, "
					+ "or RC low_order_value off): nothing to check");
		}
		LowOrderSheet sheet = stop.lowOrderSheet().get();
		BigDecimal pay = sheet.payAmount();
		LowOrderSheet.Progress progress = sheet.progress();
		assertTrue(sheet.dismiss().hasPlaceOrder(), "Back in the cart after closing the low-order sheet");

		assertEquals(pay.compareTo(booking), 0, "Low-order 'Pay' " + pay + " = cart booking amount " + booking);
		assertTrue(progress.cartTotal().compareTo(progress.minimum()) < 0,
				"Low-order sheet shown only below its minimum: " + progress);
	}

	/**
	 * The sheet sets the activity-scoped {@code lovViewed} when it opens (LowOrderBottomSheetFragment.kt:90), and
	 * {@code shouldShowLowOrderSheet} refuses once it is set (PaymentWebviewFragment.kt:512-518), so a second Place
	 * Order in the same app session goes straight to payment details. BaseTest relaunches the app before each test, so
	 * the first Place Order here is the session's first. Nothing on the sheet is tapped: it is closed with Back.
	 */
	@Test(groups = { "regression" }, description = "CART-06: a second Place Order in the same app session skips the low-order sheet and opens payment details")
	public void secondPlaceOrderSkipsLowOrderSheet() {
		CartScreen cart = CartFlow.homeWithCartItem().openCart();
		assertTrue(cart.hasItems(), "Cart lists at least one item");

		CartScreen.PlaceOrderStop first = cart.placeOrderStoppingAtLowOrderSheet();
		if (first.lowOrderSheet().isEmpty()) {
			assertTrue(first.paymentDetails().orElseThrow().editItems().hasPlaceOrder(), "Back in the cart after Edit items");
			throw new SkipException("Low-order sheet not shown on the first Place Order (cart total at or above the "
					+ "server minimum, repeat buyer, or RC low_order_value off): nothing to check");
		}
		cart = first.lowOrderSheet().get().dismiss();

		CartScreen.PlaceOrderStop second = cart.placeOrderStoppingAtLowOrderSheet();
		if (second.lowOrderSheet().isPresent()) {
			second.lowOrderSheet().get().dismiss();
		}
		assertTrue(second.lowOrderSheet().isEmpty(), "Low-order sheet not shown again in the same app session");
		assertTrue(second.paymentDetails().orElseThrow().hasPayButton(),
				"Second Place Order opens payment details (Pay not tapped)");
		assertTrue(second.paymentDetails().get().editItems().hasPlaceOrder(), "Back in the cart after Edit items");
	}

	/**
	 * Empties the test account's cart (approved). The other cart tests add what they need (homeWithCartItem adds a
	 * product when the cart bar is missing; PDP-01/02 always add), so they do not depend on this one's order.
	 */
	@Test(groups = { "regression" }, description = "CART-03: removing every item shows the empty cart; Explore returns Home. CART-14: Home then shows no milestone pill or Offers chip")
	public void emptyCartShowsEmptyState() {
		CartScreen cart = CartFlow.homeWithCartItem().openCart();
		assertTrue(cart.hasItems(), "Cart lists at least one item before emptying");

		cart.removeAllItems();
		assertTrue(cart.hasEmptyState(), "Empty cart state shown");

		HomeScreen home = cart.explore();
		assertTrue(home.isLoaded(Duration.ofSeconds(15)), "Explore returns Home");

		assertFirstAddToEmptyCart();
	}

	/**
	 * PDP-01 / CART-03 / CART-14 edge, run on the cart {@link #emptyCartShowsEmptyState} just emptied (emptying again costs
	 * minutes): Home's whole cart bar is hidden for an empty cart (HomePageFragmentObservers.kt:173-174), and with it
	 * the milestone pill and Offers chip inside it (view_cart_bar.xml; CartBarController leaves the bar's visibility to
	 * Home, HomePageFragment.kt:400-430); the product page
	 * keeps its pill GONE, so there is nothing to tap (ProductDescriptionPage.kt:1478-1480), and the first Add (the
	 * buy-intent path, ProductDescriptionPage.kt:355-375) reveals the pill reading one item. That Add also puts an item
	 * back in the cart for the tests after this one.
	 */
	private static void assertFirstAddToEmptyCart() {
		AppControl.restart(); // Home re-reads the server cart on load
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded().waitFeedLoaded();
		assertFalse(home.hasCartPill(Duration.ofSeconds(10)), "Home cart bar hidden while the cart is empty");
		CartBar bar = new CartBar();
		assertFalse(bar.isMilestonePillShown(Duration.ofSeconds(2)), "Home milestone pill hidden while the cart is empty");
		assertFalse(bar.isOffersChipShown(Duration.ofSeconds(1)), "Home Offers chip hidden while the cart is empty");

		ProductScreen product = CartFlow.openAddableProduct(home);
		assertFalse(product.isCartPillShown(Duration.ofSeconds(3)), "Product page cart pill hidden while the cart is empty");
		assertEquals(product.cartCountBeforeAdd(), 0, "Product page cart badge while the cart is empty");

		product.addToCart();
		assertTrue(product.hasCartPill(), "Cart pill appears after the first Add");
		assertEquals(product.cartItemsShown(1), OptionalInt.of(1), "Cart pill item count after the first Add");
	}

	@Test(groups = { "regression" }, description = "CART-05:applying a coupon lowers the cart's payable total; removing it restores the total")
	public void couponApplyAndRemoveChangesTotal() {
		CartScreen cart = CartFlow.cartWithCoupon();
		assertTrue(cart.hasItems(), "Cart lists at least one item");

		CartScreen.CouponStrip strip = cart.couponStrip();
		if (strip == CartScreen.CouponStrip.APPLIED) {
			// Left applied by an earlier, interrupted run: start from the un-couponed total.
			cart.removeCoupon();
			strip = cart.couponStrip();
		}
		if (strip != CartScreen.CouponStrip.APPLY) {
			throw new IllegalStateException("no applicable coupon for test account");
		}
		BigDecimal before = cart.payableTotal();

		// The coupon page is reachable only with more than one eligible coupon; one coupon is applied from the strip.
		String applied = cart.hasCouponPage() ? cart.openCouponPage().applyFirst() : cart.applyCouponInline();
		assertTrue(applied.contains("applied"), "Success dialog names the applied coupon: " + applied);
		cart.waitLoaded();
		BigDecimal discounted = cart.payableTotalChangedFrom(before);
		assertTrue(discounted.compareTo(before) < 0, "Payable total drops after apply: " + before + " -> " + discounted);
		assertEquals(cart.couponStrip(), CartScreen.CouponStrip.APPLIED, "Coupon strip shows APPLIED");

		cart.removeCoupon();
		BigDecimal restored = cart.payableTotalChangedFrom(discounted);
		assertEquals(restored.compareTo(before), 0, "Payable total restored after remove: " + before + " -> " + restored);
	}

	/**
	 * Uses the Neha bar's "Baat kare" ({@code btnTalkToAgent}), which always opens chat. The header help
	 * ({@code layoutHelp}) is not tapped: for a repeat buyer it opens WhatsApp, and that flag is not on screen. Nothing
	 * is sent in the chat. The cart's back sheet (every 6th back) is closed by {@link CartScreen#close()}.
	 */
	@Test(groups = { "regression" }, description = "CART-08: cart help opens Neha chat; closing returns to the cart; cart back returns Home")
	public void cartHelpOpensChat() {
		HomeScreen home = CartFlow.homeWithCartItem();
		CartScreen cart = home.openCart();
		if (!cart.hasTalkToAgent()) {
			throw new SkipException("Cart Neha 'Baat kare' button is hidden in this build (webview_fragment/btnTalkToAgent)");
		}

		ChatScreen chat = cart.openNehaChat();
		assertTrue(chat.isLoaded(Duration.ofSeconds(5)), "Neha chat opened from the cart");

		chat.closeChat();
		assertTrue(cart.hasItems(), "Back in the cart after closing chat");

		cart.close();
		assertTrue(home.isLoaded(Duration.ofSeconds(15)), "Cart back returns Home");
	}
}
