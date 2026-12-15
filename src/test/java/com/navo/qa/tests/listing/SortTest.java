package com.navo.qa.tests.listing;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotEquals;
import static org.testng.Assert.assertTrue;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.testng.SkipException;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import com.navo.qa.reporting.KnownBug;
import com.navo.qa.core.Ordering;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.BottomNav;
import com.navo.qa.screens.BottomNav.Tab;
import com.navo.qa.screens.CollectionsScreen;
import com.navo.qa.screens.HomeScreen;
import com.navo.qa.screens.ProductListingScreen;
import com.navo.qa.screens.ProductListingScreen.Card;
import com.navo.qa.screens.ProductListingScreen.SortOption;
import com.navo.qa.screens.ProductScreen;
import com.navo.qa.tests.BaseTest;

/**
 * LIST-01: every option of the sort sheet on both listing pages (collection: Collections tab → first tile; product:
 * Home → first top-strip item), one invocation per page × option.
 *
 * <p>Checks per option:
 * <ul>
 *   <li><b>Strong</b> (Price Low to High / High to Low): about {@value #CARDS} distinct cards read down the list must
 *   show their price ({@code mtPrice}, what the buyer pays per piece) non-decreasing / non-increasing.</li>
 *   <li><b>Weak</b> (Popular, New Arrivals): their order is not visible on the cards, so only: the first screen of
 *   cards differs from the default order, the sort-applied dot shows, and the sheet shows the option selected when
 *   reopened.</li>
 *   <li><b>Weak</b> (New and Popular): it is the listing's default order, so the first screen of cards must equal
 *   the default order, plus the dot and the selected radio.</li>
 * </ul>
 * Every option: after opening a product and pressing Back, the same cards show in the same order, the dot shows and
 * the sheet still has the option selected. The sheet has no discount option, so no discount order is checked.
 */
public class SortTest extends BaseTest {

	/** Distinct cards read per sorted list (fewer if the list ends sooner). */
	private static final int CARDS = 30;
	/** Fewest cards a list must yield for an order check to mean anything. */
	private static final int MIN_CARDS = 4;

	enum Page {
		COLLECTION("Collection listing"), PRODUCT("Product listing");

		final String label;

		Page(String label) {
			this.label = label;
		}

		ProductListingScreen open() {
			HomeScreen home = LoginFlow.ensureLoggedIn();
			if (this == PRODUCT) {
				return home.openFirstTopStripItem();
			}
			BottomNav nav = home.bottomNav();
			assertTrue(nav.visibleTabs().contains(Tab.COLLECTION), "Collection tab shown (needs an india-zone account)");
			nav.open(Tab.COLLECTION);
			CollectionsScreen collections = new CollectionsScreen().waitLoaded();
			assertTrue(collections.hasTiles(), "Collection tiles shown");
			return collections.openFirstTile();
		}
	}

	@DataProvider(name = "pageAndOption")
	public Object[][] pageAndOption() {
		SortOption[] options = SortOption.values();
		Object[][] cases = new Object[Page.values().length * options.length][];
		int i = 0;
		for (Page page : Page.values()) {
			for (SortOption option : options) {
				cases[i++] = new Object[] { page, option };
			}
		}
		return cases;
	}

	@Test(groups = { "regression" }, dataProvider = "pageAndOption",
			description = "LIST-01: sort option orders the listing and persists after a product and Back")
	public void sortOptionOrdersListingAndPersists(Page page, SortOption option) {
		ProductListingScreen listing = page.open();
		String where = page.label + " '" + listing.title() + "' / " + option + ": ";
		assertTrue(listing.hasProducts(), where + "listing shows products");
		List<String> defaultOrder = listing.settledCards();

		listing.applySort(option, defaultOrder);
		assertTrue(listing.showsSortApplied(), where + "sort-applied dot shown");
		List<String> firstScreen = listing.settledCards();

		Optional<Comparator<Card>> shownOrder = option.shownOrder();
		if (shownOrder.isPresent()) {
			List<Card> cards = listing.collectCards(CARDS);
			assertTrue(cards.size() >= MIN_CARDS, where + "at least " + MIN_CARDS + " cards read, got " + cards);
			assertShownOrder(where, option, cards);
		} else if (option.isDefault()) {
			assertEquals(firstScreen, defaultOrder, where + "first cards equal the default order");
		} else {
			assertNotEquals(firstScreen, defaultOrder, where + "first cards differ from the default order");
		}
		assertEquals(listing.selectedSort(), Optional.of(option), where + "sheet shows the option selected on reopen");

		List<String> beforeProduct = listing.settledCards();
		ProductScreen product = listing.openProductBelowHeader();
		assertTrue(product.hasBuyBar(), where + "product page opened");
		product.back();
		listing.waitLoaded();
		assertEquals(listing.settledCards(), beforeProduct, where + "same cards in the same order after product and Back");
		assertTrue(listing.showsSortApplied(), where + "sort-applied dot shown after product and Back");
		assertEquals(listing.selectedSort(), Optional.of(option), where + "sheet shows the option selected after Back");
	}

	/** Cards a collection page loads at a time ({@code NewCollectionFragment.apicall}: limit 35, offset = page index). */
	private static final int COLLECTION_PAGE = 35;
	/** Cards read for the page-2 check: well past the first page. */
	private static final int PAGE_TWO_CARDS = 50;

	@Test(groups = { "regression" },
			description = "LIST-01: Price Low to High keeps its order across the collection's second page (35 cards per page)")
	public void priceSortHoldsOnCollectionPageTwo() {
		SortOption option = SortOption.PRICE_LOW_TO_HIGH;
		ProductListingScreen listing = Page.COLLECTION.open();
		String where = Page.COLLECTION.label + " '" + listing.title() + "' / " + option + ", page 2: ";
		assertTrue(listing.hasProducts(), where + "listing shows products");
		listing.applySort(option, listing.settledCards());
		assertTrue(listing.showsSortApplied(), where + "sort-applied dot shown");

		List<Card> cards = listing.collectCards(PAGE_TWO_CARDS);
		if (cards.size() <= COLLECTION_PAGE) {
			throw new SkipException(where + "the collection shows only " + cards.size() + " cards, need more than "
					+ COLLECTION_PAGE + " to reach its second page");
		}
		assertShownOrder(where, option, cards);
	}

	/**
	 * {@code cards} (read down the list) are in {@code option}'s shown order. App bug #13: price sort orders by the
	 * struck-out MRP, so a break is the known bug when the cards are in MRP order.
	 */
	private static void assertShownOrder(String where, SortOption option, List<Card> cards) {
		Optional<String> broken = Ordering.describeBreak(cards, option.shownOrder().orElseThrow());
		Comparator<Card> byMrp = Comparator.comparing((Card c) -> c.mrp().orElse(c.price()));
		boolean inMrpOrder = Ordering.firstBreak(cards,
				option == SortOption.PRICE_HIGH_TO_LOW ? byMrp.reversed() : byMrp).isEmpty();
		KnownBug.check(13, "price sort uses the MRP", inMrpOrder,
				() -> assertFalse(broken.isPresent(), where + "cards out of order: " + broken.orElse("") + " (of "
						+ cards.size() + " cards read: " + cards + ")"));
	}
}
