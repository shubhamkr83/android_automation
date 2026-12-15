package com.navo.qa.tests.search;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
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
	 * The results page fetches only when the trimmed query is longer than 2 characters
	 * ({@code SearchResultFragment.kt:372-374}); the app has no "type more" message and no "no results" view, so a short
	 * query just shows no card. The 2-character query is typed first, on an empty results list, and given as long as a
	 * real search takes to show (SRCH-01) after the app has taken it. Typing it adds "sa" to the device's recent
	 * searches.
	 */
	@Test(groups = "regression", description = "SRCH-01: a 2-character query fetches nothing; a longer one shows results")
	public void shortQueryFetchesNothing() {
		SearchScreen search = LoginFlow.ensureLoggedIn().waitLoaded().openSearch().searchAndWaitTaken("sa");
		assertFalse(search.showsResultWithin(Duration.ofSeconds(10)), "No result card for the 2-character query 'sa'");

		search.search("saree");
		assertTrue(search.hasResults(), "Results for 'saree' once the query is longer than 2 characters");
	}

	/**
	 * The app has no "no results" view: an empty page only hides the spinner ({@code SearchResultFragment.kt:507-516}).
	 * The query is nonsense letters, long enough to fetch (over 2 characters). Typing it adds it to recent searches.
	 */
	@Test(groups = "regression", description = "SRCH-01: a query that matches nothing shows no result card and the app stays on search")
	public void nonsenseQueryShowsNoResults() {
		String query = "qzxjvwqzkx";
		SearchScreen search = LoginFlow.ensureLoggedIn().waitLoaded().openSearch().searchAndWaitTaken(query);
		assertFalse(search.showsResultWithin(Duration.ofSeconds(20)), "No result card for '" + query + "'");
		assertTrue(search.isOpen(), "Still on the search screen");
		assertEquals(search.queryText(), query, "Search box keeps the query");
	}

	/**
	 * A blank query is not fetched ({@code SearchResultFragment.kt:372-374} trims it) and not saved
	 * ({@code UserPreferences.addRecentSearch}, UserPreferences.kt:1173-1174, returns on a blank term). "saree" is
	 * searched first so that the recent searches compared are not empty; search is then opened afresh, because the app
	 * leaves the cards of the previous query on screen under a blank one (seen on device 2026-12-15).
	 */
	@Test(groups = "regression", description = "SRCH-01: a whitespace-only query fetches nothing and is not saved as a recent search")
	public void blankQueryIsNotSearchedOrSaved() {
		LoginFlow.ensureLoggedIn().waitLoaded().openSearch().searchAndWaitTaken("saree");
		AppControl.restart();
		SearchScreen search = LoginFlow.ensureLoggedIn().waitLoaded().openSearch();
		assertTrue(search.hasRecentChip("saree"), "Recent chip 'saree'");
		List<String> before = search.recentSearches();

		search.searchAndWaitTaken("   ");
		assertFalse(search.showsResultWithin(Duration.ofSeconds(10)), "No result card for a query of three spaces");

		search.clearQuery();
		assertTrue(search.hasRecentChip("saree"), "Recent chips shown again");
		assertEquals(search.recentSearches(), before, "Recent searches unchanged by the blank query");
		search.removeRecentChip("saree");
	}

	/**
	 * The app keeps 10 recent searches, newest first ({@code UserPreferences.kt:442,1175-1181}). It saves a term when
	 * its 1 s debounce takes it, without a submit and before the results page decides to fetch
	 * ({@code SearchParentFragment.kt:217-221}), so 2-character terms are enough and load no results.
	 */
	@Test(groups = "regression", description = "SRCH-02: at most 10 recent searches are kept, newest first")
	public void recentSearchesKeepTenNewestFirst() {
		List<String> terms = List.of("qa", "qb", "qc", "qd", "qe", "qf", "qg", "qh", "qi", "qj", "qk");
		SearchScreen search = LoginFlow.ensureLoggedIn().waitLoaded().openSearch();
		for (String term : terms) {
			search.searchAndWaitTaken(term).clearQuery();
		}
		assertTrue(search.hasRecentChip("qk"), "Recent chip of the newest search 'qk'");

		List<String> newestTen = new ArrayList<>(terms.subList(1, terms.size()));
		Collections.reverse(newestTen);
		assertEquals(search.recentSearches(), newestTen, "The 10 newest searches, newest first, without the oldest 'qa'");
		search.clearRecentSearches();
	}

	/** A new search replaces a saved one that differs only in case ({@code UserPreferences.kt:1179}). */
	@Test(groups = "regression", description = "SRCH-02: searching 'Saree' after 'saree' leaves one recent chip")
	public void recentSearchesIgnoreCase() {
		SearchScreen search = LoginFlow.ensureLoggedIn().waitLoaded().openSearch().searchAndWaitTaken("saree")
				.clearQuery();
		assertTrue(search.hasRecentChip("saree"), "Recent chip 'saree'");

		search.searchAndWaitTaken("Saree").clearQuery();
		assertTrue(search.hasRecentChip("Saree"), "Recent chip 'Saree'");
		List<String> sarees = search.recentSearches().stream().filter("saree"::equalsIgnoreCase).toList();
		assertEquals(sarees, List.of("Saree"), "One recent chip for 'saree' and 'Saree', with the newer spelling");
		search.removeRecentChip("Saree");
	}

	/**
	 * A chip's remove icon deletes that term and "Clear all" deletes every term ({@code SearchParentFragment.kt:272-306}).
	 * That history is device state other tests read ({@link #recentSearchChipRefillsQuery}), so 'saree' is searched
	 * again at the end to leave a recent search behind.
	 */
	@Test(groups = "regression", description = "SRCH-02: a recent chip's remove icon removes that term; Clear all hides every recent search")
	public void recentSearchesRemoveAndClear() {
		SearchScreen search = LoginFlow.ensureLoggedIn().waitLoaded().openSearch();
		for (String term : List.of("lehenga", "saree")) {
			search.search(term);
			assertTrue(search.hasResults(), "Results for '" + term + "'");
			search.clearQuery();
		}
		assertTrue(search.hasRecentChip("lehenga"), "Recent chip 'lehenga'");
		assertTrue(search.hasRecentChip("saree"), "Recent chip 'saree'");

		search.removeRecentChip("lehenga"); // fails if the chip stays
		assertTrue(search.hasRecentChip("saree"), "Recent chip 'saree' kept after removing 'lehenga'");

		search.clearRecentSearches(); // fails if the recent card stays
		assertTrue(search.showsNoRecentChip(), "No recent chip after Clear all");

		search.search("saree");
		assertTrue(search.hasResults(), "Results for 'saree' (re-seeding the recent searches)");
		search.clearQuery();
		assertTrue(search.hasRecentChip("saree"), "Recent chip 'saree' back after searching it again");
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

		String chip = search.selectFirstBucketChip(); // waits for the chip to be checked and the results to reload
		assertEquals(search.selectedBucketChips(), List.of(chip), "Only the tapped bucket chip is selected");
		assertTrue(search.hasResults(), "Results shown for bucket '" + chip + "'");
	}

	/**
	 * The bucket chips are a single-selection group that allows none ({@code search_result_fragment.xml} chipGroup), so
	 * tapping the selected chip unchecks it. Reading {@code SearchResultFragment.kt:1077-1083} suggested the grid stays
	 * empty (no {@code searchItem()} in the uncheck branch), but on device (2026-12-15) the results came back, so this
	 * is a plain check, not a known bug.
	 */
	@Test(groups = "regression", description = "SRCH-03: unchecking the selected bucket chip leaves no chip selected and shows the results again")
	public void uncheckingBucketChipRestoresResults() {
		SearchScreen search = LoginFlow.ensureLoggedIn().waitLoaded().openSearch().search("saree");
		assertTrue(search.hasResults(), "Results for 'saree'");
		String chip = search.checkFirstBucketChip();
		assertTrue(search.hasResults(), "Results for bucket '" + chip + "'");

		search.uncheckBucketChip(chip); // fails if the chip stays checked
		assertEquals(search.selectedBucketChips(), List.of(), "No bucket chip selected after unchecking '" + chip + "'");
		assertTrue(search.hasResults(), "Results shown again after unchecking bucket chip '" + chip + "'");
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

	/**
	 * An empty {@code q} opens the suggestions ({@code SearchParentFragment.kt} launchQuery); a 2-character one fills
	 * the box but is too short to fetch ({@code SearchResultFragment.kt:372-374}). Still being on search after the wait
	 * also shows the app did not crash.
	 */
	@Test(groups = "regression", description = "SRCH-04: a search deep link with an empty query opens search without results")
	public void emptyQueryDeepLinkShowsNoResults() {
		SearchScreen search = openSearchLink("");
		assertFalse(search.showsResultWithin(Duration.ofSeconds(10)), "No result card for an empty deep-link query");
		assertTrue(search.isOpen(), "Still on the search screen");
	}

	/** See {@link #emptyQueryDeepLinkShowsNoResults}. The app saves "sa" as a recent search, removed at the end. */
	@Test(groups = "regression", description = "SRCH-04: a search deep link with a 2-character query opens search without results")
	public void shortQueryDeepLinkShowsNoResults() {
		SearchScreen search = openSearchLink("sa");
		assertEquals(search.queryText(), "sa", "Search box holds the deep link's query");
		assertFalse(search.showsResultWithin(Duration.ofSeconds(10)), "No result card for the deep-link query 'sa'");
		assertTrue(search.isOpen(), "Still on the search screen");
		search.clearQuery().removeRecentChip("sa");
	}

	/** Opens the search link with both parameter names, as in {@link #searchDeepLinkShowsResults}. */
	private static SearchScreen openSearchLink(String query) {
		LoginFlow.ensureLoggedIn().waitLoaded();
		AppControl.openDeepLink("https://bizup.app/search?q=" + query + "&query=" + query);
		return new SearchScreen().waitLoaded();
	}
}
