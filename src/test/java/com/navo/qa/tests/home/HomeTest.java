package com.navo.qa.tests.home;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.testng.SkipException;
import org.testng.annotations.Test;

import com.navo.qa.core.AppControl;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.reporting.KnownBug;
import com.navo.qa.screens.AddressFormDialog;
import com.navo.qa.screens.BottomNav;
import com.navo.qa.screens.BottomNav.Tab;
import com.navo.qa.screens.CollectionsScreen;
import com.navo.qa.screens.HomeScreen;
import com.navo.qa.screens.HomeScreen.Category;
import com.navo.qa.screens.ProductListingScreen;
import com.navo.qa.screens.ProductScreen;
import com.navo.qa.screens.ProfileScreen;
import com.navo.qa.screens.SearchScreen;
import com.navo.qa.screens.TvScreen;
import com.navo.qa.screens.WalletScreen;
import com.navo.qa.tests.BaseTest;

/**
 * Login happens inside each test (not in @BeforeMethod) so a broken login is reported as a failed test, not as
 * skipped configuration.
 */
public class HomeTest extends BaseTest {

	@Test(groups = { "smoke", "regression" }, description = "Home shows the header profile icon and bottom navigation")
	public void homeShowsProfileAndBottomNav() {
		HomeScreen home = LoginFlow.ensureLoggedIn();
		// Search is not asserted: the app hides it for non-india zones and one-day-delivery users.
		assertTrue(home.hasProfile(), "Profile icon on Home");
		assertTrue(home.bottomNav().isShown(), "Bottom navigation on Home");
		home.waitFeedLoaded();
		assertTrue(home.hasFeedItems(), "Home feed has at least one item");
	}

	@Test(groups = { "smoke", "regression" }, description = "Every visible bottom tab opens its screen, then Home again")
	public void everyVisibleBottomTabOpensItsScreen() {
		BottomNav nav = LoginFlow.ensureLoggedIn().bottomNav();
		List<Tab> tabs = nav.visibleTabs();
		// Collection and TV are zone-dependent; Home and Orders are always present.
		assertTrue(tabs.contains(Tab.HOME) && tabs.contains(Tab.ORDERS), "Home and Orders tabs present, got " + tabs);

		for (Tab tab : tabs) {
			nav.open(tab);
			assertTrue(nav.isOn(tab), tab + " screen shown");
			if (tab.hidesBar()) {
				nav.ensureBarVisible();
			}
		}
		nav.open(Tab.HOME);
		assertTrue(nav.isOn(Tab.HOME), "Back on Home");
	}

	@Test(groups = { "smoke", "regression" }, description = "HOME-02: category toggles switch the feed and persist across a restart")
	public void categoryChoicePersistsAcrossRestart() {
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded().waitFeedLoaded();
		try {
			home.selectCategory(Category.KURTI);
			assertEquals(home.selectedCategory(), Optional.of(Category.KURTI), "Kurti selected");
			home.waitFeedLoaded();
			assertTrue(home.hasFeedItems(), "Feed shown for Kurti");

			home.selectCategory(Category.READYMADE);
			assertEquals(home.selectedCategory(), Optional.of(Category.READYMADE), "ReadyMade selected");
			home.waitFeedLoaded();
			assertTrue(home.hasFeedItems(), "Feed shown for ReadyMade");

			AppControl.restart();
			home = LoginFlow.ensureLoggedIn().waitLoaded();
			home.waitCategorySelected(Category.READYMADE, Duration.ofSeconds(15)); // ReadyMade must survive the restart
		} catch (Throwable primary) {
			restoreSaree(home, primary);
			throw primary;
		}
		restoreSaree(home, null);
		assertEquals(home.selectedCategory(), Optional.of(Category.SAREE), "Saree restored");
	}

	/**
	 * Home saves the choice ({@code HomePageFragmentListeners.kt}: {@code userPreferences.suitableFor}); Collections
	 * ({@code MyCollectionFragment.kt:70}) and TV ({@code VideoPageFragment.kt:224}) read it each time their tab opens.
	 * Restores the original choice on Home at the end.
	 */
	@Test(groups = { "regression" }, description = "HOME-02: the category chosen on Home is preselected on Collections and TV")
	public void categoryChoiceCarriesToCollectionsAndTv() {
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded().waitFeedLoaded();
		BottomNav nav = home.bottomNav();
		List<Tab> tabs = nav.visibleTabs();
		if (!tabs.contains(Tab.COLLECTION) || !tabs.contains(Tab.TV)) {
			throw new SkipException("Collection or TV tab hidden (needs an india-zone account), tabs: " + tabs);
		}
		Category original = home.selectedCategory()
				.orElseThrow(() -> new IllegalStateException("No category looks selected on Home"));
		Category chosen = original == Category.KURTI ? Category.READYMADE : Category.KURTI;
		Throwable primary = null;
		try {
			home.selectCategory(chosen);

			nav.open(Tab.COLLECTION);
			assertEquals(new CollectionsScreen().waitLoaded().categoryToggles().selected(), Optional.of(chosen),
					"Collections preselects the Home choice");

			nav.open(Tab.TV);
			TvScreen tv = new TvScreen().waitLoaded();
			assertEquals(tv.categoryToggles().selected(), Optional.of(chosen), "TV preselects the Home choice");
			tv.leave();
		} catch (Throwable t) {
			primary = t;
			throw t;
		} finally {
			restoreCategory(original, primary);
		}
	}

	/** Back to Home (from any tab, TV included) and selects {@code original}; failures attach to {@code primary}. */
	private static void restoreCategory(Category original, Throwable primary) {
		try {
			BottomNav nav = new BottomNav();
			nav.ensureBarVisible();
			nav.open(Tab.HOME);
			new HomeScreen().waitLoaded().selectCategory(original);
		} catch (RuntimeException restoreFailure) {
			if (primary == null) {
				throw restoreFailure;
			}
			primary.addSuppressed(restoreFailure);
		}
	}

	/** Never taps Save ({@code btnSaveContinue}); the form is closed without saving. */
	@Test(groups = { "regression" }, description = "HOME-07: the header name opens the address form; closing it returns Home unchanged")
	public void headerNameOpensAddressForm() {
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded();
		String name = home.headerName();

		AddressFormDialog form = home.openAddressForm();
		assertTrue(form.isOpen(), "Address form open after tapping the header name");

		home = form.closeToHome();
		assertFalse(form.isOpen(), "Address form closed");
		assertEquals(home.headerName(), name, "Header name unchanged after closing without saving");
	}

	/**
	 * The choice is saved on the device and shared with Collections and TV: leave the default for other tests. Only
	 * when Home is up; a failure here is attached to {@code primary} instead of replacing it.
	 */
	private static void restoreSaree(HomeScreen home, Throwable primary) {
		try {
			if (home.isLoaded(Duration.ofSeconds(5))) {
				home.selectCategory(Category.SAREE);
			}
		} catch (RuntimeException restoreFailure) {
			if (primary == null) {
				throw restoreFailure;
			}
			primary.addSuppressed(restoreFailure);
		}
	}

	@Test(groups = { "smoke", "regression" }, description = "HOME-03: a product card in the feed opens the product page; Back returns Home")
	public void feedProductOpensProductPage() {
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded();
		ProductScreen product = home.openFirstProduct(); // waits for the feed first
		assertTrue(product.hasBuyBar(), "Product page bottom bar (Add / cart / out of stock)");

		product.back();
		assertTrue(home.isLoaded(Duration.ofSeconds(10)), "Back on Home");
		assertTrue(home.hasFeedItems(), "Home feed intact");
	}


	/** The chat icon is not covered: it shows only with Remote Config {@code bot_allowed}, off for the test account. */
	@Test(groups = { "regression" }, description = "HOME-07: header search, profile and wallet open their screens; Back returns Home")
	public void headerActionsOpenTheirScreens() {
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded();
		assertTrue(home.hasSearch(), "Search icon on Home (needs an india-zone, non one-day-delivery account)");
		SearchScreen search = home.openSearch();
		search.hideKeyboard();
		search.back();
		assertTrue(home.isLoaded(Duration.ofSeconds(10)), "Back on Home from search");

		ProfileScreen profile = home.openProfile();
		assertTrue(!profile.waitContent().title().isBlank(), "Profile content shows under its title");
		profile.back();
		assertTrue(home.isLoaded(Duration.ofSeconds(10)), "Back on Home from Profile");

		// Optional: the NCash pill shows only when the account's wallet total is above zero.
		if (home.hasWalletPill()) {
			WalletScreen wallet = home.openWallet();
			assertTrue(wallet.isLoaded(Duration.ofSeconds(5)), "Wallet shows its balance");
			wallet.back();
			assertTrue(home.isLoaded(Duration.ofSeconds(10)), "Back on Home from the wallet");
		}
	}

	@Test(groups = { "regression" }, description = "HOME-04: a Home rail item (top strip or featured collection) opens its listing")
	public void railItemOpensListing() {
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded();
		ProductListingScreen listing = home.openRailCollection(); // waits for the feed first
		assertTrue(listing.hasContent(), "Listing shows products or its empty state");
	}

	/**
	 * Only the outside-hours path: inside expert hours (Mon-Sat 10:00-18:59 device time) the tap joins a real live
	 * call, so the test skips there and {@link HomeScreen#tapLiveOutsideHoursShowsAlert()} refuses the tap as well.
	 */
	@Test(groups = { "regression" }, description = "HOME-09: Live button outside expert hours shows the not-available bubble")
	public void liveButtonOutsideHoursShowsAlert() {
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded().waitFeedLoaded();
		if (!home.hasLiveButton()) {
			throw new SkipException("Live button is hidden for this account (home_page_fragment/btnChat: Remote Config "
					+ "home_live_option off, repeat buyer, or VC popup not seen)");
		}
		LocalDateTime now = home.deviceTime();
		if (HomeScreen.withinLiveHours(now)) {
			throw new SkipException("inside live hours: tapping would join a real call (device time " + now + ")");
		}
		assertTrue(home.tapLiveOutsideHoursShowsAlert(), "'Video call not available now' bubble (tvLiveAlert) after tapping Live");
		assertTrue(home.isLoaded(Duration.ofSeconds(5)), "Still on Home after tapping Live outside hours");
	}

	/**
	 * Re-tapping Home re-launches it single-top and re-tapping another tab navigates to it again
	 * ({@code MainActivity.kt:1549-1640}, no reselect listener). TV hides the bar, so it cannot be re-tapped. The way
	 * back here is the Home tab, not Back: each re-tap adds another copy of the tab to the back stack.
	 */
	@Test(groups = { "regression" }, description = "NAV-01: re-tapping the selected bottom tab stays on it")
	public void retappingSelectedTabStaysOnIt() {
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded().waitFeedLoaded();
		BottomNav nav = home.bottomNav();
		for (Tab tab : nav.visibleTabs()) {
			if (tab.hidesBar()) {
				continue;
			}
			nav.open(tab);
			nav.open(tab);
			assertTrue(nav.isSelected(tab), tab + " still selected after re-tapping it");
			assertTrue(nav.isOn(tab), tab + " screen still shown after re-tapping it");
		}
		nav.open(Tab.HOME);
		assertTrue(home.hasFeedItems(), "Home feed shown after the re-taps");
	}

	/**
	 * App bug #17: re-tapping a tab other than Home navigates to it again without single-top, so the back stack holds it
	 * twice and the first Back shows the same tab again (seen on device 2026-12-15 with Orders).
	 */
	@Test(groups = { "regression" }, description = "NAV-01: after re-tapping Orders, one Back returns to Home")
	public void oneBackAfterRetappingTabReturnsHome() {
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded().waitFeedLoaded();
		BottomNav nav = home.bottomNav();
		nav.open(Tab.ORDERS);
		nav.open(Tab.ORDERS);
		nav.back();
		boolean onHome = home.isLoaded(Duration.ofSeconds(10));
		KnownBug.check(17, "a re-tapped tab needs one more Back to leave", !onHome && nav.isOn(Tab.ORDERS),
				() -> assertTrue(onHome, "Back on Home after one Back from a re-tapped Orders tab"));
	}

	/**
	 * Back off Home pops the tab ({@code MainActivity.kt:1668-1710}). Back is never pressed on Home itself: a second
	 * press within 2 s closes the app.
	 */
	@Test(groups = { "regression" }, description = "NAV-01: system Back from a non-Home tab returns to Home")
	public void backFromOtherTabsReturnsHome() {
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded().waitFeedLoaded();
		BottomNav nav = home.bottomNav();
		for (Tab tab : nav.visibleTabs()) {
			if (tab == Tab.HOME) {
				continue;
			}
			nav.open(tab);
			nav.back();
			home.waitLoadedAcceptingPrompts(Duration.ofSeconds(20)); // fails if Back did not lead Home
			assertTrue(nav.isSelected(Tab.HOME), "Home tab selected after Back from " + tab);
		}
	}

	/**
	 * Each toggle acts only when another one is selected ({@code HomePageFragmentListeners.kt:342-409}). The feed is
	 * scrolled first, because a reload would also send it back to its top.
	 */
	@Test(groups = { "regression" }, description = "HOME-02: tapping the selected category toggle does not reload the feed")
	public void tappingSelectedCategoryDoesNotReload() {
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded();
		List<String> products = home.scrollToProducts(4);
		assertFalse(products.isEmpty(), "Product cards on screen before tapping the toggle");
		Category selected = home.selectedCategory()
				.orElseThrow(() -> new IllegalStateException("No category looks selected on Home"));

		assertFalse(home.tapCategoryReloadsFeed(selected, products, Duration.ofSeconds(5)),
				"Feed reloaded after tapping the already selected " + selected);
		assertEquals(home.selectedCategory(), Optional.of(selected), "Selected category unchanged");
	}

	/** The feed's adapter outlives its view while a product is open ({@code HomePageFragmentObservers.kt:443-521}). */
	@Test(groups = { "regression" }, description = "HOME-03: Back from a product keeps a deep Home scroll position")
	public void backFromProductKeepsDeepScroll() {
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded();
		List<String> products = home.scrollToProducts(6);

		ProductScreen product = home.openFirstProduct();
		product.back();

		assertTrue(home.isLoaded(Duration.ofSeconds(10)), "Back on Home");
		assertTrue(home.showsProducts(products, Duration.ofSeconds(10)),
				"Home shows the products it was scrolled to before: " + products);
	}

	/** {@code ivFullImage} opens {@code NewCollectionFragment} ({@code HomePageFragmentObservers.kt:413-428}). */
	@Test(groups = { "regression" }, description = "HOME-04: a featured collection cover opens its collection")
	public void featuredCoverOpensCollection() {
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded();
		ProductListingScreen collection = home.openFeaturedCollection()
				.orElseThrow(() -> new SkipException("No featured collection cover in the Home feed (server data)"));
		assertTrue(collection.hasContent(), "Collection shows products or its empty state");
	}

	/**
	 * The item's server type picks {@code NewProductFragment} or {@code NewCollectionFragment}
	 * ({@code HomePageFragmentObservers.kt:522-538}); both show the same product listing.
	 */
	@Test(groups = { "regression" }, description = "HOME-04: a top strip item opens a product listing")
	public void topStripItemOpensProductListing() {
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded();
		if (!home.hasTopStrip()) {
			throw new SkipException("Top strip not shown on Home (server data)");
		}
		assertTrue(home.openFirstTopStripItem().hasProducts(), "Product listing shows product cards");
	}
}
