package com.navo.qa.screens;

import java.time.Duration;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

/**
 * Product page ({@code ProductDescriptionPage}, {@code product_discription_page}). Read-only: never taps Add or
 * place order.
 */
public class ProductScreen extends BaseScreen {

	/** Share button background: only this layout has it, and the app never hides it. */
	static final By LANDMARK = id("ivShareBg");
	/** "Add" ({@code mbApply}) is hidden when the product is already in the cart or out of stock. */
	private static final By ADD = id("mbApply");
	private static final By PLACE_ORDER = id("mbPlaceOrder");
	private static final By OUT_OF_STOCK = id("mbOutOfStock");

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
}
