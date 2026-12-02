package com.navo.qa.screens;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;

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
	 * shows as checked and the result cards on screen differ from before (the adapter is cleared and page 1 reloaded
	 * for that bucket). Returns the chip's label; fails if there is no such chip or the results do not change.
	 */
	public String selectFirstBucketChip() {
		visible(BUCKET_CHIP);
		WebElement chip = all(BUCKET_CHIP).stream()
				.filter(c -> c.isDisplayed() && !"true".equals(c.getAttribute("checked")))
				.filter(c -> !"More".equals(c.getText()) && !"Less".equals(c.getText())).findFirst()
				.orElseThrow(() -> new IllegalStateException("No unselected bucket chip above the results"));
		String label = chip.getText();
		List<String> before = visibleResultNames();
		log.info("Bucket chip '{}'; results before: {}", label, before);
		chip.click();
		By tapped = bucketChip(label);
		waitFor(RELOAD_TIMEOUT).withMessage("Bucket chip '" + label + "' not shown as selected")
				.until(d -> d.findElements(tapped).stream().anyMatch(c -> "true".equals(c.getAttribute("checked"))));
		waitFor(RELOAD_TIMEOUT).withMessage("Results unchanged after selecting bucket chip '" + label + "'")
				.until(d -> {
					List<String> now = visibleResultNames();
					return !now.isEmpty() && !now.equals(before);
				});
		return label;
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
