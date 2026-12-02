package com.navo.qa.tests.tv;

import static org.testng.Assert.assertTrue;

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
}
