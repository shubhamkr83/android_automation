package com.navo.qa.tests.home;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import org.testng.annotations.Test;

import com.navo.qa.core.AppControl;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.BottomNav;
import com.navo.qa.screens.BottomNav.Tab;
import com.navo.qa.screens.HomeScreen;
import com.navo.qa.screens.HomeScreen.Category;
import com.navo.qa.screens.ProductScreen;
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
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded();
		try {
			home.selectCategory(Category.KURTI);
			assertEquals(home.selectedCategory(), Optional.of(Category.KURTI), "Kurti selected");
			assertTrue(home.hasFeedItems(), "Feed shown for Kurti");

			home.selectCategory(Category.READYMADE);
			assertEquals(home.selectedCategory(), Optional.of(Category.READYMADE), "ReadyMade selected");
			assertTrue(home.hasFeedItems(), "Feed shown for ReadyMade");

			AppControl.restart();
			home = LoginFlow.ensureLoggedIn().waitLoaded();
			assertEquals(home.selectedCategory(), Optional.of(Category.READYMADE), "ReadyMade still selected after restart");
		} finally {
			// The choice is saved on the device and shared with Collections and TV: leave the default for other tests.
			home.selectCategory(Category.SAREE);
		}
		assertEquals(home.selectedCategory(), Optional.of(Category.SAREE), "Saree restored");
	}

	@Test(groups = { "smoke", "regression" }, description = "HOME-03: a product card in the feed opens the product page; Back returns Home")
	public void feedProductOpensProductPage() {
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded();
		ProductScreen product = home.openFirstProduct();
		assertTrue(product.hasBuyBar(), "Product page bottom bar (Add / cart / out of stock)");

		product.back();
		assertTrue(home.isLoaded(Duration.ofSeconds(10)), "Back on Home");
		assertTrue(home.hasFeedItems(), "Home feed intact");
	}
}
