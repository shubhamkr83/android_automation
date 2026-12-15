package com.navo.qa.tests.listing;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.testng.SkipException;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import com.navo.qa.reporting.KnownBug;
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
import com.navo.qa.screens.ProductListingScreen.SortOption;
import com.navo.qa.screens.ProductScreen;
import com.navo.qa.tests.BaseTest;

/**
 * LIST-02 / LIST-03: the filter sheet on both listing pages (collection: Collections tab → first tile; product: Home →
 * first top-strip item). The sheet has two groups: <b>Style</b> (multi-select chips such as {@code "v-neck (498)"},
 * the count being the products carrying the style) and <b>Price</b> (single-select ranges such as
 * {@code "1250-1500"}). Some collections offer no Style group: their Style case is skipped, and LIST-03 runs Price
 * alone and Clear All, then is skipped as N/A for the combination.
 *
 * <p>Chips chosen: the Style chip with the smallest count (the most selective), and the Price chip whose range holds
 * the first card's price (so the result is not empty by construction; an empty result is still accepted when the
 * empty state shows).
 *
 * <p>The listing shows no result total, so lists are compared card by card (name, price, MRP), each read to about
 * {@value #CARDS} cards or to its end. Checks:
 * <ul>
 *   <li><b>Strong</b> (Price): every card read shows a price ({@code mtPrice}, what the buyer pays per piece) inside
 *   the chosen range, ends included.</li>
 *   <li><b>Strong</b> (Style): the style is not on the cards, so the first {@value #PDP_CHECKS} in-stock products are opened
 *   (out-of-stock ones, which show no details, are passed over; at least one must be in stock) and their "Product
 *   Details" must carry the style as a value (e.g. Neckline: V-neck).</li>
 *   <li><b>Strong</b> (scope): when the wider list ended before the cap (read whole), every filtered card must be one
 *   of its cards: a filter narrows the listing, it does not bring in other products.</li>
 *   <li><b>Weak</b> (changed): the filtered list differs from the unfiltered one, unless every unfiltered card already
 *   matches (Price) or the Style chip's count covers the whole unfiltered list; and a Style list holds no more cards
 *   than the chip's count.</li>
 *   <li>Every filter: the filter-applied dot shows and the sheet shows exactly the chosen chips selected on reopen.</li>
 * </ul>
 * LIST-03 then clears with the sheet's Clear All: the dot goes and the first {@value #ORIGINAL_CARDS} cards equal the
 * unfiltered list read before filtering.
 */
public class FilterTest extends BaseTest {

	/** Cards read per list (fewer if the list ends sooner). */
	private static final int CARDS = 30;
	/** Cards compared with the unfiltered list after Clear All. */
	private static final int ORIGINAL_CARDS = 20;
	/** Products opened to check a Style filter on their details page. */
	private static final int PDP_CHECKS = 3;
	/**
	 * Products opened at most to find {@value #PDP_CHECKS} in stock: the listing shows out-of-stock products with no
	 * mark, and their page has no "Product Details" (seen on device).
	 */
	private static final int PDP_OPENS = 8;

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
		List<Card> unfiltered = readCards(listing, where + "unfiltered listing");

		List<String> chips = listing.filterChips(type);
		if (type == FilterType.STYLE && chips.isEmpty()) {
			throw new SkipException("No Style filter on this collection (" + where + "the sheet has no Style group)");
		}
		String chip = chooseChip(chips, type, unfiltered, where);
		where += "'" + chip + "': ";
		listing.applyFilters(List.of(chip), listing.visibleCards());
		assertTrue(listing.showsFilterApplied(), where + "filter-applied dot shown");
		assertEquals(listing.selectedFilterChips(), List.of(chip), where + "sheet shows the chip selected on reopen");
		if (!listing.hasProducts()) {
			assertTrue(listing.showsEmptyState(), where + "no products, so the empty state shows");
			return;
		}
		List<Card> cards = readCards(listing, where + "after the filter");
		assertWithin(cards, unfiltered, where + "filtered list vs the unfiltered listing");
		assertChanged(cards, unfiltered, allMatch(type, chip, unfiltered), where + "filtered list vs the unfiltered one");
		assertCardsMatch(listing, type, chip, cards, where);
	}

	@Test(groups = { "regression" }, dataProvider = "page",
			description = "LIST-03: Style and Price combined narrow further; Clear All restores the unfiltered list")
	public void combinedFiltersNarrowAndClearRestores(Page page) {
		ProductListingScreen listing = page.open();
		String where = page.label + " '" + listing.title() + "': ";
		assertTrue(listing.hasProducts(), where + "listing shows products");
		List<Card> unfiltered = readCards(listing, where + "unfiltered listing");
		List<Card> original = unfiltered.subList(0, Math.min(ORIGINAL_CARDS, unfiltered.size()));

		List<String> styles = listing.filterChips(FilterType.STYLE);
		if (styles.isEmpty()) {
			// No Style group: Price alone, then Clear All; the combination is N/A.
			String price = chooseChip(listing.filterChips(FilterType.PRICE), FilterType.PRICE, unfiltered, where);
			String alone = where + "'" + price + "': ";
			listing.applyFilters(List.of(price), listing.visibleCards());
			assertTrue(listing.showsFilterApplied(), alone + "filter-applied dot shown");
			assertEquals(listing.selectedFilterChips(), List.of(price), alone + "sheet shows the chip selected on reopen");
			assertTrue(listing.hasProducts(), alone + "shows products");
			List<Card> cards = readCards(listing, alone + "after the filter");
			assertWithin(cards, unfiltered, alone + "filtered list vs the unfiltered listing");
			assertCardsMatch(listing, FilterType.PRICE, price, cards, alone);
			clearAndAssertRestored(listing, original, where);
			throw new SkipException("No Style filter on this collection: Style + Price combined is N/A (" + where
					+ "Price alone and Clear All passed)");
		}

		String style = chooseChip(styles, FilterType.STYLE, unfiltered, where);
		listing.applyFilters(List.of(style), listing.visibleCards());
		assertTrue(listing.hasProducts(), where + "'" + style + "' alone shows products");
		List<Card> styleOnly = readCards(listing, where + "after filter '" + style + "' alone");

		// The price chip holding the first style-filtered card's price, so the combination is not empty by construction.
		String price = chooseChip(listing.filterChips(FilterType.PRICE), FilterType.PRICE, styleOnly, where);
		listing.applyFilters(List.of(price), listing.visibleCards());
		assertTrue(listing.hasProducts(), where + "'" + price + "' alone shows products");
		List<Card> priceOnly = readCards(listing, where + "after filter '" + price + "' alone");

		List<String> both = List.of(style, price);
		String combined = where + both + ": ";
		listing.applyFilters(both, listing.visibleCards());
		assertTrue(listing.showsFilterApplied(), combined + "filter-applied dot shown");
		assertEquals(listing.selectedFilterChips(), both, combined + "sheet shows both chips selected on reopen");
		if (listing.hasProducts()) {
			List<Card> cards = readCards(listing, combined + "after the combined filter");
			assertWithin(cards, styleOnly, combined + "combined list vs '" + style + "' alone");
			assertWithin(cards, priceOnly, combined + "combined list vs '" + price + "' alone");
			assertChanged(cards, styleOnly, allMatch(FilterType.PRICE, price, styleOnly),
					combined + "combined list vs '" + style + "' alone");
			assertCardsMatch(listing, FilterType.PRICE, price, cards, combined);
			assertCardsMatch(listing, FilterType.STYLE, style, cards, combined);
		} else {
			assertTrue(listing.showsEmptyState(), combined + "no products, so the empty state shows");
		}
		clearAndAssertRestored(listing, original, where);
	}

	/**
	 * The filter sheet's Clear All sends {@code sort = null} ({@code FilterBottomDialogSheetFragment.kt:60-68}), but
	 * both listings copy only tag and price from that request ({@code NewCollectionFragment.kt:900-944},
	 * {@code NewProductFragment.kt:975-1010}): the sort, its dot and the sort sheet's radio follow
	 * {@code dummyRequest.sort}, set only by the sort sheet. So Clear All clears the filters and keeps the sort. Price
	 * low to high is used because its order differs from the default on the first screen; the cards after Clear All must
	 * equal the sorted list read before filtering.
	 */
	@Test(groups = { "regression" }, description = "LIST-03: after sort then filter, Clear All clears the filter and keeps the sort")
	public void clearAllKeepsSort() {
		Page page = Page.COLLECTION;
		SortOption sort = SortOption.PRICE_LOW_TO_HIGH;
		ProductListingScreen listing = page.open();
		String where = page.label + " '" + listing.title() + "' / " + sort + ": ";
		assertTrue(listing.hasProducts(), where + "listing shows products");
		List<String> defaultOrder = listing.settledCards();

		listing.applySort(sort, defaultOrder);
		assertTrue(listing.showsSortApplied(), where + "sort-applied dot shown");
		if (listing.settledCards().equals(defaultOrder)) {
			throw new SkipException(where + "the sort left the first cards unchanged, so a kept sort cannot be told from"
					+ " a reset one");
		}
		List<Card> sorted = readCards(listing, where + "sorted listing");
		List<Card> original = sorted.subList(0, Math.min(ORIGINAL_CARDS, sorted.size()));

		String price = chooseChip(listing.filterChips(FilterType.PRICE), FilterType.PRICE, sorted, where);
		listing.applyFilters(List.of(price), listing.visibleCards());
		assertTrue(listing.showsFilterApplied(), where + "'" + price + "': filter-applied dot shown");
		assertTrue(listing.showsSortApplied(), where + "'" + price + "': sort-applied dot still shown");

		listing.clearFilters(listing.visibleCards());
		assertTrue(listing.filterAppliedGone(), where + "filter-applied dot gone after Clear All");
		assertTrue(listing.showsSortApplied(), where + "sort-applied dot still shown after Clear All");
		assertEquals(listing.selectedSort(), Optional.of(sort), where + "sort sheet still has the sort selected after Clear All");
		assertTrue(listing.hasProducts(), where + "listing shows products after Clear All");
		List<Card> after = listing.collectFromTop(original.size());
		assertEquals(identities(after), identities(original),
				where + "first " + original.size() + " cards after Clear All equal the sorted list (filter gone, sort kept)");
	}

	/**
	 * The sheet's close icon only dismisses it ({@code FilterBottomDialogSheetFragment.kt:57-58}); the choice lives in
	 * that sheet instance, and the listing creates a new sheet from its applied filters on each open
	 * ({@code NewCollectionFragment.kt:1226-1242}). So a chip picked and closed with X changes nothing.
	 */
	@Test(groups = { "regression" }, description = "LIST-02: a chip picked in the filter sheet and closed with X is not applied")
	public void closingFilterSheetDiscardsChoice() {
		Page page = Page.COLLECTION;
		ProductListingScreen listing = page.open();
		String where = page.label + " '" + listing.title() + "': ";
		assertTrue(listing.hasProducts(), where + "listing shows products");
		assertTrue(listing.filterAppliedGone(), where + "no filter-applied dot before the sheet opens");
		List<String> before = listing.settledCards();

		String chip = listing.pickFilterChipAndClose();
		where += "'" + chip + "' picked then closed: ";
		assertFalse(listing.showsFilterApplied(), where + "no filter-applied dot");
		assertEquals(listing.settledCards(), before, where + "same cards in the same order");
		assertEquals(listing.selectedFilterChips(), List.of(), where + "sheet reopens with no chip selected");
	}

	/** Clear All: the dot goes, no chip stays selected and the first cards equal {@code original}. */
	private static void clearAndAssertRestored(ProductListingScreen listing, List<Card> original, String where) {
		listing.clearFilters(listing.visibleCards());
		assertTrue(listing.filterAppliedGone(), where + "filter-applied dot gone after Clear All");
		assertEquals(listing.selectedFilterChips(), List.of(), where + "no chip selected after Clear All");
		assertTrue(listing.hasProducts(), where + "listing shows products after Clear All");
		List<Card> restored = listing.collectFromTop(original.size());
		assertEquals(identities(restored), identities(original),
				where + "first " + original.size() + " cards after Clear All equal the unfiltered list");
	}

	/**
	 * Reads up to {@value #CARDS} cards from the top. The caller has seen the listing show products, so reading none
	 * is a failure: otherwise every check on the cards would pass vacuously.
	 */
	private static List<Card> readCards(ProductListingScreen listing, String what) {
		List<Card> cards = listing.collectFromTop(CARDS);
		assertFalse(cards.isEmpty(), what + ": read 0 cards although the listing shows products");
		return cards;
	}

	/**
	 * Style: the chip with the smallest count. Price: the chip whose range holds the first of {@code cards}' price, else
	 * the first chip.
	 */
	private static String chooseChip(List<String> chips, FilterType type, List<Card> cards, String where) {
		assertFalse(chips.isEmpty(), where + "filter sheet offers " + type + " chips");
		if (type == FilterType.STYLE) {
			return chips.stream()
					.min(Comparator.comparingInt(c -> FilterMatch.styleCount(c).orElse(Integer.MAX_VALUE)))
					.orElseThrow();
		}
		return chips.stream().filter(c -> !cards.isEmpty() && FilterMatch.priceRange(c).contains(cards.get(0).price()))
				.findFirst().orElse(chips.get(0));
	}

	/**
	 * Scope: when {@code wider} was read to its end (fewer than {@link #CARDS} cards), every card of {@code narrowed}
	 * must be one of its cards.
	 */
	private static void assertWithin(List<Card> narrowed, List<Card> wider, String what) {
		if (wider.size() >= CARDS) {
			return; // read only in part: a card past the cap may be any of the listing's products
		}
		Set<String> known = Set.copyOf(identities(wider));
		List<Card> foreign = narrowed.stream().filter(c -> !known.contains(c.identity())).toList();
		assertTrue(foreign.isEmpty(), what + ": " + foreign.size() + " of " + narrowed.size()
				+ " cards are not in the wider list (read to its end, " + wider.size() + " cards): " + foreign
				+ "; wider list: " + wider);
	}

	/** The filter changed the list, unless {@code allMatched} (every unfiltered card already matches it). */
	private static void assertChanged(List<Card> filtered, List<Card> unfiltered, boolean allMatched, String what) {
		if (!allMatched) {
			assertFalse(identities(filtered).equals(identities(unfiltered)),
					what + ": the filter left the list unchanged (" + filtered.size() + " cards)");
		}
	}

	/**
	 * Whether every card of {@code unfiltered} is known to match: Price by the cards' prices; Style when the list was
	 * read to its end and the chip's count covers all of it (the style is not on the cards).
	 */
	private static boolean allMatch(FilterType type, String chip, List<Card> unfiltered) {
		if (type == FilterType.PRICE) {
			return FilterMatch.outsideRange(unfiltered, Card::price, FilterMatch.priceRange(chip)).isEmpty();
		}
		return unfiltered.size() < CARDS && FilterMatch.styleCount(chip).orElse(0) >= unfiltered.size();
	}

	private static void assertCardsMatch(ProductListingScreen listing, FilterType type, String chip, List<Card> cards,
			String where) {
		if (type == FilterType.PRICE) {
			PriceRange range = FilterMatch.priceRange(chip);
			List<Card> outside = FilterMatch.outsideRange(cards, Card::price, range);
			boolean byMrp = !outside.isEmpty()
					&& outside.stream().allMatch(c -> FilterMatch.mrpInsteadOfPrice(c.price(), c.mrp(), range));
			KnownBug.check(14, "price filter matches the MRP", byMrp,
					() -> assertTrue(outside.isEmpty(), where + (byMrp ? "filter matched the MRP, not the shown price; " : "")
							+ "cards priced outside " + range + ": " + outside + " (of " + cards.size() + " cards read)"));
			return;
		}
		String style = FilterMatch.styleCount(chip).isPresent() ? FilterMatch.styleName(chip) : chip;
		FilterMatch.styleCount(chip).ifPresent(count -> assertTrue(cards.size() <= count,
				where + cards.size() + " cards read, more than the chip's count " + count));
		listing.scrollToTop();
		List<Card> outOfStock = new ArrayList<>();
		int checked = 0;
		for (int i = 0; i < Math.min(PDP_OPENS, cards.size()) && checked < PDP_CHECKS; i++) {
			ProductScreen product = listing.openProduct(cards.get(i));
			if (product.isOutOfStock()) {
				outOfStock.add(cards.get(i));
				product.back();
				listing.waitLoaded();
				continue;
			}
			String title = product.title();
			Map<String, String> specs = product.specs();
			product.back();
			listing.waitLoaded();
			assertTrue(FilterMatch.specsCarry(specs.values(), style),
					where + "product #" + (i + 1) + " '" + title + "' details carry '" + style + "': " + specs);
			checked++;
		}
		assertTrue(checked > 0, where + "no in-stock product among the first " + outOfStock.size()
				+ " opened (an out-of-stock page shows no Product Details): " + outOfStock);
	}

	private static List<String> identities(List<Card> cards) {
		return cards.stream().map(Card::identity).toList();
	}
}
