package com.navo.qa.tests.listing;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import com.navo.qa.core.FilterMatch;
import com.navo.qa.core.FilterMatch.PriceRange;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.BottomNav;
import com.navo.qa.screens.BottomNav.Tab;
import com.navo.qa.screens.CollectionsScreen;
import com.navo.qa.screens.HomeScreen;
import com.navo.qa.screens.ProductListingScreen;
import com.navo.qa.screens.ProductListingScreen.Card;
import com.navo.qa.screens.ProductListingScreen.FilterType;
import com.navo.qa.screens.ProductScreen;
import com.navo.qa.tests.BaseTest;

/**
 * LIST-02 / LIST-03: the filter sheet on both listing pages (collection: Collections tab → first tile; product: Home →
 * first top-strip item). The sheet has two groups: <b>Style</b> (multi-select chips such as {@code "v-neck (498)"},
 * the count being the products carrying the style) and <b>Price</b> (single-select ranges such as
 * {@code "1250-1500"}).
 *
 * <p>Chips chosen: the Style chip with the smallest count (the most selective), and the Price chip whose range holds
 * the first card's price (so the result is not empty by construction; an empty result is still accepted when the
 * empty state shows).
 *
 * <p>Checks:
 * <ul>
 *   <li><b>Strong</b> (Price): every card read (about {@value #CARDS}, or to the list's end) shows a price
 *   ({@code mtPrice}, what the buyer pays per piece) inside the chosen range, ends included.</li>
 *   <li><b>Strong</b> (Style): the style is not on the cards, so the first {@value #PDP_CHECKS} products are opened and
 *   their "Product Details" must carry the style as a value (e.g. Neckline: V-neck).</li>
 *   <li><b>Weak</b> (result count): the listing shows no result total, so "count" is the number of distinct cards read,
 *   capped at {@value #CARDS}: the filtered count must not exceed the unfiltered one (a real bound only when a list
 *   ends before the cap), nor a Style chip's own count.</li>
 *   <li>Every filter: the filter-applied dot shows and the sheet shows exactly the chosen chips selected on reopen.</li>
 * </ul>
 * LIST-03 then clears with the sheet's Clear All: the dot goes and the first {@value #ORIGINAL_CARDS} cards equal the
 * unfiltered list read before filtering.
 */
public class FilterTest extends BaseTest {

	/** Distinct cards read per list (fewer if the list ends sooner). */
	private static final int CARDS = 30;
	/** Cards compared with the unfiltered list after Clear All. */
	private static final int ORIGINAL_CARDS = 20;
	/** Products opened to check a Style filter on their details page. */
	private static final int PDP_CHECKS = 3;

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

	@DataProvider(name = "pageAndType")
	public Object[][] pageAndType() {
		List<Object[]> cases = new ArrayList<>();
		for (Page page : Page.values()) {
			for (FilterType type : FilterType.values()) {
				cases.add(new Object[] { page, type });
			}
		}
		return cases.toArray(new Object[0][]);
	}

	@DataProvider(name = "page")
	public Object[][] page() {
		return new Object[][] { { Page.COLLECTION }, { Page.PRODUCT } };
	}

	@Test(groups = { "regression" }, dataProvider = "pageAndType",
			description = "LIST-02: a filter of each type narrows the listing to matching products")
	public void filterNarrowsListingToMatches(Page page, FilterType type) {
		ProductListingScreen listing = page.open();
		String where = page.label + " '" + listing.title() + "' / " + type + ": ";
		assertTrue(listing.hasProducts(), where + "listing shows products");
		List<Card> unfiltered = listing.collectFromTop(CARDS);
		assertFalse(unfiltered.isEmpty(), where + "unfiltered cards read");

		String chip = chooseChip(listing, type, unfiltered, where);
		where += "'" + chip + "': ";
		listing.applyFilters(List.of(chip), listing.visibleCards());
		assertTrue(listing.showsFilterApplied(), where + "filter-applied dot shown");
		assertEquals(listing.selectedFilterChips(), List.of(chip), where + "sheet shows the chip selected on reopen");
		if (!listing.hasProducts()) {
			assertTrue(listing.showsEmptyState(), where + "no products, so the empty state shows");
			return;
		}
		List<Card> cards = listing.collectFromTop(CARDS);
		assertCountWithin(cards, unfiltered.size(), where + "filtered cards vs unfiltered");
		assertCardsMatch(listing, type, chip, cards, where);
	}

	@Test(groups = { "regression" }, dataProvider = "page",
			description = "LIST-03: Style and Price combined narrow further; Clear All restores the unfiltered list")
	public void combinedFiltersNarrowAndClearRestores(Page page) {
		ProductListingScreen listing = page.open();
		String where = page.label + " '" + listing.title() + "': ";
		assertTrue(listing.hasProducts(), where + "listing shows products");
		List<Card> unfiltered = listing.collectFromTop(CARDS);
		List<String> original = labels(unfiltered.subList(0, Math.min(ORIGINAL_CARDS, unfiltered.size())));

		String style = chooseChip(listing, FilterType.STYLE, unfiltered, where);
		listing.applyFilters(List.of(style), listing.visibleCards());
		assertTrue(listing.hasProducts(), where + "'" + style + "' alone shows products");
		List<Card> styleOnly = listing.collectFromTop(CARDS);

		// The price chip holding the first style-filtered card's price, so the combination is not empty by construction.
		String price = chooseChip(listing, FilterType.PRICE, styleOnly, where);
		listing.applyFilters(List.of(price), listing.visibleCards());
		assertTrue(listing.hasProducts(), where + "'" + price + "' alone shows products");
		List<Card> priceOnly = listing.collectFromTop(CARDS);

		List<String> both = List.of(style, price);
		String combined = where + both + ": ";
		listing.applyFilters(both, listing.visibleCards());
		assertTrue(listing.showsFilterApplied(), combined + "filter-applied dot shown");
		assertEquals(listing.selectedFilterChips(), both, combined + "sheet shows both chips selected on reopen");
		if (listing.hasProducts()) {
			List<Card> cards = listing.collectFromTop(CARDS);
			assertCountWithin(cards, styleOnly.size(), combined + "combined cards vs '" + style + "' alone");
			assertCountWithin(cards, priceOnly.size(), combined + "combined cards vs '" + price + "' alone");
			assertCardsMatch(listing, FilterType.PRICE, price, cards, combined);
			assertCardsMatch(listing, FilterType.STYLE, style, cards, combined);
		} else {
			assertTrue(listing.showsEmptyState(), combined + "no products, so the empty state shows");
		}

		listing.clearFilters(listing.visibleCards());
		assertTrue(listing.filterAppliedGone(), where + "filter-applied dot gone after Clear All");
		assertEquals(listing.selectedFilterChips(), List.of(), where + "no chip selected after Clear All");
		assertTrue(listing.hasProducts(), where + "listing shows products after Clear All");
		List<String> restored = labels(listing.collectFromTop(original.size()));
		assertEquals(restored, original, where + "first cards after Clear All equal the unfiltered list");
	}

	/**
	 * Style: the chip with the smallest count. Price: the chip whose range holds the first of {@code cards}' price, else
	 * the first chip.
	 */
	private static String chooseChip(ProductListingScreen listing, FilterType type, List<Card> cards, String where) {
		List<String> chips = listing.filterChips(type);
		assertFalse(chips.isEmpty(), where + "filter sheet offers " + type + " chips");
		if (type == FilterType.STYLE) {
			return chips.stream()
					.min(Comparator.comparingInt(c -> FilterMatch.styleCount(c).orElse(Integer.MAX_VALUE)))
					.orElseThrow();
		}
		return chips.stream().filter(c -> !cards.isEmpty() && FilterMatch.priceRange(c).contains(cards.get(0).price()))
				.findFirst().orElse(chips.get(0));
	}

	/** Weak count check: cards read (capped at {@link #CARDS}) must not exceed {@code bound}. */
	private static void assertCountWithin(List<Card> cards, int bound, String what) {
		assertTrue(cards.size() <= bound, what + ": " + cards.size() + " cards read, more than " + bound);
	}

	private static void assertCardsMatch(ProductListingScreen listing, FilterType type, String chip, List<Card> cards,
			String where) {
		if (type == FilterType.PRICE) {
			PriceRange range = FilterMatch.priceRange(chip);
			List<Card> outside = FilterMatch.outsideRange(cards, Card::price, range);
			boolean byMrp = !outside.isEmpty()
					&& outside.stream().allMatch(c -> FilterMatch.mrpInsteadOfPrice(c.price(), c.mrp(), range));
			assertTrue(outside.isEmpty(), where + (byMrp ? "APP BUG #14: filter matched the MRP, not the shown price; " : "")
					+ "cards priced outside " + range + ": " + outside + " (of " + cards.size() + " cards read)");
			return;
		}
		String style = FilterMatch.styleCount(chip).isPresent() ? FilterMatch.styleName(chip) : chip;
		FilterMatch.styleCount(chip).ifPresent(count -> assertCountWithin(cards, count, where + "cards vs chip count"));
		listing.scrollToTop();
		int checks = Math.min(PDP_CHECKS, cards.size());
		for (int i = 0; i < checks; i++) {
			ProductScreen product = listing.openProductOnScreen(i);
			String title = product.title();
			Map<String, String> specs = product.specs();
			product.back();
			listing.waitLoaded();
			assertTrue(FilterMatch.specsCarry(specs.values(), style),
					where + "product #" + (i + 1) + " '" + title + "' details carry '" + style + "': " + specs);
		}
	}

	private static List<String> labels(List<Card> cards) {
		List<String> labels = new ArrayList<>();
		for (Card card : cards) {
			labels.add(card.label());
		}
		return labels;
	}
}
