package com.navo.qa.tests.cart;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import java.time.Duration;
import java.util.OptionalInt;

import org.testng.annotations.Test;

import com.navo.qa.flows.CartFlow;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.CartScreen;
import com.navo.qa.screens.HomeScreen;
import com.navo.qa.screens.PaymentDetailsScreen;
import com.navo.qa.screens.ProductScreen;
import com.navo.qa.tests.BaseTest;

/**
 * Cart flows up to payment details, the last safe screen. They write to the test account's cart (adds stay there)
 * and need an account with a saved delivery address. Nothing here taps Pay now / Confirm Order.
 */
public class CartTest extends BaseTest {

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
}
