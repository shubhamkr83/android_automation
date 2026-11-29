package com.navo.qa.screens;

import java.time.Duration;
import java.util.OptionalInt;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;

import com.navo.qa.core.BaseScreen;

/**
 * Product page ({@code ProductDescriptionPage}, {@code product_discription_page}). Bottom bar: "Add"
 * ({@code mbApply}), the cart pill ({@code clCart}, holding the place-order icon {@code mbPlaceOrder}, the cart's
 * thumbnails and {@code mtShortlistNumber} "0N items") and its badge {@code tvParcelCount}, or "Out of stock".
 *
 * <p>Add writes to the cart (first add: a buy-intent record). After an add, "Add" is hidden and the pill fills the
 * row. The cart pill opens the cart through {@link CartScreen#enter(Runnable)} (pre-enquiry, ad video, KYC gate).
 */
public class ProductScreen extends BaseScreen {

	/** Share button background: only this layout has it, and the app never hides it. */
	static final By LANDMARK = id("ivShareBg");
	/** "Add" ({@code mbApply}) is hidden when the product is already in the cart and disabled when out of stock. */
	private static final By ADD = id("mbApply");
	private static final By PLACE_ORDER = id("mbPlaceOrder");
	private static final By OUT_OF_STOCK = id("mbOutOfStock");
	private static final By CART_PILL = id("clCart");
	/** Cart badge: number of products in the cart; shown beside a visible "Add" only. */
	private static final By CART_BADGE = id("tvParcelCount");
	/** "0N items" inside the pill once the product is in the cart. */
	private static final By CART_ITEMS_TEXT = id("mtShortlistNumber");
	/** Shimmer stopped by the cart response (handleCartWithItems / handleEmptyCart): the bottom bar is settled. */
	private static final By SHIMMER = id("profileShimmerLayout");

	public ProductScreen waitLoaded() {
		visible(LANDMARK);
		return this;
	}

	public boolean isLoaded(Duration within) {
		return isShown(LANDMARK, within);
	}

	/** True when the bottom bar shows one of its states: Add, the cart's place-order icon, or Out of stock. */
	public boolean hasBuyBar() {
		return waitForAny(Duration.ofSeconds(10), ADD, PLACE_ORDER, OUT_OF_STOCK).isPresent();
	}

	/** True when the product can be added: in stock and not already in the cart (waits for the cart response). */
	public boolean canAdd() {
		isGoneWithin(SHIMMER, Duration.ofSeconds(20));
		if (!hasBuyBar() || isShown(OUT_OF_STOCK, Duration.ofSeconds(1))) {
			return false;
		}
		return all(ADD).stream().anyMatch(e -> e.isDisplayed() && e.isEnabled());
	}

	/** Products in the cart per the badge; 0 when the badge is hidden (empty cart). Read before {@link #addToCart()}. */
	public int cartCountBeforeAdd() {
		return all(CART_BADGE).stream().filter(WebElement::isDisplayed).findFirst()
				.map(e -> parseCount(e.getText()).orElse(0)).orElse(0);
	}

	/** Taps "Add" (writes to the cart). */
	public ProductScreen addToCart() {
		tap(ADD);
		return this;
	}

	public boolean hasCartPill() {
		return isShown(CART_PILL, Duration.ofSeconds(15));
	}

	/**
	 * Waits up to 20 s for "Add" to be gone and the pill to read {@code expected} items, then returns the count the
	 * pill shows (empty when it shows none).
	 */
	public OptionalInt cartItemsShown(int expected) {
		try {
			waitFor(Duration.ofSeconds(20)).until(d -> all(ADD).stream().noneMatch(WebElement::isDisplayed)
					&& pillCount().equals(OptionalInt.of(expected)));
		} catch (TimeoutException e) {
			// Not there in time: the caller asserts on the value returned below.
		}
		return pillCount();
	}

	private OptionalInt pillCount() {
		return all(CART_ITEMS_TEXT).stream().filter(WebElement::isDisplayed).findFirst()
				.map(e -> parseCount(e.getText())).orElse(OptionalInt.empty());
	}

	/** Opens the cart from the pill. The app does nothing when the cart is empty. */
	public CartScreen openCart() {
		return CartScreen.enter(() -> tap(CART_PILL));
	}

	/** Digits of a count label such as "03 items" or "1"; empty when it has none. */
	public static OptionalInt parseCount(String text) {
		String digits = text == null ? "" : text.replaceAll("\\D", "");
		return digits.isEmpty() ? OptionalInt.empty() : OptionalInt.of(Integer.parseInt(digits));
	}
}
