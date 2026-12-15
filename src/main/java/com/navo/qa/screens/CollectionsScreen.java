package com.navo.qa.screens;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.openqa.selenium.By;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;

import com.navo.qa.core.BaseScreen;

/**
 * Collections tab ({@code MyCollectionFragment}, {@code fragment_my_collection}): a grid of collection tiles with the
 * Saree / Kurti / ReadyMade toggles. They start from the saved Home choice ({@code MyCollectionFragment.kt:70}, read in
 * {@code onCreate}, so on every tab open); tapping them here only filters this screen and does not change that choice.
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

	/**
	 * True once tiles show within 20 s. The in-app rating sheet (ENG-01) can pop up over the grid after launch and hide
	 * it; it is dismissed (Not Now) and the tiles waited for again.
	 */
	public boolean hasTiles() {
		if (waitForAny(Duration.ofSeconds(20), TILE, SystemDialogs.RATING_NOT_NOW)
				.filter(SystemDialogs.RATING_NOT_NOW::equals).isPresent()) {
			new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1));
		}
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

	/** The category toggles; waits for them, clearing the rating sheet if it covers them. */
	public CategoryToggles categoryToggles() {
		new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1));
		visible(KURTI);
		return new CategoryToggles();
	}

	public ProductListingScreen openFirstTile() {
		firstTile().click();
		return new ProductListingScreen().waitLoaded();
	}

	/** Collection name under the tile image ({@code all_collection_layout}). */
	private static final By TILE_TITLE = descendant("rvCollections", "tvTitle");

	/** Names of the tiles whose name lies between two fractions of the screen height. */
	private List<String> titlesBetween(double from, double to) {
		int height = driver.manage().window().getSize().height;
		List<String> titles = new ArrayList<>();
		for (WebElement title : all(TILE_TITLE)) {
			Rectangle r = title.getRect();
			double centre = (r.y + r.height / 2.0) / height;
			if (centre > from && centre < to) {
				titles.add(title.getText());
			}
		}
		return titles;
	}

	/** Tile names in the middle of the screen, read once two reads in a row agree (the grid stopped moving). */
	private List<String> settledTitles() {
		List<List<String>> last = new ArrayList<>();
		return waitFor().withMessage("Collection grid kept moving").until(d -> {
			List<String> now = titlesBetween(0.2, 0.7);
			boolean settled = !now.isEmpty() && !last.isEmpty() && last.get(0).equals(now);
			last.clear();
			last.add(now);
			return settled ? now : null;
		});
	}

	/**
	 * Scrolls the grid forward until the tiles shown at first have left the screen, and returns the names now in the
	 * middle of it. Empty if the grid is too short for that.
	 */
	public Optional<List<String>> scrollPastFirstTiles() {
		List<String> first = settledTitles();
		for (int i = 0; i < 4; i++) {
			new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1));
			dragListForward(GRID, 0.6);
			List<String> now = settledTitles();
			if (Collections.disjoint(titlesBetween(0, 1), first)) {
				return Optional.of(now);
			}
		}
		return Optional.empty();
	}

	/** True once every one of {@code titles} is on screen again, at any height. */
	public boolean showsTiles(List<String> titles, Duration within) {
		new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1));
		try {
			waitFor(within).until(d -> titlesBetween(0, 1).containsAll(titles));
			return true;
		} catch (TimeoutException e) {
			return false;
		}
	}

	/** Opens a tile in the middle of the screen without scrolling. */
	public ProductListingScreen openTileInView() {
		int height = driver.manage().window().getSize().height;
		WebElement tile = all(TILE).stream().filter(t -> {
			Rectangle r = t.getRect();
			double centre = (r.y + r.height / 2.0) / height;
			return centre > 0.2 && centre < 0.7;
		}).findFirst().orElseThrow(() -> new IllegalStateException("No collection tile in the middle of the screen"));
		tile.click();
		return new ProductListingScreen().waitLoaded();
	}
}
