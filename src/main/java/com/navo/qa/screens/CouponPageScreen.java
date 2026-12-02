package com.navo.qa.screens;

import java.time.Duration;

import org.openqa.selenium.By;

import com.navo.qa.config.Config;
import com.navo.qa.core.BaseScreen;

/**
 * Coupon page ({@code CouponPageFragment}, {@code fragment_coupon_page}): eligible coupons, best saving first. Reached
 * from the cart strip's "View all coupons", only when more than one coupon is eligible. After a successful apply it
 * shows the success dialog and then returns to the cart by itself.
 */
public class CouponPageScreen extends BaseScreen {

	private static final String PKG = Config.get().appPackage();

	private static final By LANDMARK = id("tvCouponPageTitle");
	/** An APPLY pill ({@code tvCouponAction} of {@code item_coupon_card}); ineligible cards have none. */
	private static final By APPLY = By.xpath("//*[@resource-id='" + PKG + ":id/rvCoupons']//*[@resource-id='" + PKG
			+ ":id/tvCouponAction' and @text='APPLY']");
	private static final By EMPTY = id("tvCouponEmpty");
	/** A coupon card ({@code item_coupon_card}) in the list. */
	private static final By COUPON_CARD = descendant("rvCoupons", "clCouponCardRoot");

	public CouponPageScreen waitLoaded() {
		visible(LANDMARK);
		return this;
	}

	/** System back to the product page this page was opened from. */
	public ProductScreen backToProduct() {
		super.back();
		return new ProductScreen().waitLoaded();
	}

	/** True when the page lists at least one coupon card within 20 s. */
	public boolean listsCoupons() {
		return isShown(COUPON_CARD, Duration.ofSeconds(20));
	}

	/**
	 * Applies the first (best) eligible coupon, waits for the success dialog to show and close, and returns its text
	 * ("'CODE' applied"). The page then pops back to the cart. Fails when the page offers nothing to apply.
	 */
	public String applyFirst() {
		SystemDialogs dialogs = new SystemDialogs();
		for (int i = 0; i < 3; i++) {
			By seen = waitForAny(Duration.ofSeconds(20), APPLY, EMPTY, SystemDialogs.RATING_NOT_NOW).orElse(EMPTY);
			if (seen == SystemDialogs.RATING_NOT_NOW) {
				dialogs.dismissRatingIfShown(Duration.ofSeconds(1));
				continue;
			}
			if (seen == EMPTY) {
				throw new IllegalStateException("no applicable coupon for test account");
			}
			tap(APPLY);
			return new CouponSuccessDialog().waitShownThenClosed();
		}
		throw new IllegalStateException("Rating sheet kept covering the coupon page");
	}
}
