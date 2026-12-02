package com.navo.qa.tests.collections;

import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.util.List;

import org.testng.annotations.Test;

import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.BottomNav;
import com.navo.qa.screens.BottomNav.Tab;
import com.navo.qa.screens.CollectionsScreen;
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
}
