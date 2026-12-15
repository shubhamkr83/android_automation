package com.navo.qa.screens;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import javax.imageio.ImageIO;

import org.openqa.selenium.By;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;

import com.navo.qa.core.BaseScreen;
import com.navo.qa.core.BillMath;
import com.navo.qa.core.Ordering;
import com.navo.qa.core.Pixels;

/**
 * Product listing: a collection ({@code NewCollectionFragment}, {@code fragment_new_catalog}) or a product's listing
 * ({@code NewProductFragment}, {@code fragment_new_product}). Both layouts share these ids.
 *
 * <p>Sort ({@code SortBottomSheetFragment}, {@code sort_bottomsheet_fragment}) and filter
 * ({@code FilterBottomDialogSheetFragment}, {@code filter_bottomsheet_fragment}) only take effect on their
 * {@code mbApply}; the listing then clears and reloads page 1 and shows {@code ivAppliedSort} /
 * {@code ivAppliedFilters} next to the buttons. Nothing here is persisted or sent beyond the listing query.
 */
public class ProductListingScreen extends BaseScreen {

	/**
	 * Sort button; only these two listing layouts have it. ({@code llSort} is a plain layout drawn over it that
	 * UiAutomator leaves out of the tree, verified on device.)
	 */
	static final By LANDMARK = id("mbSort");
	private static final By FILTERS = id("mbFilters");
	/** Product cards ({@code new_catalog_item_view}) of {@code CatalogPageAdapter}. */
	private static final By PRODUCT = child("rvCatalog", "clItem");
	private static final By PRODUCT_NAME = id("mtProductName");
	private static final By PRODUCT_PRICE = id("mtPrice");
	private static final By EMPTY = id("emptyStateContainer");
	/**
	 * The product grid: the outermost {@code rvCatalog}. The value-prop strip ({@code scrolling_text_marquee}, the
	 * adapter's {@code VIEW_TYPE_SCROLL} row) is a row INSIDE the grid and reuses the id {@code rvCatalog}, so it is a
	 * descendant of the grid; the grid is the one with no {@code rvCatalog} ancestor. That holds with no card on screen
	 * too (after a filter the list reloads at the old scroll offset, which can show only inline video rows or the
	 * "Similar Collections" footer, seen on device).
	 */
	private static final By LIST = By.xpath("//*[@resource-id='" + rid("rvCatalog") + "'][not(ancestor::*[@resource-id='"
			+ rid("rvCatalog") + "'])]");
	/**
	 * The list's last row: "Similar Collections" ({@code seller_cart_item}: {@code tvTopic} over a row of collection
	 * tiles). The same layout also shows mid-list with other topics, so the text tells the footer apart.
	 */
	private static final By LIST_END = By.xpath("//*[@resource-id='" + rid("tvTopic")
			+ "'][@text='Similar Collections']");
	/** Pre-discount price, shown struck through beside {@code mtPrice} only on discounted cards. */
	private static final By PRODUCT_MRP = id("mtOldPrice");
	private static final By PRODUCT_IMAGE = id("ivItem");
	private static final By TITLE = id("tvTitle");
	private static final By SORT_CLOSE = id("ivClose");

	/** Sort sheet: title, "Price low to high" label (clickable), apply. */
	private static final By SORT_TITLE = id("tvSort");
	private static final By SORT_LOW_TO_HIGH = id("tvlowToHigh");
	/** Filter sheet: title, price chips and style chips ({@code custom_chip}, no id), apply. */
	private static final By FILTER_TITLE = id("tvFilters");
	private static final By PRICE_CHIP = children("chipgroupPrice");
	private static final By STYLE_CHIP = children("chipgroup");
	/** "Apply" of whichever sheet is open (both sheets use {@code mbApply}; only one is shown at a time). */
	private static final By SHEET_APPLY = id("mbApply");
	private static final By SORT_APPLIED = id("ivAppliedSort");
	private static final By FILTER_APPLIED = id("ivAppliedFilters");
	/** Filter sheet's "Clear All": resets every filter and closes the sheet. */
	private static final By FILTER_CLEAR = id("tvClear");

	private static final Duration RELOAD_TIMEOUT = Duration.ofSeconds(20);

	public ProductListingScreen waitLoaded() {
		visible(LANDMARK);
		return this;
	}

	/** True once the listing shows a product card or its empty state (it has no error view). */
	public boolean hasContent() {
		return waitForAny(RELOAD_TIMEOUT, PRODUCT, EMPTY).isPresent();
	}

	public boolean hasProducts() {
		return isShown(PRODUCT, RELOAD_TIMEOUT);
	}

	/** Name and price of each product card on screen, top to bottom: tells one ordering from another. */
	public List<String> visibleCards() {
		List<String> cards = new ArrayList<>();
		for (WebElement card : all(PRODUCT)) {
			if (card.isDisplayed()) {
				cards.add(textIn(card, PRODUCT_NAME) + " | " + textIn(card, PRODUCT_PRICE));
			}
		}
		return cards;
	}

	private static String textIn(WebElement card, By locator) {
		List<WebElement> found = card.findElements(locator);
		return found.isEmpty() ? "" : found.get(0).getText();
	}

	/**
	 * Opens the sort sheet, picks "Price low to high" and applies it. Waits until the cards on screen differ from
	 * {@code before} (the adapter is cleared and page 1 reloaded); fails if they do not.
	 */
	public ProductListingScreen sortLowToHigh(List<String> before) {
		tap(LANDMARK);
		visible(SORT_TITLE);
		tap(SORT_LOW_TO_HIGH);
		tap(SHEET_APPLY);
		waitGone(SORT_TITLE);
		waitFor(RELOAD_TIMEOUT).withMessage("Listing order unchanged after sorting by price low to high")
				.until(d -> {
					List<String> now = visibleCards();
					return !now.isEmpty() && !now.equals(before);
				});
		return this;
	}

	public boolean showsSortApplied() {
		return isShown(SORT_APPLIED, Duration.ofSeconds(10));
	}

	/**
	 * Opens the filter sheet, selects its first price chip (else its first style chip) and applies it. Fails if the
	 * sheet offers no chip.
	 */
	public ProductListingScreen applyFirstFilter() {
		tap(FILTERS);
		visible(FILTER_TITLE);
		By chip = waitForAny(Duration.ofSeconds(5), PRICE_CHIP, STYLE_CHIP)
				.orElseThrow(() -> new IllegalStateException("Filter sheet offers no price or style chip"));
		tap(chip);
		tap(SHEET_APPLY);
		waitGone(FILTER_TITLE);
		return this;
	}

	public boolean showsFilterApplied() {
		return isShown(FILTER_APPLIED, Duration.ofSeconds(10));
	}

	/** Opens the first product card on screen. */
	public ProductScreen openFirstProduct() {
		all(PRODUCT).stream().filter(WebElement::isDisplayed).findFirst()
				.orElseThrow(() -> new IllegalStateException("No product card in the listing")).click();
		return new ProductScreen().waitLoaded();
	}

	/**
	 * Options of the sort sheet as the device build shows them, top to bottom. The listing opens with
	 * {@code new_and_popular} when no sort is passed ({@code NewCollectionFragment} / {@code NewProductFragment}), so
	 * New and Popular is the default order. The sheet offers no discount option.
	 */
	public enum SortOption {
		NEW_AND_POPULAR("New and Popular", "tvPopularNew", "ivPopularNew", null),
		POPULAR("Popular", "tvPopular", "ivPopular", null),
		NEW_ARRIVALS("New Arrivals", "tvNewArrivals", "ivnewArrivals", null),
		PRICE_LOW_TO_HIGH("Price (Low to High)", "tvlowToHigh", "ivlth", Comparator.comparing(Card::price)),
		PRICE_HIGH_TO_LOW("Price (High to Low)", "tvHightTolow", "ivhtl",
				Comparator.comparing(Card::price).reversed());

		public final String label;
		final By option;
		final By radio;
		private final Comparator<Card> shownOrder;

		SortOption(String label, String optionId, String radioId, Comparator<Card> shownOrder) {
			this.label = label;
			this.option = id(optionId);
			this.radio = id(radioId);
			this.shownOrder = shownOrder;
		}

		/** The order the cards must show, when it is visible on them (price); empty for newest / popularity. */
		public Optional<Comparator<Card>> shownOrder() {
			return Optional.ofNullable(shownOrder);
		}

		public boolean isDefault() {
			return this == NEW_AND_POPULAR;
		}

		@Override
		public String toString() {
			return label;
		}
	}

	/** One product card as shown: name, price ({@code mtPrice}) and, on discounted cards, the struck-out MRP. */
	public record Card(String name, BigDecimal price, Optional<BigDecimal> mrp) {
		/** Same text {@link ProductListingScreen#visibleCards()} gives for this card. */
		public String label() {
			return name + " | ₹" + price.toPlainString();
		}

		/** Everything the card shows about the product: name, price and MRP. */
		public String identity() {
			return label() + mrp.map(m -> " | MRP ₹" + m.toPlainString()).orElse("");
		}

		@Override
		public String toString() {
			return "'" + name + "' ₹" + price.toPlainString()
					+ mrp.map(m -> " (MRP ₹" + m.toPlainString() + ")").orElse("");
		}
	}

	/** Scroll step for {@link #collectCards}: under half the list, so every card is wholly on screen once. */
	private static final double COLLECT_STEP = 0.5;
	private static final int MAX_COLLECT_SCROLLS = 25;
	/** Drag back for {@link #openProduct}: brings a card out from under the Sort/Filters bar. */
	private static final double UNCOVER_STEP = 0.25;
	/** A radio drawn selected (orange disc) is far darker than the white unselected ones (seen on device). */
	private static final double RADIO_SELECTED_MARGIN = 15;

	/** Listing title in the toolbar (collection or product name). */
	public String title() {
		return textOf(TITLE);
	}

	/**
	 * Opens the sort sheet, picks {@code option} and applies it. Unless it is the default order, waits up to
	 * {@code RELOAD_TIMEOUT} for the cards on screen to differ from {@code before} (the list reloads page 1); the
	 * caller asserts the order. Then waits for the cards on screen to settle.
	 */
	public ProductListingScreen applySort(SortOption option, List<String> before) {
		openSortSheet();
		tap(option.option);
		tap(SHEET_APPLY);
		waitGone(SORT_TITLE);
		if (!option.isDefault()) {
			log.info("Cards on screen changed after sorting by {}: {}", option, cardsChangeFrom(before));
		}
		settledCards();
		return this;
	}

	/** Taps Sort and waits for the sheet (see {@link #openSheet}). */
	private void openSortSheet() {
		openSheet(LANDMARK, SORT_TITLE);
	}

	/**
	 * Taps {@code button} and waits for the sheet titled {@code title}. The in-app rating sheet (ENG-01) can pop up
	 * over the listing at any time after launch and swallow the tap; it is dismissed (Not Now) and the button tapped
	 * again.
	 */
	private void openSheet(By button, By title) {
		tap(button);
		if (waitForAny(Duration.ofSeconds(10), title, SystemDialogs.RATING_NOT_NOW)
				.filter(SystemDialogs.RATING_NOT_NOW::equals).isPresent()) {
			new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1));
			tap(button);
		}
		visible(title);
	}

	/**
	 * Cards on screen; when none show because the in-app rating sheet covers the listing (ENG-01), dismisses it (Not
	 * Now) and returns none, so the caller's wait reads again.
	 */
	private List<String> cardsUnlessRatingSheet() {
		List<String> now = visibleCards();
		if (now.isEmpty()) {
			new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1));
		}
		return now;
	}

	/** True once the cards on screen differ from {@code before} within {@code RELOAD_TIMEOUT}; false if they do not. */
	private boolean cardsChangeFrom(List<String> before) {
		try {
			waitFor(RELOAD_TIMEOUT).until(d -> {
				List<String> now = cardsUnlessRatingSheet();
				return !now.isEmpty() && !now.equals(before);
			});
			return true;
		} catch (TimeoutException e) {
			return false;
		}
	}

	/** Cards on screen once two reads a second apart agree (the list stopped reloading); fails if none show. */
	public List<String> settledCards() {
		List<List<String>> last = new ArrayList<>(List.of(List.of()));
		return waitFor(RELOAD_TIMEOUT).withMessage("Listing cards did not settle").pollingEvery(Duration.ofSeconds(1))
				.until(d -> {
					List<String> now = cardsUnlessRatingSheet();
					boolean stable = !now.isEmpty() && now.equals(last.get(0));
					last.set(0, now);
					return stable ? now : null;
				});
	}

	/**
	 * Reads the list from where it is, scrolling forward, until {@code target} cards are read or two scrolls
	 * in a row add none (the list's end), and returns at most the first {@code target} (a screen read can overshoot).
	 * Only cards wholly inside the list with a name and a price count, so a card cut off at the bottom is read on a
	 * later screen and the result stays in list order. Cards are told apart by
	 * name, price and MRP; two such twins in the list are both kept (screens are merged at their overlap, see
	 * {@link Ordering#appendAfterOverlap}). Each screen is read again if the list re-renders under the read. Stops at
	 * the "Similar Collections" footer (the list's last row): dragging on its collection tiles once the list cannot
	 * scroll further opened another page (seen on device).
	 */
	public List<Card> collectCards(int target) {
		List<Card> seen = new ArrayList<>();
		int stalls = 0;
		for (int i = 0; i <= MAX_COLLECT_SCROLLS && seen.size() < target && stalls < 2; i++) {
			if (i > 0) {
				dragListForward(LIST, COLLECT_STEP);
			}
			List<Card> screen = waitFor().until(d -> wholeCardsOnScreen());
			stalls = Ordering.appendAfterOverlap(seen, screen, Card::identity) == 0 ? stalls + 1 : 0;
			if (isPresent(LIST_END)) {
				break;
			}
		}
		return seen.size() > target ? new ArrayList<>(seen.subList(0, target)) : seen;
	}

	/**
	 * Cards wholly inside the list, top to bottom then left to right (the grid has two columns); null while the list is
	 * hidden (see {@link #wholeCardViews()}), so the caller's wait reads again.
	 */
	private List<Card> wholeCardsOnScreen() {
		List<CardView> views = wholeCardViews();
		return views == null ? null : views.stream().map(CardView::card).toList();
	}

	/** A card as read and the view it was read from. */
	private record CardView(Card card, WebElement view) {
	}

	/**
	 * {@link #wholeCardsOnScreen()} with each card's view. Null when no list shows: the in-app rating sheet (ENG-01) can
	 * pop up over the listing at any moment and hides its views (seen on device mid-read); it is dismissed (Not Now).
	 */
	private List<CardView> wholeCardViews() {
		List<WebElement> lists = all(LIST);
		if (lists.isEmpty()) {
			new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1));
			return null;
		}
		Rectangle list = lists.get(0).getRect();
		int listBottom = list.y + list.height;
		List<WebElement> cards = all(PRODUCT);
		List<Rectangle> rects = new ArrayList<>();
		List<Integer> order = new ArrayList<>();
		for (int i = 0; i < cards.size(); i++) {
			rects.add(cards.get(i).getRect());
			order.add(i);
		}
		order.sort(Comparator.<Integer>comparingInt(i -> rects.get(i).y).thenComparingInt(i -> rects.get(i).x));
		List<CardView> read = new ArrayList<>();
		for (int i : order) {
			Rectangle r = rects.get(i);
			if (r.y + r.height >= listBottom) {
				continue; // cut off at the bottom (bounds are clipped): read it whole on a later screen
			}
			WebElement card = cards.get(i);
			String name = textIn(card, PRODUCT_NAME);
			String price = textIn(card, PRODUCT_PRICE);
			if (name.isEmpty() || price.isEmpty()) {
				continue;
			}
			String mrp = textIn(card, PRODUCT_MRP);
			read.add(new CardView(new Card(name, BillMath.signedAmount(price),
					mrp.isEmpty() ? Optional.empty() : Optional.of(BillMath.signedAmount(mrp))), card));
		}
		return read;
	}

	/**
	 * Opens the sort sheet and returns the option whose radio is drawn selected (the app sets no {@code selected}
	 * attribute; it swaps the radio's background), or empty if none clearly is. Closes the sheet without applying.
	 */
	public Optional<SortOption> selectedSort() {
		openSortSheet();
		SortOption[] options = SortOption.values();
		Rectangle[] rects = new Rectangle[options.length];
		for (int i = 0; i < options.length; i++) {
			rects[i] = visible(options[i].radio).getRect();
		}
		BufferedImage screen = screenshot();
		double[] luminance = new double[options.length];
		for (int i = 0; i < options.length; i++) {
			luminance[i] = Pixels.meanLuminance(crop(screen, rects[i]));
		}
		int darkest = Pixels.darkestIndex(luminance, RADIO_SELECTED_MARGIN);
		log.info("Sort radio brightness {} -> {}", Arrays.toString(luminance), darkest);
		tap(SORT_CLOSE);
		waitGone(SORT_TITLE);
		return darkest < 0 ? Optional.empty() : Optional.of(options[darkest]);
	}

	private BufferedImage screenshot() {
		try {
			return ImageIO.read(new ByteArrayInputStream(driver.getScreenshotAs(OutputType.BYTES)));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static BufferedImage crop(BufferedImage image, Rectangle r) {
		int x = Math.max(0, r.x), y = Math.max(0, r.y);
		int w = Math.min(r.width, image.getWidth() - x), h = Math.min(r.height, image.getHeight() - y);
		return image.getSubimage(x, y, w, h);
	}

	/**
	 * Opens the first product whose picture starts below the Sort/Filters bar: the bar is drawn over the top of the
	 * list, so a card scrolled up under it cannot be tapped.
	 */
	public ProductScreen openProductBelowHeader() {
		for (WebElement card : all(PRODUCT)) {
			List<WebElement> image = card.findElements(PRODUCT_IMAGE);
			if (!image.isEmpty() && isBelowHeader(image.get(0))) {
				image.get(0).click();
				return new ProductScreen().waitLoaded();
			}
		}
		throw new IllegalStateException("No product card below the Sort/Filters bar");
	}

	/** True when {@code image} (a card's picture) starts below the Sort/Filters bar and shows, so a tap reaches it. */
	private boolean isBelowHeader(WebElement image) {
		Rectangle bar = visible(LANDMARK).getRect();
		Rectangle r = image.getRect();
		return r.y >= bar.y + bar.height && r.height > 0;
	}

	// ---- Filter sheet (LIST-02 / LIST-03) ----

	/**
	 * Groups of the filter sheet as the device build shows them: Style chips (multi-select, {@code "v-neck (498)"},
	 * the count being the products carrying the style) and Price chips (single-select ranges, {@code "1250-1500"}).
	 */
	public enum FilterType {
		STYLE("Style", STYLE_CHIP), PRICE("Price", PRICE_CHIP);

		public final String label;
		final By chips;

		FilterType(String label, By chips) {
			this.label = label;
			this.chips = chips;
		}

		@Override
		public String toString() {
			return label;
		}
	}

	/** Opens the filter sheet, reads the chip texts of {@code type} in sheet order and closes it without applying. */
	public List<String> filterChips(FilterType type) {
		openSheet(FILTERS, FILTER_TITLE);
		List<String> chips = new ArrayList<>();
		for (WebElement chip : all(type.chips)) {
			chips.add(chip.getText());
		}
		closeFilterSheet();
		return chips;
	}

	/** Opens the filter sheet and returns the texts of the chips shown selected, Style first; closes it unapplied. */
	public List<String> selectedFilterChips() {
		openSheet(FILTERS, FILTER_TITLE);
		List<String> selected = checkedChips();
		closeFilterSheet();
		return selected;
	}

	private List<String> checkedChips() {
		List<String> checked = new ArrayList<>();
		for (FilterType type : FilterType.values()) {
			for (WebElement chip : all(type.chips)) {
				if (Boolean.parseBoolean(chip.getAttribute("checked"))) {
					checked.add(chip.getText());
				}
			}
		}
		return checked;
	}

	/**
	 * Opens the filter sheet, makes {@code wanted} (chip texts of either group) exactly the selected chips, applies
	 * and waits for the list to reload (see {@link #waitReloaded}). The sheet opens with the listing's current filters
	 * selected, so chips not wanted are tapped off. Fails if the sheet does not end up with exactly {@code wanted}.
	 */
	public ProductListingScreen applyFilters(List<String> wanted, List<String> before) {
		openSheet(FILTERS, FILTER_TITLE);
		List<String> checked = checkedChips();
		for (FilterType type : FilterType.values()) {
			for (WebElement chip : all(type.chips)) {
				String text = chip.getText();
				if (checked.contains(text) != wanted.contains(text)) {
					chip.click();
				}
			}
		}
		List<String> now = checkedChips();
		if (!(now.containsAll(wanted) && wanted.containsAll(now))) {
			throw new IllegalStateException("Filter sheet selected " + now + " instead of " + wanted);
		}
		tap(SHEET_APPLY);
		waitGone(FILTER_TITLE);
		waitReloaded(before);
		return this;
	}

	/** Opens the filter sheet, taps Clear All (it closes the sheet) and waits for the list to reload. */
	public ProductListingScreen clearFilters(List<String> before) {
		openSheet(FILTERS, FILTER_TITLE);
		tap(FILTER_CLEAR);
		waitGone(FILTER_TITLE);
		waitReloaded(before);
		return this;
	}

	/**
	 * Opens the filter sheet, taps its first Price chip (else its first Style chip), waits for it to show selected and
	 * closes the sheet with {@code ivClose}, which only dismisses it ({@code FilterBottomDialogSheetFragment.kt:57-58}).
	 * Returns the chip's text. Fails if the sheet offers no chip or the chip does not show selected.
	 */
	public String pickFilterChipAndClose() {
		openSheet(FILTERS, FILTER_TITLE);
		By chips = waitForAny(Duration.ofSeconds(5), PRICE_CHIP, STYLE_CHIP)
				.orElseThrow(() -> new IllegalStateException("Filter sheet offers no price or style chip"));
		WebElement chip = all(chips).get(0);
		String text = chip.getText();
		chip.click();
		waitFor().withMessage("Filter chip '" + text + "' not shown as selected")
				.until(d -> checkedChips().contains(text));
		closeFilterSheet();
		return text;
	}

	private void closeFilterSheet() {
		tap(SORT_CLOSE); // both sheets close with ivClose
		waitGone(FILTER_TITLE);
	}

	/**
	 * After a filter change: waits up to {@code RELOAD_TIMEOUT} for the empty state or for cards on screen that differ
	 * from {@code before} (the adapter is cleared and page 1 reloaded), then for the cards to settle if any show. A
	 * filter that leaves the first cards unchanged only costs the timeout; the caller asserts what it needs.
	 */
	private void waitReloaded(List<String> before) {
		try {
			waitFor(RELOAD_TIMEOUT).until(d -> {
				List<String> now = cardsUnlessRatingSheet();
				return (!now.isEmpty() && !now.equals(before)) || isPresent(EMPTY);
			});
		} catch (TimeoutException e) {
			log.info("Cards on screen unchanged after the filter change: {}", before);
		}
		if (!isPresent(EMPTY)) {
			settledCards();
		}
	}

	/** True when the filter-applied dot has gone within 10 s. */
	public boolean filterAppliedGone() {
		return isGoneWithin(FILTER_APPLIED, Duration.ofSeconds(10));
	}

	/** True when the listing's empty state shows within {@code RELOAD_TIMEOUT}. */
	public boolean showsEmptyState() {
		return isShown(EMPTY, RELOAD_TIMEOUT);
	}

	/**
	 * Scrolls the list back to its start: drags it back until the cards on screen stop changing. Each read waits for
	 * at least one card (an empty read, e.g. mid re-render or under the rating sheet, never counts as the top) and
	 * fails if none shows.
	 */
	public ProductListingScreen scrollToTop() {
		List<String> last = someCards();
		for (int i = 0; i < MAX_COLLECT_SCROLLS; i++) {
			dragListBackward(LIST, 0.6);
			List<String> now = someCards();
			if (now.equals(last)) {
				break;
			}
			last = now;
		}
		return this;
	}

	/** Cards on screen once at least one shows (see {@link #cardsUnlessRatingSheet}); fails if none does. */
	private List<String> someCards() {
		return waitFor().withMessage("No product card on screen while scrolling the listing to its top").until(d -> {
			List<String> now = cardsUnlessRatingSheet();
			return now.isEmpty() ? null : now;
		});
	}

	/**
	 * {@link #scrollToTop}, then {@link #collectCards}: a reload after a filter change may keep the old scroll offset,
	 * so filtered lists are read from here.
	 */
	public List<Card> collectFromTop(int target) {
		return scrollToTop().collectCards(target);
	}

	/**
	 * Opens the product of {@code card}, a card {@link #collectCards} read: looks for it among the whole cards on
	 * screen, scrolling forward until it shows, and taps its picture. Cards are opened in list order, so the search goes
	 * forward from where the list is (a product page's Back returns to the same offset). A card found with its picture
	 * under the Sort/Filters bar (see {@link #openProductBelowHeader}) is brought down with a short drag back first.
	 */
	public ProductScreen openProduct(Card card) {
		boolean forward = false;
		for (int i = 0; i <= MAX_COLLECT_SCROLLS; i++) {
			if (forward) {
				dragListForward(LIST, COLLECT_STEP);
			}
			Optional<WebElement> found = waitFor().until(d -> wholeCardViews()).stream()
					.filter(v -> v.card().identity().equals(card.identity())).map(CardView::view).findFirst();
			if (found.isPresent()) {
				WebElement image = found.get().findElement(PRODUCT_IMAGE);
				if (isBelowHeader(image)) {
					image.click();
					return new ProductScreen().waitLoaded();
				}
				dragListBackward(LIST, UNCOVER_STEP);
				forward = false;
				continue;
			}
			if (isPresent(LIST_END)) {
				break;
			}
			forward = true;
		}
		throw new IllegalStateException("Card " + card + " not found scrolling forward to the list's end");
	}
}
