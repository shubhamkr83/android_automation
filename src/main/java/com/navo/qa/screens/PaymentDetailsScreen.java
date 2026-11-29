package com.navo.qa.screens;

import java.time.Duration;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

/**
 * Payment details ({@code PaymentDetailsFragment}, {@code payment_details_fragment}): the last safe screen before
 * paying. Read-only except {@link #editItems()}.
 *
 * <p>⛔ Its {@code mbPay} ("Pay now" / "Confirm Order") places the order or opens the payment gateway: it is only
 * ever checked for visibility, never tapped.
 */
public class PaymentDetailsScreen extends BaseScreen {

	/** "Change" address link near the top; only this layout has it. */
	static final By LANDMARK = id("tvChangeAddress");
	/** Pay now / Confirm Order. Visibility check only. */
	private static final By PAY_NOW_DO_NOT_TAP = id("mbPay");
	private static final By EDIT_ITEMS = id("tvEditItems");
	private static final By BILL_HEADER = id("billHeaderRow");

	public PaymentDetailsScreen waitLoaded() {
		visible(LANDMARK);
		return this;
	}

	public boolean hasChangeAddress() {
		return isShown(LANDMARK, Duration.ofSeconds(5));
	}

	public boolean hasPayButton() {
		return isShown(PAY_NOW_DO_NOT_TAP, Duration.ofSeconds(10));
	}

	public boolean hasEditItems() {
		return isShown(EDIT_ITEMS, Duration.ofSeconds(3)) || scrollToId("tvEditItems").isDisplayed();
	}

	/** The bill sits below the item list, so it may need a scroll. */
	public boolean hasBillHeader() {
		return isShown(BILL_HEADER, Duration.ofSeconds(3)) || scrollToId("billHeaderRow").isDisplayed();
	}

	/** "Edit items" opens the cart again. */
	public CartScreen editItems() {
		scrollToId("tvEditItems").click();
		return new CartScreen().waitLoaded();
	}
}
