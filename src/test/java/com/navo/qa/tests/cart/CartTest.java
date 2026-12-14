package com.navo.qa.tests.cart;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.OptionalInt;

import org.testng.SkipException;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import com.navo.qa.core.AppControl;
import com.navo.qa.flows.CartFlow;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.CartScreen;
import com.navo.qa.screens.ChatScreen;
import com.navo.qa.screens.HomeScreen;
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

	@Test(groups = { "smoke", "regression" }, description = "CART-01: Home cart pill opens the cart with items; Back returns Home")
	public void homeCartPillOpensCart() {
		HomeScreen home = CartFlow.homeWithCartItem();

		CartScreen cart = home.openCart();
		assertTrue(cart.hasItems(), "Cart lists at least one item");
		assertTrue(cart.hasPlaceOrder(), "Cart shows Place Order");

		cart.close();
		assertTrue(home.isLoaded(Duration.ofSeconds(15)), "Back on Home");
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
	 * Empties the test account's cart (approved). The other cart tests add what they need (homeWithCartItem adds a
	 * product when the cart bar is missing; PDP-01/02 always add), so they do not depend on this one's order.
	 */
	@Test(groups = { "regression" }, description = "CART-03: removing every item shows the empty cart; Explore returns Home")
	public void emptyCartShowsEmptyState() {
		CartScreen cart = CartFlow.homeWithCartItem().openCart();
		assertTrue(cart.hasItems(), "Cart lists at least one item before emptying");

		cart.removeAllItems();
		assertTrue(cart.hasEmptyState(), "Empty cart state shown");

		HomeScreen home = cart.explore();
		assertTrue(home.isLoaded(Duration.ofSeconds(15)), "Explore returns Home");
	}

	@Test(groups = { "regression" }, description = "CART-05:applying a coupon lowers the cart's payable total; removing it restores the total")
	public void couponApplyAndRemoveChangesTotal() {
		CartScreen cart = CartFlow.homeWithCartItem().openCart();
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
