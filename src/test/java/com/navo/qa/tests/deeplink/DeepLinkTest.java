package com.navo.qa.tests.deeplink;

import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.time.Duration;

import org.testng.annotations.Test;

import com.navo.qa.core.AppControl;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.reporting.KnownBug;
import com.navo.qa.screens.CartScreen;
import com.navo.qa.screens.HomeScreen;
import com.navo.qa.screens.ProfileScreen;
import com.navo.qa.screens.ReferScreen;
import com.navo.qa.screens.SettingsScreen;
import com.navo.qa.screens.WalletScreen;
import com.navo.qa.tests.BaseTest;

/**
 * Real FCM pushes open {@code MainActivity} (not exported), so they cannot be injected from outside; a push's
 * {@code metaData.link} is opened as the equivalent app deep link instead.
 */
public class DeepLinkTest extends BaseTest {

	private static final String UNKNOWN_LINK = "https://bizup.app/nope-unknown-path";

	/** Read only: never taps Refer's Send ({@code refer_btn_send}) or contacts button. */
	@Test(groups = "regression", description = "ENG-03: push links (refer-earn, wallet) open their target screens")
	public void pushLinksOpenTargetScreens() {
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded();

		AppControl.openDeepLink("https://bizup.app/refer-earn");
		ReferScreen refer = new ReferScreen().waitLoaded();
		assertTrue(refer.isLoaded(Duration.ofSeconds(5)), "Refer & earn shows its invite input");
		refer.hideKeyboard();
		refer.back();
		assertTrue(home.isLoaded(Duration.ofSeconds(10)), "Back on Home from Refer & earn");

		AppControl.openDeepLink("https://bizup.app/wallet");
		WalletScreen wallet = new WalletScreen().waitLoaded();
		assertTrue(wallet.isLoaded(Duration.ofSeconds(5)), "Wallet shows its balance");
	}

	/** {@code /my-profile} opens Profile ({@code MainActivity.kt:463-468}). */
	@Test(groups = "regression", description = "ENG-03: push link my-profile opens Profile")
	public void profileLinkOpensProfile() {
		LoginFlow.ensureLoggedIn().waitLoaded();

		AppControl.openDeepLink("https://bizup.app/my-profile");
		ProfileScreen profile = new ProfileScreen().waitLoaded().waitContent();
		assertFalse(profile.fieldText(ProfileScreen.Field.MOBILE).isBlank(), "Profile shows the mobile number");
	}

	/**
	 * {@code MainActivity} routes only bizup.app links and rewrites navofashion.in to it first (MainActivity.kt:434);
	 * without the rewrite this link would leave Home showing. The manifest accepts both hosts.
	 */
	@Test(groups = "regression", description = "ENG-03: a navofashion.in link opens the same screen as its bizup.app link")
	public void navofashionLinkOpensSameScreen() {
		LoginFlow.ensureLoggedIn().waitLoaded();

		AppControl.openDeepLink("https://navofashion.in/wallet");
		WalletScreen wallet = new WalletScreen().waitLoaded();
		assertTrue(wallet.isLoaded(Duration.ofSeconds(5)), "Wallet opened from the navofashion.in link");
	}

	/** {@code /my-profile/settings} opens Settings, not Profile ({@code MainActivity.kt:456-459}). */
	@Test(groups = "regression", description = "SET-01: the my-profile/settings link opens Settings")
	public void settingsLinkOpensSettings() {
		LoginFlow.ensureLoggedIn().waitLoaded();

		AppControl.openDeepLink("https://bizup.app/my-profile/settings");
		SettingsScreen settings = new SettingsScreen().waitLoaded();
		assertTrue(settings.isLoaded(Duration.ofSeconds(5)), "Settings shows its Logout button");
	}

	/** {@code /cart} opens the account's cart ({@code MainActivity.kt:500-514}), whatever it holds. Read only. */
	@Test(groups = "regression", description = "CART-01: the cart link opens the cart when the app was closed")
	public void cartLinkOpensCart() {
		LoginFlow.ensureLoggedIn().waitLoaded();
		AppControl.terminate();

		AppControl.openDeepLink("https://bizup.app/cart");
		assertTrue(new CartScreen().opensWithOrWithoutItems(), "Cart opened by the link shows an item or its empty state");
	}

	/**
	 * App bug #16: a cart link that arrives while the app is still starting leaves the cart on its loading placeholder for
	 * ever, with no error. On device 2026-12-15 the same link worked with the app closed (5 of 5) and 25 s after launch
	 * (2 of 2), and hung 6 s after launch (2 of 2). The cause in the app is not known. Can pass when Home starts slowly.
	 */
	@Test(groups = "regression", description = "CART-01: a cart link that arrives while the app is starting opens the cart")
	public void cartLinkDuringAppStartOpensCart() {
		LoginFlow.ensureLoggedIn();
		AppControl.restart();
		LoginFlow.ensureLoggedIn().waitLoaded();

		AppControl.openDeepLink("https://bizup.app/cart");
		CartScreen cart = new CartScreen();
		boolean opened = cart.opensWithOrWithoutItems();
		KnownBug.check(16, "a cart link during app start never finishes loading", !opened && cart.isStillLoading(),
				() -> assertTrue(opened, "Cart opened by the link shows an item or its empty state"));
	}

	/**
	 * ENG-03: a bizup.app link whose path the app does not route is handed to the website in a Custom Tab
	 * ({@code MainActivity.navigateIntentData} falls through to {@code openCustomTab}, MainActivity.kt ~963; seen on
	 * device 2026-12-14: a Chrome tab on bizup.app with the site's 404, sometimes left under Home). Whatever ends up
	 * on top, the app must keep running and at most two Backs must land on Home. Checked from a cold start (app
	 * stopped) and with the app open.
	 */
	@Test(groups = "regression", description = "ENG-03: an unknown deep-link path does not crash; Back returns to Home")
	public void unknownPathKeepsAppRunningAndBackReturnsHome() {
		LoginFlow.ensureLoggedIn().waitLoaded();

		AppControl.terminate();
		AppControl.openDeepLink(UNKNOWN_LINK);
		assertTrue(backToHome(), "Home reached after an unknown link from a cold start");
		assertTrue(AppControl.isInForeground(), "App in the foreground after an unknown link (cold start)");

		AppControl.openDeepLink(UNKNOWN_LINK);
		assertTrue(backToHome(), "Home reached after an unknown link with the app open");
		assertTrue(AppControl.isInForeground(), "App in the foreground after an unknown link (app open)");
	}

	/** Home within 20 s, pressing Back (to close a browser tab) up to twice; false if the app never shows Home. */
	private static boolean backToHome() {
		HomeScreen home = new HomeScreen();
		for (int backs = 0; backs <= 2; backs++) {
			if (home.isLoaded(Duration.ofSeconds(20))) {
				return true;
			}
			AppControl.back();
		}
		return false;
	}

	/**
	 * ENG-03: {@code /order-details} without order ids must not crash the app. App bug #15: MainActivity
	 * (~734-752) opens order detail with an empty list and OrderDetailFragment.onViewCreated reads its first element
	 * (OrderDetailFragment.kt:146, ArrayIndexOutOfBoundsException; seen on device 2026-12-14). The next test's
	 * set-up restarts the app.
	 */
	@Test(groups = "regression", description = "ENG-03: an order-details link without an order id does not crash")
	public void orderDetailsLinkWithoutIdDoesNotCrash() {
		LoginFlow.ensureLoggedIn().waitLoaded();
		AppControl.openDeepLink("https://bizup.app/order-details");
		boolean left = AppControl.leavesForegroundWithin(Duration.ofSeconds(10));
		// After the crash Android refused the next launch (am start exit 255) for a while; a force-stop clears it.
		AppControl.terminate();
		KnownBug.check(15, "order-details link without an order id crashes the app", left,
				() -> assertTrue(!left, "App still in the foreground after the order-details link without ids"));
	}
}
