package com.navo.qa.screens;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;

import com.navo.qa.core.BaseScreen;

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
}
