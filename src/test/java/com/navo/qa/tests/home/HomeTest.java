package com.navo.qa.tests.home;

import static org.testng.Assert.assertTrue;

import java.util.List;

import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.BottomNav;
import com.navo.qa.screens.BottomNav.Tab;
import com.navo.qa.screens.HomeScreen;
import com.navo.qa.tests.BaseTest;

public class HomeTest extends BaseTest {

	private HomeScreen home;

	/** Runs after BaseTest's app restart; logs in only when needed. */
	@BeforeMethod(alwaysRun = true)
	public void loggedIn() {
		home = LoginFlow.ensureLoggedIn();
	}

	@Test(groups = { "smoke", "regression" }, description = "Home header shows search and profile")
	public void headerShowsSearchAndProfile() {
		assertTrue(home.hasSearch(), "Search icon on Home");
		assertTrue(home.hasProfile(), "Profile icon on Home");
	}

	@Test(groups = { "smoke", "regression" }, description = "Every visible bottom tab opens its screen, then Home again")
	public void everyVisibleBottomTabOpensItsScreen() {
		BottomNav nav = home.bottomNav();
		List<Tab> tabs = nav.visibleTabs();
		// Collection and TV are zone-dependent; Home and Orders are always present.
		assertTrue(tabs.contains(Tab.HOME) && tabs.contains(Tab.ORDERS), "Home and Orders tabs present, got " + tabs);

		for (Tab tab : tabs) {
			nav.open(tab);
			assertTrue(nav.isOn(tab), tab + " screen shown");
		}
		nav.open(Tab.HOME);
		assertTrue(nav.isOn(Tab.HOME), "Back on Home");
	}
}
