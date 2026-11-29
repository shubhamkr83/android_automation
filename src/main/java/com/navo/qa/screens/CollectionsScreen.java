package com.navo.qa.screens;

import java.time.Duration;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;

import com.navo.qa.core.BaseScreen;

/**
 * Collections tab ({@code MyCollectionFragment}, {@code fragment_my_collection}): a grid of collection tiles with the
 * Saree / Kurti / ReadyMade toggles. Here the toggles only filter this screen; they do not change the saved choice.
 * No empty or error view: on failure the shimmer stays.
 */
public class CollectionsScreen extends BaseScreen {

	private static final By GRID = id("rvCollections");
	/** Tile image ({@code all_collection_layout}); it carries the tile's click handler. */
	private static final By TILE = descendant("rvCollections", "ivItem");
	private static final By KURTI = id("btnKurti");

	public CollectionsScreen waitLoaded() {
		visible(GRID);
		return this;
	}

	public boolean hasTiles() {
		return isShown(TILE, Duration.ofSeconds(20));
	}

	/** Taps Kurti; the grid clears and reloads. */
	public CollectionsScreen selectKurti() {
		tap(KURTI);
		return this;
	}

	public ProductListingScreen openFirstTile() {
		WebElement first = all(TILE).stream().filter(WebElement::isDisplayed).findFirst()
				.orElseThrow(() -> new IllegalStateException("No collection tile shown"));
		first.click();
		return new ProductListingScreen().waitLoaded();
	}
}
