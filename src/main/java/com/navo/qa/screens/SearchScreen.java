package com.navo.qa.screens;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;

import com.navo.qa.config.Config;
import com.navo.qa.core.BaseScreen;

/**
 * Search ({@code SearchActivity} → {@code SearchParentFragment}, results in {@code SearchResultFragment}). Typing
 * more than 2 characters fetches results after a debounce; there is no "no results" view.
 */
public class SearchScreen extends BaseScreen {

	private static final By SEARCH_VIEW = id("searchView");
	/**
	 * The SearchView's own text field. AppCompat's SearchView uses a {@code SearchAutoComplete}, which UiAutomator
	 * reports as {@code android.widget.AutoCompleteTextView} (verified on device), so match either text-field class.
	 */
	private static final By QUERY_FIELD = By.xpath(
			"//*[@resource-id='" + Config.get().appPackage() + ":id/searchView']"
					+ "//*[@class='android.widget.AutoCompleteTextView' or @class='android.widget.EditText']");
	/** Product image of a result card ({@code search_result_item}); the card's own click handler opens the product. */
	private static final By RESULT_IMAGE = descendant("rvResult", "ivItem");

	/** Empty-state suggestions (recent-search chips, trending products); hidden while results show. */
	private static final By SUGGESTIONS = id("nsvSuggestions");
	/** Trending product card ({@code search_trending_product_item}); this build keeps the list hidden (GONE). */
	private static final By TRENDING_ITEM = children("rvTrendingSearches");
	/** Bucket chips above the results ({@code chip_search_filter}, no id; single selection). */
	private static final By BUCKET_CHIP = children("chipGroup");
	private static final By CHECKED_BUCKET_CHIP = By.xpath(
			"//*[@resource-id='" + Config.get().appPackage() + ":id/chipGroup']/*[@checked='true']");
	/** Recent-search card in the suggestions ({@code cardRecent}); hidden when there is no recent search. */
	private static final By RECENT_CARD = id("cardRecent");
	/** "Clear all" of the recent-search card: empties the device's search history ({@code SearchParentFragment.kt:272}). */
	private static final By CLEAR_RECENT = id("tvClearRecent");
	/** Label of any recent-search chip. */
	private static final By ANY_RECENT_LABEL = descendant("cgRecentSearches", "tvRecentQuery");
	/** Product name of a result card, to tell one result list from another. */
	private static final By RESULT_NAME = descendant("rvResult", "mtProductName");

	private static final Duration RELOAD_TIMEOUT = Duration.ofSeconds(20);

	public SearchScreen waitLoaded() {
		visible(SEARCH_VIEW);
		return this;
	}

	public SearchScreen search(String query) {
		type(QUERY_FIELD, query);
		return this;
	}

	/**
	 * Types {@code query} and waits until the app has taken it: its debounced listener (1 s,
	 * {@code SearchParentFragment} {@code DebouncingQueryTextListener}) hides the suggestions for any non-empty text,
	 * whether or not the results page then fetches ({@code SearchResultFragment} fetches only above 2 characters).
	 */
	public SearchScreen searchAndWaitTaken(String query) {
		search(query);
		waitGone(SUGGESTIONS);
		return this;
	}

	/** True if a result card shows within {@code within}; for checks that expect none. */
	public boolean showsResultWithin(Duration within) {
		return isShown(RESULT_IMAGE, within);
	}

	/** Text currently in the search box. */
	public String queryText() {
		return textOf(QUERY_FIELD);
	}

	/** Empties the search box: the app hides the results and shows the suggestions again (recent chips rebuilt). */
	public SearchScreen clearQuery() {
		visible(QUERY_FIELD).clear();
		hideKeyboard();
		visible(SUGGESTIONS);
		return this;
	}

	/** Label of the recent-search chip ({@code item_recent_search}) for {@code term}, inside {@code cgRecentSearches}. */
	private static By recentChip(String term) {
		return By.xpath("//*[@resource-id='" + Config.get().appPackage() + ":id/cgRecentSearches']"
				+ "//*[@resource-id='" + Config.get().appPackage() + ":id/tvRecentQuery' and @text="
				+ xpathLiteral(term) + "]");
	}

	public boolean hasRecentChip(String term) {
		return isShown(recentChip(term), Duration.ofSeconds(10));
	}

	/**
	 * Taps the remove icon ({@code ivRecentRemove}) of the recent chip for {@code term}; the app deletes the term and
	 * rebuilds the chips ({@code SearchParentFragment.kt:298-301}). Fails if the chip is still shown 10 s later.
	 */
	public SearchScreen removeRecentChip(String term) {
		tap(By.xpath("//*[@resource-id='" + Config.get().appPackage() + ":id/chipRecentRoot'][.//*[@resource-id='"
				+ Config.get().appPackage() + ":id/tvRecentQuery' and @text=" + xpathLiteral(term) + "]]//*[@resource-id='"
				+ Config.get().appPackage() + ":id/ivRecentRemove']"));
		if (!isGoneWithin(recentChip(term), Duration.ofSeconds(10))) {
			throw new IllegalStateException("Recent chip '" + term + "' still shown after tapping its remove icon");
		}
		return this;
	}

	/** Taps "Clear all" of the recent searches and waits for the recent card to hide (no recents left). */
	public SearchScreen clearRecentSearches() {
		tap(CLEAR_RECENT);
		waitGone(RECENT_CARD);
		return this;
	}

	/** Labels of the recent-search chips, in the app's order (newest first); empty when there are none. */
	public List<String> recentSearches() {
		List<String> terms = new ArrayList<>();
		for (WebElement label : all(ANY_RECENT_LABEL)) {
			terms.add(label.getText());
		}
		return terms;
	}

	/** True when no recent-search chip is shown. */
	public boolean showsNoRecentChip() {
		return isGoneWithin(ANY_RECENT_LABEL, Duration.ofSeconds(5));
	}

	/** True when the search box is shown within 5 s: the app is still on the search screen. */
	public boolean isOpen() {
		return isShown(SEARCH_VIEW, Duration.ofSeconds(5));
	}

	/**
	 * Taps the recent-search chip for {@code term} (its label; the chip root {@code chipRecentRoot} handles the tap,
	 * the remove icon sits at its end). The app refills the box with the term and searches again.
	 */
	public SearchScreen tapRecentChip(String term) {
		tap(recentChip(term));
		return this;
	}

	/** True when the suggestions show a trending product. This build hides the trending list, so usually false. */
	public boolean hasTrending() {
		return isShown(TRENDING_ITEM, Duration.ofSeconds(5));
	}

	/** Opens the first trending product on screen. */
	public ProductScreen openFirstTrending() {
		all(TRENDING_ITEM).stream().filter(WebElement::isDisplayed).findFirst()
				.orElseThrow(() -> new IllegalStateException("No trending product shown")).click();
		return new ProductScreen().waitLoaded();
	}

	/** Product names of the result cards on screen, top to bottom. */
	public List<String> visibleResultNames() {
		List<String> names = new ArrayList<>();
		for (WebElement name : all(RESULT_NAME)) {
			if (name.isDisplayed()) {
				names.add(name.getText());
			}
		}
		return names;
	}

	/** The bucket chip with this label. */
	private static By bucketChip(String label) {
		return By.xpath("//*[@resource-id='" + Config.get().appPackage() + ":id/chipGroup']/*[@text="
				+ xpathLiteral(label) + "]");
	}

	/**
	 * Taps the first unselected bucket chip on screen (skipping the app's "More" / "Less" toggles) and waits until it
	 * shows as checked and the result grid has reloaded (the old cards gone, new ones shown: the adapter is cleared and
	 * page 1 loaded for that bucket). Returns the chip's label; fails if there is no such chip or no reload.
	 */
	public String selectFirstBucketChip() {
		WebElement chip = firstUncheckedBucketChip();
		String label = chip.getText();
		List<String> before = visibleResultNames();
		WebElement firstCard = all(RESULT_NAME).stream().filter(WebElement::isDisplayed).findFirst()
				.orElseThrow(() -> new IllegalStateException("No result card before selecting bucket chip '" + label + "'"));
		log.info("Bucket chip '{}'; results before: {}", label, before);
		chip.click();
		waitChipChecked(label, true);
		// The app clears the grid and loads page 1 for the bucket. The new cards can show the same products
		// (seen on device 2026-12-15: 'Fancy Saree' for "saree"), so wait for the old cards to go, then new ones.
		waitFor(RELOAD_TIMEOUT).withMessage("Results not reloaded after selecting bucket chip '" + label + "'")
				.until(ExpectedConditions.stalenessOf(firstCard));
		waitFor(RELOAD_TIMEOUT).withMessage("No results after selecting bucket chip '" + label + "'")
				.until(d -> !visibleResultNames().isEmpty());
		return label;
	}

	/**
	 * Taps the first unselected bucket chip (not "More" / "Less") and waits until it shows as checked; unlike
	 * {@link #selectFirstBucketChip()} it does not require the result cards to change. Returns the chip's label.
	 */
	public String checkFirstBucketChip() {
		WebElement chip = firstUncheckedBucketChip();
		String label = chip.getText();
		chip.click();
		waitChipChecked(label, true);
		return label;
	}

	/** Taps the selected bucket chip {@code label} again and waits until it shows as unchecked (single selection). */
	public SearchScreen uncheckBucketChip(String label) {
		tap(bucketChip(label));
		waitChipChecked(label, false);
		return this;
	}

	private WebElement firstUncheckedBucketChip() {
		visible(BUCKET_CHIP);
		return all(BUCKET_CHIP).stream().filter(c -> c.isDisplayed() && !"true".equals(c.getAttribute("checked")))
				.filter(c -> !"More".equals(c.getText()) && !"Less".equals(c.getText())).findFirst()
				.orElseThrow(() -> new IllegalStateException("No unselected bucket chip above the results"));
	}

	private void waitChipChecked(String label, boolean checked) {
		By chip = bucketChip(label);
		waitFor(RELOAD_TIMEOUT)
				.withMessage("Bucket chip '" + label + "' not shown as " + (checked ? "selected" : "unselected"))
				.until(d -> d.findElements(chip).stream()
						.anyMatch(c -> String.valueOf(checked).equals(c.getAttribute("checked"))));
	}

	/** Labels of the bucket chips currently checked (on screen). */
	public List<String> selectedBucketChips() {
		List<String> labels = new ArrayList<>();
		for (WebElement chip : all(CHECKED_BUCKET_CHIP)) {
			labels.add(chip.getText());
		}
		return labels;
	}

	/** XPath string literal for {@code s}, quoted so that an apostrophe in a label or query does not break it. */
	private static String xpathLiteral(String s) {
		return s.contains("'") ? "\"" + s + "\"" : "'" + s + "'";
	}

	/** True once at least one result card is shown. */
	public boolean hasResults() {
		return isShown(RESULT_IMAGE, Duration.ofSeconds(20));
	}

	/** Waits for the results list to be filled again (e.g. after Back from a product); fails if it is not. */
	public SearchScreen waitResults() {
		if (!hasResults()) {
			throw new IllegalStateException("Search results did not show (again)");
		}
		return this;
	}

	/** Scrolls the results list forward by about half a screen. */
	public void scrollResults() {
		swipe(Direction.UP);
	}

	/** Result cards currently on screen. */
	public int visibleResultCount() {
		return (int) all(RESULT_IMAGE).stream().filter(WebElement::isDisplayed).count();
	}

	/** Opens the {@code index}-th result card on screen (0-based). */
	public ProductScreen openResult(int index) {
		WebElement card = all(RESULT_IMAGE).stream().filter(WebElement::isDisplayed).skip(index).findFirst()
				.orElseThrow(() -> new IllegalStateException("No search result #" + index + " on screen"));
		card.click();
		return new ProductScreen().waitLoaded();
	}

	public ProductScreen openFirstResult() {
		WebElement first = all(RESULT_IMAGE).stream().filter(WebElement::isDisplayed).findFirst()
				.orElseThrow(() -> new IllegalStateException("No search result shown"));
		first.click();
		return new ProductScreen().waitLoaded();
	}
}
