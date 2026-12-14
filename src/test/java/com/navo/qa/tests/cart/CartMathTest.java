package com.navo.qa.tests.cart;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import com.navo.qa.core.Bill;
import com.navo.qa.core.BillMath;
import com.navo.qa.core.AppControl;
import com.navo.qa.flows.CartFlow;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.CartScreen;
import com.navo.qa.screens.CartScreen.ItemRow;
import com.navo.qa.screens.PaymentDetailsScreen;
import com.navo.qa.screens.PaymentDetailsScreen.PaymentSplit;
import com.navo.qa.screens.ProductScreen;
import com.navo.qa.tests.BaseTest;

/**
 * The cart's and payment page's numbers agree with each other: the app's own bill rows are the source of truth (no GST
 * rate is assumed). Writes to the test account's cart only to reach two items; never taps Pay / Confirm Order.
 */
public class CartMathTest extends BaseTest {

	/**
	 * Keeps the shared test account's cart small (see {@link CartFlow#trimCart()}), once per run. Regression runs
	 * only: smoke adds one item a run and must stay fast. TestNG runs BaseTest.startDriver first.
	 */
	@BeforeClass(groups = "regression")
	public void trimCart() {
		AppControl.restart();
		CartFlow.trimCart();
	}

	private static final int MIN_ITEMS = 2;

	private static CartScreen cartWithTwoItems() {
		LoginFlow.ensureLoggedIn();
		CartScreen cart = CartFlow.cartWithItems(MIN_ITEMS);
		assertTrue(cart.hasItems(), "Cart lists items");
		return cart;
	}

	@Test(groups = { "regression" }, description = "CART-09: cart item lines add up to the bill's items total, and the bill rows add up to Final Amount")
	public void cartBillAddsUp() {
		CartScreen cart = cartWithTwoItems();

		List<ItemRow> items = cart.items();
		for (ItemRow item : items) {
			BigDecimal expected = BillMath.lineAmount(item.pricePerPiece(), item.piecesPerSet(), item.quantity());
			assertTrue(BillMath.withinTolerance(item.lineAmount(), expected),
					"Line amount = price x pieces x sets for " + item);
		}
		Bill bill = cart.bill();
		assertEquals(items.size(), cart.billItemCount(), "Item rows read vs the bill's item count: " + items);

		BigDecimal itemsTotal = bill.required(Bill.Role.ITEMS_TOTAL);
		BigDecimal linesSum = BillMath.sum(items.stream().map(ItemRow::lineAmount).toList());
		assertTrue(BillMath.withinTolerance(itemsTotal, linesSum),
				"Items total " + itemsTotal + " = sum of item lines " + linesSum + " " + items);
		assertEquals(BillMath.mismatch(bill), Optional.empty(), "Cart bill adds up");
	}

	@Test(groups = { "regression" }, description = "CART-10: a cart item opens its product page with the same name, price and set size; Back returns to the cart")
	public void cartItemOpensMatchingPdp() {
		CartScreen cart = cartWithTwoItems();
		ItemRow first = cart.firstItem();

		ProductScreen product = cart.openFirstItemProduct();
		assertEquals(product.title(), first.name(), "Product page name");
		assertEquals(product.pricePerPiece().compareTo(first.pricePerPiece()), 0,
				"Product page price per piece " + product.pricePerPiece() + " vs cart " + first.pricePerPiece());
		assertEquals(product.piecesPerSet(), first.piecesPerSet(), "Product page set size (pieces)");

		product.back();
		assertTrue(cart.hasItems(), "Back returns to the cart");
	}

	@Test(groups = { "regression" }, description = "CART-11: the payment page bill adds up, matches the cart's Final Amount, and its payment split covers the total")
	public void paymentPageBillAddsUp() {
		CartScreen cart = cartWithTwoItems();
		BigDecimal cartFinal = cart.bill().required(Bill.Role.TOTAL);

		PaymentDetailsScreen payment = cart.proceedToPaymentDetails();
		Bill bill = payment.bill();
		assertEquals(BillMath.mismatch(bill), Optional.empty(), "Payment page bill adds up");
		BigDecimal total = bill.required(Bill.Role.TOTAL);
		assertEquals(total.compareTo(cartFinal), 0, "Payment page total " + total + " = cart Final Amount " + cartFinal);

		PaymentSplit split = payment.paymentSplit();
		if (split.payOnDelivery().isPresent()) {
			BigDecimal advance = split.advance().orElse(BigDecimal.ZERO);
			assertTrue(BillMath.splitAddsUp(total, split.walletUsed(), advance, split.payOnDelivery().get()),
					"Advance + pay on delivery = total - wallet: " + split + ", total " + total);
		}
		if (split.payNow().isPresent() && split.advance().isPresent()) {
			assertEquals(split.payNow().get().compareTo(split.advance().get()), 0, "To Pay = advance: " + split);
		}

		cart = payment.editItems();
		assertTrue(cart.hasPlaceOrder(), "Back in the cart after Edit items");
	}
}
