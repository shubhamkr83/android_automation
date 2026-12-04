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
	 * The product grid: the {@code rvCatalog} that holds cards. The value-prop strip above it reuses the id
	 * {@code rvCatalog} and comes first in the tree, so a plain id match finds the strip.
	 */
	private static final By LIST = By.xpath("//*[@resource-id='" + rid("rvCatalog") + "'][./*[@resource-id='"
			+ rid("clItem") + "']]");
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

		@Override
		public String toString() {
			return "'" + name + "' ₹" + price.toPlainString()
					+ mrp.map(m -> " (MRP ₹" + m.toPlainString() + ")").orElse("");
		}
	}

	/** Scroll step for {@link #collectCards}: under half the list, so every card is wholly on screen once. */
	private static final double COLLECT_STEP = 0.5;
	private static final int MAX_COLLECT_SCROLLS = 25;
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

	/**
	 * Taps Sort and waits for the sheet. The in-app rating sheet (ENG-01) can pop up over the listing at any time after
	 * launch and swallow the tap; it is dismissed (Not Now) and Sort tapped again.
	 */
	private void openSortSheet() {
		tap(LANDMARK);
		if (waitForAny(Duration.ofSeconds(10), SORT_TITLE, SystemDialogs.RATING_NOT_NOW)
				.filter(SystemDialogs.RATING_NOT_NOW::equals).isPresent()) {
			new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1));
			tap(LANDMARK);
		}
		visible(SORT_TITLE);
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
	 * Reads the list from where it is, scrolling forward, until {@code target} distinct cards are read or two scrolls
	 * in a row add none (the list's end). Only cards wholly inside the list with a name and a price count, so a card
	 * cut off at the bottom is read on a later screen and the result stays in list order. Cards are told apart by
	 * name and price.
	 */
	public List<Card> collectCards(int target) {
		List<Card> seen = new ArrayList<>();
		int stalls = 0;
		for (int i = 0; i <= MAX_COLLECT_SCROLLS && seen.size() < target && stalls < 2; i++) {
			if (i > 0) {
				dragListForward(LIST, COLLECT_STEP);
			}
			stalls = Ordering.appendNew(seen, wholeCardsOnScreen(), Card::label) == 0 ? stalls + 1 : 0;
		}
		return seen;
	}

	/** Cards wholly inside the list, top to bottom then left to right (the grid has two columns). */
	private List<Card> wholeCardsOnScreen() {
		Rectangle list = visible(LIST).getRect();
		int listBottom = list.y + list.height;
		List<WebElement> cards = all(PRODUCT);
		List<Rectangle> rects = new ArrayList<>();
		List<Integer> order = new ArrayList<>();
		for (int i = 0; i < cards.size(); i++) {
			rects.add(cards.get(i).getRect());
			order.add(i);
		}
		order.sort(Comparator.<Integer>comparingInt(i -> rects.get(i).y).thenComparingInt(i -> rects.get(i).x));
		List<Card> read = new ArrayList<>();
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
			read.add(new Card(name, BillMath.signedAmount(price),
					mrp.isEmpty() ? Optional.empty() : Optional.of(BillMath.signedAmount(mrp))));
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
		Rectangle bar = visible(LANDMARK).getRect();
		int barBottom = bar.y + bar.height;
		for (WebElement card : all(PRODUCT)) {
			List<WebElement> image = card.findElements(PRODUCT_IMAGE);
			if (!image.isEmpty() && image.get(0).getRect().y >= barBottom && image.get(0).getRect().height > 0) {
				image.get(0).click();
				return new ProductScreen().waitLoaded();
			}
		}
		throw new IllegalStateException("No product card below the Sort/Filters bar");
	}
}
