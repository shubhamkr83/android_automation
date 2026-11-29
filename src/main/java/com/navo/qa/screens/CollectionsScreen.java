package com.navo.qa.screens;

import java.time.Duration;

import org.openqa.selenium.By;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;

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

	/**
	 * Taps Kurti and waits for the grid to reload: the old first tile must go stale. If the app re-binds the same
	 * view instead, that is accepted only when the tile's picture changed. Tiles are then shown, or this fails.
	 */
	public CollectionsScreen selectKurti() {
		WebElement oldTile = firstTile();
		String oldPicture = oldTile.getScreenshotAs(OutputType.BASE64);
		tap(KURTI);
		try {
			waitFor(Duration.ofSeconds(10)).until(ExpectedConditions.stalenessOf(oldTile));
		} catch (TimeoutException e) {
			if (oldPicture.equals(firstTile().getScreenshotAs(OutputType.BASE64))) {
				throw new IllegalStateException("Collection grid did not change after tapping Kurti", e);
			}
		}
		if (!hasTiles()) {
			throw new IllegalStateException("No collection tiles after tapping Kurti");
		}
		return this;
	}

	private WebElement firstTile() {
		return all(TILE).stream().filter(WebElement::isDisplayed).findFirst()
				.orElseThrow(() -> new IllegalStateException("No collection tile shown"));
	}

	public ProductListingScreen openFirstTile() {
		firstTile().click();
		return new ProductListingScreen().waitLoaded();
	}
}
