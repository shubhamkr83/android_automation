package com.navo.qa.tests.home;

import static org.testng.Assert.assertTrue;

import java.util.List;

import org.testng.annotations.Test;

import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.BottomNav;
import com.navo.qa.screens.BottomNav.Tab;
import com.navo.qa.screens.HomeScreen;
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
}
