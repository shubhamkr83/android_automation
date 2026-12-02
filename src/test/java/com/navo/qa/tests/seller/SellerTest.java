package com.navo.qa.tests.seller;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotEquals;
import static org.testng.Assert.assertTrue;

import org.testng.annotations.Test;

import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.CartScreen;
import com.navo.qa.screens.SellerScreen;
import com.navo.qa.tests.BaseTest;

/**
 * Seller profile flows. Quarantined (excluded from smoke and regression): on this build the seller profile opens
 * only from a Home banner of type SELLER_PAGE (server data), there is no {@code /seller} deep link, and the saved /
 * search seller lists are unreachable. Move back to {@code regression} once a test banner or deep link exists.
 */
public class SellerTest extends BaseTest {

	@Test(groups = "quarantine", description = "SELL-01: the seller profile's Videos, Catalog and About tabs load")
	public void sellerTabsLoad() {
		LoginFlow.ensureLoggedIn().waitLoaded();
		SellerScreen seller = SellerScreen.open().waitLoaded();
		for (SellerScreen.Tab tab : SellerScreen.Tab.values()) {
			assertFalse(seller.openTab(tab).isEmpty(), tab + " tab shown");
		}
	}

	@Test(groups = "quarantine", description = "SELL-02: save / follow a seller toggles its state; tapping again restores it")
	public void followThenUnfollowRestoresState() {
		LoginFlow.ensureLoggedIn().waitLoaded();
		SellerScreen seller = SellerScreen.open().waitLoaded();
		String original = seller.saveState();
		try {
			String toggled = seller.toggleSave(original);
			assertNotEquals(toggled, original, "Save state toggles");
			assertEquals(seller.toggleSave(toggled), original, "Second tap restores the original save state");
		} catch (AssertionError | RuntimeException primary) {
			// Restore the seller's original state; a restore failure is attached, never hides the primary failure.
			try {
				if (!seller.saveState().equals(original)) {
					seller.toggleSave(seller.saveState());
				}
			} catch (RuntimeException restore) {
				primary.addSuppressed(restore);
			}
			throw primary;
		}
	}

	@Test(groups = "quarantine", description = "SELL-03: ordering from a seller page opens the cart (Pay never tapped)")
	public void sellerOrderOpensCart() {
		LoginFlow.ensureLoggedIn().waitLoaded();
		CartScreen cart = SellerScreen.open().waitLoaded().openCart();
		assertTrue(cart.hasPlaceOrder(), "Cart opened from the seller page");
	}
}
