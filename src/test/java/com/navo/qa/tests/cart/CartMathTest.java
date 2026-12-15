package com.navo.qa.tests.cart;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import org.testng.SkipException;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import com.navo.qa.core.Bill;
import com.navo.qa.core.BillMath;
import com.navo.qa.core.AppControl;
import com.navo.qa.core.FreeDelivery;
import com.navo.qa.flows.CartFlow;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.CartScreen;
import com.navo.qa.screens.CartScreen.ItemRow;
import com.navo.qa.screens.CartScreen.QuantityOption;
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
		assertCartAddsUp(cartWithTwoItems(), "");
	}

	/**
	 * Asserts what CART-09 checks: every item line = price x pieces x sets, the bill's item count and items total match
	 * the lines, and the bill rows add up to Final Amount. Returns the bill read.
	 */
	private static Bill assertCartAddsUp(CartScreen cart, String when) {
		List<ItemRow> items = cart.items();
		for (ItemRow item : items) {
			BigDecimal expected = BillMath.lineAmount(item.pricePerPiece(), item.piecesPerSet(), item.quantity());
			assertTrue(BillMath.withinTolerance(item.lineAmount(), expected),
					"Line amount = price x pieces x sets " + when + " for " + item);
		}
		Bill bill = cart.bill();
		assertEquals(items.size(), cart.billItemCount(), "Item rows read vs the bill's item count " + when + ": " + items);

		BigDecimal itemsTotal = bill.required(Bill.Role.ITEMS_TOTAL);
		BigDecimal linesSum = BillMath.sum(items.stream().map(ItemRow::lineAmount).toList());
		assertTrue(BillMath.withinTolerance(itemsTotal, linesSum),
				"Items total " + itemsTotal + " = sum of item lines " + linesSum + " " + when + " " + items);
		assertEquals(BillMath.mismatch(bill), Optional.empty(), "Cart bill adds up " + when);
		return bill;
	}

	/**
	 * Data-independent: whatever the cart's Total Price is today, the hint under the Delivery row must follow
	 * {@link FreeDelivery#hint} (RC defaults: every buyer eligible, threshold ₹7,000).
	 */
	@Test(groups = { "regression" }, description = "CART-09: the free-delivery hint under the Delivery row shows exactly 'Free above ₹7,000 (Unlock by adding ₹X more)' while delivery is charged below ₹7,000, and is hidden otherwise")
	public void freeDeliveryHintFollowsTheRule() {
		CartScreen cart = cartWithTwoItems();
		Bill bill = cart.bill();
		CartScreen.Delivery delivery = cart.delivery();
		BigDecimal cartTotal = bill.required(Bill.Role.ITEMS_TOTAL);
		assertEquals(delivery.hint(), FreeDelivery.hint(delivery.fee(), cartTotal, true),
				"Free-delivery hint at Total Price " + cartTotal + ", delivery " + delivery.fee() + ": " + bill);
	}

	/**
	 * Raises the first item by one set, reads the line and the bill, then restores the quantity before asserting, so a
	 * failed check never leaves the shared cart changed. Skips when the item is already at its highest option.
	 */
	@Test(groups = { "regression" }, description = "CART-09: raising an item's quantity by one set recomputes its line (price x pieces x sets) and the bill; restoring it restores both")
	public void quantityChangeRecomputesLineAndBill() {
		CartScreen cart = cartWithTwoItems();
		cart.toListTop();
		ItemRow before = cart.firstItem();
		BigDecimal totalBefore = cart.bill().required(Bill.Role.ITEMS_TOTAL);
		int raised = before.quantity() + 1;

		cart.toListTop();
		if (!cart.setFirstItemQuantity(raised)) {
			throw new SkipException("First cart item is already at its highest quantity option: " + before);
		}
		ItemRow after = cart.firstItemWithQuantity(raised);
		Bill raisedBill = cart.billOnceItemsTotalChangedFrom(totalBefore);
		BigDecimal totalRaised = raisedBill.required(Bill.Role.ITEMS_TOTAL);
		List<ItemRow> raisedItems = cart.items();

		// Restore before asserting anything about the raised cart.
		cart.toListTop();
		assertTrue(cart.setFirstItemQuantity(before.quantity()), "Quantity sheet offers the original " + before.quantity());
		ItemRow restored = cart.firstItemWithQuantity(before.quantity());
		BigDecimal totalRestored = cart.billOnceItemsTotalChangedFrom(totalRaised).required(Bill.Role.ITEMS_TOTAL);

		assertEquals(after.name(), before.name(), "Raised row is the same item");
		assertTrue(BillMath.withinTolerance(after.lineAmount(),
				BillMath.lineAmount(after.pricePerPiece(), after.piecesPerSet(), raised)),
				"Raised line = price x pieces x " + raised + ": " + after);
		BigDecimal oneSet = BillMath.lineAmount(before.pricePerPiece(), before.piecesPerSet(), 1);
		assertTrue(BillMath.withinTolerance(totalRaised.subtract(totalBefore), oneSet),
				"Total Price rose by one set (" + oneSet + "): " + totalBefore + " -> " + totalRaised);
		BigDecimal raisedLines = BillMath.sum(raisedItems.stream().map(ItemRow::lineAmount).toList());
		assertTrue(BillMath.withinTolerance(totalRaised, raisedLines),
				"Raised Total Price " + totalRaised + " = sum of item lines " + raisedLines + " " + raisedItems);
		assertEquals(BillMath.mismatch(raisedBill), Optional.empty(), "Cart bill adds up after raising the quantity");

		assertEquals(restored, before, "First item restored");
		assertEquals(totalRestored.compareTo(totalBefore), 0,
				"Total Price restored: " + totalBefore + " -> " + totalRestored);
	}

	/**
	 * The sheet lists chips 1..max ({@code QuantityBottomSheetFragment.setUI}); max is 10, or 2-5 when the item's expiry
	 * is RC {@code only_item_left} days away ({@code CartItemViewHolder.determineMaxItem}). Lowers the first item to one
	 * set and restores it before asserting, so a failed check never leaves the shared cart changed; that part is left
	 * out when the item is already at one set.
	 */
	@Test(groups = { "regression" }, description = "CART-10: the quantity sheet offers 1..max sets (10, or 2-5 for a nearly sold-out item) with the current quantity preselected; lowering the first item to 1 set makes its line price x pieces x 1, then its quantity is restored")
	public void quantitySheetOffersOneToMaxAndLowersToOne() {
		CartScreen cart = cartWithTwoItems();
		cart.toListTop();
		ItemRow before = cart.firstItem();
		List<QuantityOption> options = cart.firstItemQuantityOptions();

		Optional<ItemRow> lowered = Optional.empty();
		Optional<ItemRow> restored = Optional.empty();
		if (before.quantity() > 1) {
			cart.toListTop();
			assertTrue(cart.setFirstItemQuantity(1), "Quantity sheet offers 1 set");
			lowered = Optional.of(cart.firstItemWithQuantity(1));
			// Restore before asserting anything about the lowered cart.
			cart.toListTop();
			assertTrue(cart.setFirstItemQuantity(before.quantity()), "Quantity sheet offers the original " + before.quantity());
			restored = Optional.of(cart.firstItemWithQuantity(before.quantity()));
		}

		List<Integer> sets = options.stream().map(QuantityOption::sets).toList();
		assertTrue(!sets.isEmpty(), "Quantity sheet lists options");
		int max = sets.get(sets.size() - 1);
		assertEquals(sets, IntStream.rangeClosed(1, max).boxed().toList(), "Quantity options are 1.." + max);
		assertTrue(max == 10 || (max >= 2 && max <= 5), "Highest option is 10, or 2-5 for a nearly sold-out item: " + max);
		assertEquals(options.stream().filter(QuantityOption::checked).map(QuantityOption::sets).toList(),
				List.of(before.quantity()), "Only the current quantity is preselected: " + options);

		if (lowered.isPresent()) {
			ItemRow low = lowered.get();
			assertEquals(low.name(), before.name(), "Lowered row is the same item");
			assertTrue(BillMath.withinTolerance(low.lineAmount(),
					BillMath.lineAmount(low.pricePerPiece(), low.piecesPerSet(), 1)), "Line at 1 set = price x pieces: " + low);
			assertEquals(restored.orElseThrow(), before, "First item restored");
		}
	}

	/**
	 * The payment page binds the same {@code FreeDeliveryHint} rule as the cart (PaymentDetailsFragment.kt:686-691,
	 * PriceDetailsViewHolder.bindDeliveryHint), so its hint under Delivery must read like the cart's, or be hidden on
	 * both. Read-only: returns to the cart with Edit items.
	 */
	@Test(groups = { "regression" }, description = "CART-11: payment details shows the same free-delivery hint under Delivery as the cart (or none on both), per the free-delivery rule")
	public void paymentPageShowsCartsFreeDeliveryHint() {
		CartScreen cart = cartWithTwoItems();
		BigDecimal cartTotal = cart.bill().required(Bill.Role.ITEMS_TOTAL);
		CartScreen.Delivery cartDelivery = cart.delivery();

		PaymentDetailsScreen payment = cart.proceedToPaymentDetails();
		BigDecimal paymentTotal = payment.bill().required(Bill.Role.ITEMS_TOTAL);
		CartScreen.Delivery paymentDelivery = payment.delivery();
		assertEquals(paymentTotal.compareTo(cartTotal), 0,
				"Payment page Total Price " + paymentTotal + " = cart Total Price " + cartTotal);
		assertEquals(paymentDelivery.hint(), FreeDelivery.hint(paymentDelivery.fee(), paymentTotal, true),
				"Payment page free-delivery hint at Total Price " + paymentTotal + ", Delivery " + paymentDelivery.fee());
		assertEquals(paymentDelivery.hint(), cartDelivery.hint(), "Payment page hint vs cart hint (cart Delivery "
				+ cartDelivery.fee() + ", payment Delivery " + paymentDelivery.fee() + ")");

		cart = payment.editItems();
		assertTrue(cart.hasPlaceOrder(), "Back in the cart after Edit items");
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
