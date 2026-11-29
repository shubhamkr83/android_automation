package com.navo.qa.screens;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

/**
 * Bottom navigation in {@code MainActivity}. Each tab's resource-id is its menu item id. Collection and TV are
 * hidden for users outside the "india" zone, so tests should iterate {@link #visibleTabs()}.
 */
public class BottomNav extends BaseScreen {

	public enum Tab {
		HOME("homePageFragment", "rvHome"),
		COLLECTION("myCollectionFragment", "rvCollections"),
		TV("videoPageFragment", "view_pager_stories"),
		ORDERS("dealsFragment", "tbDeals");

		final String menuId;
		final String landmarkId;

		Tab(String menuId, String landmarkId) {
			this.menuId = menuId;
			this.landmarkId = landmarkId;
		}

		By button() {
			return id(menuId);
		}

		By landmark() {
			return id(landmarkId);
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

	/** Opens the tab and waits for its destination screen's landmark. */
	public void open(Tab tab) {
		tap(tab.button());
		visible(tab.landmark());
	}

	/** Whether the tab's destination screen is currently showing. */
	public boolean isOn(Tab tab) {
		return isShown(tab.landmark(), Duration.ofSeconds(5));
	}
}
