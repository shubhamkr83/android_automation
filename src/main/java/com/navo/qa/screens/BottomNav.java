package com.navo.qa.screens;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

/**
 * Bottom navigation in {@code MainActivity}. Each tab's resource-id is its menu item id.
 *
 * <ul>
 *   <li>Collection and TV are hidden for users outside the "india" zone, so iterate {@link #visibleTabs()}.</li>
 *   <li>Orders opens {@code MyPaymentFragment} ("My Orders", {@code fragment_post_order}), not DealsFragment.</li>
 *   <li>TV ({@code VideoPageFragment}) is full screen and hides the bar; use {@link #ensureBarVisible()} after it.
 *       TV is declared last so {@link #visibleTabs()} returns it last.</li>
 * </ul>
 */
public class BottomNav extends BaseScreen {

	public enum Tab {
		HOME("homePageFragment", "rvHome"),
		COLLECTION("myCollectionFragment", "rvCollections"),
		// List or empty state, whichever the account has; layoutHelp is the static "Help" header block.
		ORDERS("dealsFragment", "postOrderRecyclerView", "clEmptystate", "layoutHelp"),
		TV("videoPageFragment", "view_pager_stories");

		final String menuId;
		final String[] landmarkIds;

		Tab(String menuId, String... landmarkIds) {
			this.menuId = menuId;
			this.landmarkIds = landmarkIds;
		}

		By button() {
			return id(menuId);
		}

		By[] landmarks() {
			return Arrays.stream(landmarkIds).map(BaseScreen::idOf).toArray(By[]::new);
		}

		/** Whether opening this tab hides the bottom bar. */
		public boolean hidesBar() {
			return this == TV;
		}
	}

	static final By BAR = id("bottom_navigation");

	public boolean isShown() {
		return isShown(BAR, Duration.ofSeconds(5));
	}

	public List<Tab> visibleTabs() {
		visible(BAR);
		return Arrays.stream(Tab.values()).filter(t -> isPresent(t.button())).collect(Collectors.toList());
	}

	/** Opens the tab and waits for its destination screen. */
	public void open(Tab tab) {
		// The in-app rating sheet (ENG-01) can cover the bar after launch and swallow the tap.
		new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1));
		tap(tab.button());
		if (!isOn(tab, Duration.ofSeconds(20))) {
			throw new IllegalStateException(tab + " screen did not open");
		}
	}

	/** Whether the bar marks {@code tab} as the current one. */
	public boolean isSelected(Tab tab) {
		return Boolean.parseBoolean(visible(tab.button()).getAttribute("selected"));
	}

	public boolean isOn(Tab tab) {
		return isOn(tab, Duration.ofSeconds(5));
	}

	private boolean isOn(Tab tab, Duration within) {
		return waitForAny(within, tab.landmarks()).isPresent();
	}

	/** Brings the bar back after a full-screen tab (TV) by going back, then waits for it. */
	public void ensureBarVisible() {
		if (!isShown(BAR, Duration.ofSeconds(2))) {
			back();
		}
		visible(BAR);
	}
}
