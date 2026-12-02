package com.navo.qa.tests.product;

import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotEquals;
import static org.testng.Assert.assertTrue;

import java.time.Duration;

import org.testng.SkipException;
import org.testng.annotations.Test;

import com.navo.qa.flows.CartFlow;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.CouponPageScreen;
import com.navo.qa.screens.ProductScreen;
import com.navo.qa.tests.BaseTest;

/**
 * Product page browsing: images, similar products, share and the coupon strip. Nothing is shared and no coupon is
 * applied; only PDP-06 may add a product to the cart (its coupon lookup needs one).
 */
public class ProductTest extends BaseTest {

	@Test(groups = "regression", description = "PDP-03: a carousel image opens the full-screen viewer; Back returns to the product")
	public void imageOpensFullScreen() {
		ProductScreen product = LoginFlow.ensureLoggedIn().waitLoaded().openFirstProduct();

		product.openImageFullScreen();
		assertTrue(product.isFullScreenImageShown(Duration.ofSeconds(5)), "Full-screen image viewer shown");

		product.closeFullScreen();
		assertTrue(product.isLoaded(Duration.ofSeconds(10)), "Back on the product page");
		assertFalse(product.isFullScreenImageShown(Duration.ofSeconds(1)), "Viewer closed");
	}

	/**
	 * "View similar" ({@code mbViewSimilar}) shows only for out-of-stock products, and its sheet's items navigate only
	 * from the cart, so the sheet is checked when shown and the new product is opened from the similar products listed
	 * under the product.
	 */
	@Test(groups = "regression", description = "PDP-04: a similar product opens its own product page")
	public void similarProductsOpenAnotherProduct() {
		ProductScreen product = LoginFlow.ensureLoggedIn().waitLoaded().openFirstProduct();
		String first = product.title();

		if (product.hasViewSimilar()) {
			assertTrue(product.similarSheetListsItems(), "View similar sheet lists items");
		}
		String second = product.openSimilarProduct(first);
		assertNotEquals(second, first, "Similar product page shows another product");
		assertTrue(product.isLoaded(Duration.ofSeconds(5)), "Product page shown for the similar product");
	}

	/** Back is the only input given to the chooser: no share target is ever tapped. */
	@Test(groups = "regression", description = "PDP-05: share opens Android's share chooser; Back returns to the product")
	public void shareOpensChooserAndCloses() {
		ProductScreen product = LoginFlow.ensureLoggedIn().waitLoaded().openFirstProduct();

		String foreground = product.openShareChooser();
		assertTrue(ProductScreen.SHARE_CHOOSER_PACKAGES.contains(foreground),
				"Share chooser in front, got package '" + foreground + "' (expected one of "
						+ ProductScreen.SHARE_CHOOSER_PACKAGES + ")");

		product.closeShareChooser();
		assertTrue(product.isLoaded(Duration.ofSeconds(5)), "Back on the product page after dismissing the chooser");
	}

	/**
	 * The strip needs RC {@code pdp_coupons} and a best coupon for the account's cart (no cart, no lookup), so the
	 * cart is filled first. From the product page the coupon page is read-only; nothing is applied.
	 */
	@Test(groups = "regression", description = "PDP-06: product coupon strip opens the coupon page listing coupons")
	public void couponStripOpensCouponPage() {
		ProductScreen product = CartFlow.homeWithCartItem().openFirstProduct();
		if (!product.hasCouponStrip()) {
			throw new SkipException("coupon strip hidden (RC pdp_coupons off or no best coupon for the cart)");
		}

		CouponPageScreen coupons = product.openCouponPage();
		assertTrue(coupons.listsCoupons(), "Coupon page lists at least one coupon");

		product = coupons.backToProduct();
		assertTrue(product.isLoaded(Duration.ofSeconds(10)), "Back on the product page");
	}
}
