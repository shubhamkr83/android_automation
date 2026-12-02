package com.navo.qa.tests.search;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import java.util.List;

import org.testng.annotations.Test;

import com.navo.qa.core.AppControl;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.HomeScreen;
import com.navo.qa.screens.ProductScreen;
import com.navo.qa.screens.SearchScreen;
import com.navo.qa.tests.BaseTest;

public class SearchTest extends BaseTest {

	@Test(groups = { "smoke", "regression" }, description = "SRCH-01: text search shows results; the first opens its product page")
	public void textSearchOpensProductPage() {
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded();
		// The icon is hidden outside the india zone and for one-day-delivery users; the test account is india zone.
		assertTrue(home.hasSearch(), "Search icon on Home (needs an india-zone, non one-day-delivery account)");

		SearchScreen search = home.openSearch().search("saree");
		assertTrue(search.hasResults(), "Results for 'saree'");

		ProductScreen product = search.openFirstResult();
		assertTrue(product.hasBuyBar(), "Product page bottom bar (Add / cart / out of stock)");
	}

	/**
	 * Removing a chip ({@code ivRecentRemove}) and Clear all ({@code tvClearRecent}) are not covered: they delete the
	 * device's search history, which other runs read. That history persists on the device, so the recent-chip check is
	 * weak after the first run (the chip may predate this search). Trending is optional: this build keeps its list hidden.
	 */
	@Test(groups = "regression", description = "SRCH-02: a searched term shows as a recent chip that refills the query; trending opens a product")
	public void recentSearchChipRefillsQuery() {
		String term = "kurti";
		SearchScreen search = LoginFlow.ensureLoggedIn().waitLoaded().openSearch().search(term);
		assertTrue(search.hasResults(), "Results for '" + term + "'");

		search.clearQuery();
		assertTrue(search.hasRecentChip(term), "Recent-search chip '" + term + "' in the suggestions");

		search.tapRecentChip(term);
		assertEquals(search.queryText(), term, "Chip refilled the search box");
		assertTrue(search.hasResults(), "Results load again from the chip");

		search.clearQuery();
		if (search.hasTrending()) {
			assertTrue(search.openFirstTrending().hasBuyBar(), "Trending product opens its product page");
		}
	}

	@Test(groups = "regression", description = "SRCH-03: a bucket chip above the results is selected and changes the results")
	public void bucketChipFiltersResults() {
		SearchScreen search = LoginFlow.ensureLoggedIn().waitLoaded().openSearch().search("saree");
		assertTrue(search.hasResults(), "Results for 'saree'");

		String chip = search.selectFirstBucketChip(); // waits for the chip to be checked and the results to change
		assertEquals(search.selectedBucketChips(), List.of(chip), "Only the tapped bucket chip is selected");
		assertTrue(search.hasResults(), "Results shown for bucket '" + chip + "'");
	}

	/**
	 * The app's source reads the query from {@code q} ({@code SearchActivity.kt:191}) while the flow catalogue names
	 * {@code query}; the link carries both so either build opens the results.
	 */
	@Test(groups = "regression", description = "SRCH-04: a search deep link with a query opens its results directly")
	public void searchDeepLinkShowsResults() {
		LoginFlow.ensureLoggedIn().waitLoaded();
		AppControl.openDeepLink("https://bizup.app/search?q=saree&query=saree");

		SearchScreen search = new SearchScreen().waitLoaded();
		assertTrue(search.hasResults(), "Results shown straight from the deep link");
		assertEquals(search.queryText(), "saree", "Search box holds the deep link's query");
	}
}
