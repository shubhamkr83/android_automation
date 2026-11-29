package com.navo.qa.screens;

import java.time.Duration;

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

	public SearchScreen waitLoaded() {
		visible(SEARCH_VIEW);
		return this;
	}

	public SearchScreen search(String query) {
		type(QUERY_FIELD, query);
		return this;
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
