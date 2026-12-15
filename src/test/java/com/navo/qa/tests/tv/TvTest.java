package com.navo.qa.tests.tv;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import java.time.Duration;

import org.testng.SkipException;
import org.testng.annotations.Test;

import com.navo.qa.core.AppControl;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.BottomNav;
import com.navo.qa.screens.NavoLiveScreen;
import com.navo.qa.screens.BottomNav.Tab;
import com.navo.qa.screens.TvScreen;
import com.navo.qa.tests.BaseTest;

public class TvTest extends BaseTest {

	@Test(groups = { "smoke", "regression" }, description = "TV-01: swipe changes the video, a video product opens, Back restores the bottom bar")
	public void swipeAndOpenVideoProduct() {
		BottomNav nav = LoginFlow.ensureLoggedIn().bottomNav();
		assertTrue(nav.visibleTabs().contains(Tab.TV), "TV tab shown (needs an india-zone account)");
		nav.open(Tab.TV);

		TvScreen tv = new TvScreen().waitLoaded();
		assertTrue(tv.swipeToNextVideo(), "Swipe up shows another video");

		TvScreen.Destination opened = tv.openProduct();
		assertTrue(tv.showsDestination(opened), "Video product opened a " + opened + " that shows its landmark");

		tv.backFromProduct();
		assertTrue(tv.leave().isShown(), "Bottom bar back after leaving TV");
	}

	/** TV-01: the filter icon over the video opens the Filters sheet; its close icon returns to the video. */
	@Test(groups = "regression", description = "TV-01: the filter icon opens the Filters sheet, close returns to TV")
	public void filterIconOpensFilterSheet() {
		BottomNav nav = LoginFlow.ensureLoggedIn().bottomNav();
		if (!nav.visibleTabs().contains(Tab.TV)) {
			throw new SkipException("TV tab hidden for this account (needs an india-zone account)");
		}
		nav.open(Tab.TV);
		TvScreen tv = new TvScreen().waitLoaded();
		if (!tv.hasFiltersButton()) {
			throw new SkipException("No filter icon over the video (TV, mbProduct)");
		}
		assertTrue(tv.openFilters(), "Filter icon opened the Filters sheet with its list");
		assertTrue(tv.closeFilters(), "Closing the Filters sheet returned to the video");
	}

	/** Read only: never taps an event's Join (external live link) or Register (notification permission). */
	@Test(groups = "regression", description = "TV-03: the Navo Live deep link opens the events list, or its error state with Retry")
	public void navoLivePageLoads() {
		LoginFlow.ensureLoggedIn().waitLoaded();
		AppControl.openDeepLink("https://bizup.app/navo-live");

		NavoLiveScreen live = new NavoLiveScreen().waitLoaded();
		// Which one depends on the backend; either is a pass when it is complete.
		if (live.state() == NavoLiveScreen.State.LIST) {
			assertTrue(live.rowCount() > 0, "Navo Live list shows a row (event or empty-state card)");
		} else {
			assertTrue(live.hasRetry(), "Navo Live error state offers Retry");
		}
	}

	/**
	 * Pulling the list refetches the page ({@code NavoLiveFragment.kt:104}) and the spinner follows the request
	 * ({@code NavoLiveFragment.kt:134}); a failed refresh keeps the list ({@code NavoLiveViewModel.kt:138-140}). Whether
	 * the spinner was seen is only logged: a quick reply hides it before UiAutomator can look. What must hold is that
	 * no spinner is left turning and the list is still there.
	 */
	@Test(groups = "regression", description = "TV-03: after pull-to-refresh the Navo Live spinner stops and the list is still shown")
	public void navoLivePullToRefreshKeepsList() {
		LoginFlow.ensureLoggedIn().waitLoaded();
		AppControl.openDeepLink("https://bizup.app/navo-live");
		NavoLiveScreen live = new NavoLiveScreen().waitLoaded();
		if (live.state() != NavoLiveScreen.State.LIST) {
			throw new SkipException("Navo Live shows its error state, so there is no list to refresh");
		}

		boolean spinnerSeen = live.pullToRefresh();
		assertTrue(live.refreshStops(Duration.ofSeconds(30)), "Refresh spinner stopped (seen turning: " + spinnerSeen + ")");
		assertEquals(live.state(), NavoLiveScreen.State.LIST, "Navo Live still shows its list after the refresh");
		assertTrue(live.rowCount() > 0, "Navo Live list still has a row after the refresh");
	}
}
