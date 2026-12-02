package com.navo.qa.screens;

import java.time.Duration;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;

import com.navo.qa.core.BaseScreen;

/**
 * Coupon success dialog ({@code CouponSuccessDialogFragment}, {@code dialog_coupon_success}), shown after an apply
 * from the cart strip or the coupon page. It closes itself after 2.6 s, so it is only watched, never tapped: a tap
 * on "dismiss" could race the auto-dismiss.
 */
public class CouponSuccessDialog extends BaseScreen {

	/** "'CODE' applied". */
	private static final By CODE = id("tvSuccessCode");

	/** Waits for the dialog, reads its text and waits until it has closed itself. */
	public String waitShownThenClosed() {
		// Read inside the wait: the dialog may close between a visibility check and a later getText.
		String shown = waitFor(Duration.ofSeconds(30)).until(d -> d.findElements(CODE).stream()
				.filter(WebElement::isDisplayed).map(WebElement::getText).findFirst().orElse(null));
		waitGone(CODE);
		return shown;
	}
}
