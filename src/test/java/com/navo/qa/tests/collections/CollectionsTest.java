package com.navo.qa.tests.collections;

import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.util.List;

import org.testng.annotations.Test;

import com.navo.qa.config.Config;
import com.navo.qa.core.AppControl;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.BottomNav;
import com.navo.qa.screens.BottomNav.Tab;
import com.navo.qa.screens.CollectionsScreen;
import com.navo.qa.screens.OccasionScreen;
import com.navo.qa.screens.ProductListingScreen;
import com.navo.qa.screens.ProductScreen;
import com.navo.qa.tests.BaseTest;

public class CollectionsTest extends BaseTest {

	@Test(groups = { "smoke", "regression" }, description = "COLL-01: Collections grid loads, Kurti reloads it, a tile opens its listing")
	public void collectionTileOpensListing() {
		BottomNav nav = LoginFlow.ensureLoggedIn().bottomNav();
		assertTrue(nav.visibleTabs().contains(Tab.COLLECTION), "Collection tab shown (needs an india-zone account)");
		nav.open(Tab.COLLECTION);

		CollectionsScreen collections = new CollectionsScreen().waitLoaded();
		assertTrue(collections.hasTiles(), "Collection tiles shown");

		collections.selectKurti();
		assertTrue(collections.hasTiles(), "Collection tiles shown after Kurti");

		ProductListingScreen listing = collections.openFirstTile();
		assertTrue(listing.hasContent(), "Collection listing shows products or its empty state");
	}

	@Test(groups = { "regression" }, description = "COLL-02: listing sort reorders it, a product opens, a filter applies")
	public void listingSortFilterAndOpenProduct() {
		BottomNav nav = LoginFlow.ensureLoggedIn().bottomNav();
		assertTrue(nav.visibleTabs().contains(Tab.COLLECTION), "Collection tab shown (needs an india-zone account)");
		nav.open(Tab.COLLECTION);
		CollectionsScreen collections = new CollectionsScreen().waitLoaded();
		assertTrue(collections.hasTiles(), "Collection tiles shown");

		ProductListingScreen listing = collections.openFirstTile();
		assertTrue(listing.hasProducts(), "Collection listing shows products");
		List<String> before = listing.visibleCards();
		assertFalse(before.isEmpty(), "Product cards read before sorting");

		listing.sortLowToHigh(before); // fails unless the cards on screen change
		assertTrue(listing.showsSortApplied(), "Sort-applied marker shown");

		ProductScreen product = listing.openFirstProduct();
		assertTrue(product.hasBuyBar(), "Product page bottom bar (Add / cart / out of stock)");
		product.back();
		listing.waitLoaded();

		listing.applyFirstFilter();
		assertTrue(listing.showsFilterApplied(), "Filter-applied marker shown");
		assertTrue(listing.hasContent(), "Filtered listing shows products or its empty state");
	}

	/**
	 * Occasion campaigns come from server banners (slug in the banner's {@code occasion}/{@code occasionSlug}, not
	 * readable on screen) and the app has no default slug, so the slug is test data: {@code test.occasion.slug}.
	 */
	@Test(groups = { "quarantine" }, description = "COLL-03: occasion deep link opens the occasion page with content")
	public void occasionPageLoads() {
		String slug = Config.get().value("test.occasion.slug");
		if (slug == null) {
			throw new IllegalStateException("no occasion slug for test account: set test.occasion.slug "
					+ "(NAVO_TEST_OCCASION_SLUG) to a live occasion campaign");
		}
		LoginFlow.ensureLoggedIn().waitLoaded();
		AppControl.openDeepLink("https://bizup.app/occasion/" + slug + "?title=Test");

		OccasionScreen occasion = new OccasionScreen().waitLoaded();
		assertTrue(occasion.hasRows(), "Occasion page '" + slug + "' shows content (an empty page means the load failed)");
	}
}
