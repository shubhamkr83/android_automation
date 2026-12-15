package com.navo.qa.screens;

import java.time.Duration;
import java.util.Optional;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebElement;

import com.navo.qa.core.BaseScreen;

/**
 * TV tab ({@code VideoPageFragment}, {@code video_page_fragment}): a vertical pager of videos
 * ({@code VideoViewFragment}, {@code video_view_fragment}), full screen with the bottom bar hidden. A video's
 * products show in {@code rvProduct} only when the video has products.
 */
public class TvScreen extends BaseScreen {

	public enum Destination {
		LISTING, PRODUCT
	}

	private static final By PAGER = id("view_pager_stories");
	/** The current video's player view; each pager page is its own view, so its element changes per video. */
	private static final By PLAYER = id("player_view_story");
	/** Product image ({@code video_bottom_products_item}) in the current video's product strip. */
	private static final By PRODUCT_IMAGE = descendant("rvProduct", "ivImage");
	private static final By BACK = id("mbBack");
	private static final By KURTI = id("btnKurti");

	private static final int MAX_VIDEOS_FOR_PRODUCT = 5;
	/**
	 * First-video swipe hint ({@code VideoPageFragment.showTutorial}, a looping Lottie): shown at position 0 while
	 * {@code isFirstVideoSession} is false, i.e. after a fresh install, and hidden once the pager leaves video 0. It is
	 * not clickable, so it does not block a swipe; still showing after a swipe means the pager did not move.
	 */
	private static final By SWIPE_HINT = id("swipeUp");
	/** Filter icon over the video (VideoPageFragment.kt ~340: opens HomeFilterFragment). */
	private static final By FILTERS_BUTTON = id("mbProduct");
	/** HomeFilterFragment (home_filter_fragment.xml): "Filters" title, the filter list, and its close icon. */
	private static final By FILTER_SHEET_TITLE = id("mtCityTitle");
	private static final By FILTER_LIST = id("rvFilters");
	private static final By FILTER_SHEET_CLOSE = id("ivClose");
	/** Swipes tried before giving up: a swipe can be swallowed by the rating sheet or land while a video loads. */
	private static final int SWIPE_ATTEMPTS = 3;

	public TvScreen waitLoaded() {
		visible(PAGER);
		return this;
	}

	/** Element id of the video on screen; changes when the pager moves to another video. */
	private Optional<String> currentVideo() {
		return all(PLAYER).stream().filter(WebElement::isDisplayed).findFirst()
				.map(e -> ((RemoteWebElement) e).getId());
	}

	/**
	 * Swipes up and reports whether another video took the screen. Clears the in-app rating sheet first (it opens
	 * ~20 s after launch and swallowed the swipe on device, 2026-12-14) and swipes again, up to
	 * {@value #SWIPE_ATTEMPTS} times, when the video did not change.
	 */
	public boolean swipeToNextVideo() {
		// Videos can take a while to load on mobile data (black screen with a spinner), so allow longer here.
		String before = waitFor(Duration.ofSeconds(60)).until(d -> currentVideo().orElse(null));
		SystemDialogs dialogs = new SystemDialogs();
		for (int attempt = 1; attempt <= SWIPE_ATTEMPTS; attempt++) {
			dialogs.dismissRatingIfShown(Duration.ofSeconds(2));
			swipe(Direction.UP);
			if (waitForAnyChange(before, Duration.ofSeconds(attempt == SWIPE_ATTEMPTS ? 30 : 10))) {
				return true;
			}
			log.info("Swipe {} did not change the video (swipe hint shown: {})", attempt, isPresent(SWIPE_HINT));
		}
		return false;
	}

	private boolean waitForAnyChange(String before, Duration within) {
		try {
			waitFor(within).until(d -> currentVideo().filter(v -> !v.equals(before)).isPresent());
			return true;
		} catch (TimeoutException e) {
			return false;
		}
	}

	/**
	 * Taps the first product of the current video, swiping to later videos (up to {@value #MAX_VIDEOS_FOR_PRODUCT})
	 * when a video has none. Videos from a collection open the product page, others the product listing.
	 */
	public Destination openProduct() {
		SystemDialogs dialogs = new SystemDialogs();
		for (int i = 0; i < MAX_VIDEOS_FOR_PRODUCT; i++) {
			dialogs.dismissRatingIfShown(Duration.ofSeconds(2));
			if (isShown(PRODUCT_IMAGE, Duration.ofSeconds(8))) {
				WebElement product = all(PRODUCT_IMAGE).stream().filter(WebElement::isDisplayed).findFirst()
						.orElseThrow(() -> new IllegalStateException("Video product vanished before the tap"));
				product.click();
				By seen = waitForAny(Duration.ofSeconds(20), ProductListingScreen.LANDMARK, ProductScreen.LANDMARK)
						.orElseThrow(() -> new IllegalStateException("Tapping a video product opened nothing"));
				return seen == ProductScreen.LANDMARK ? Destination.PRODUCT : Destination.LISTING;
			}
			swipe(Direction.UP);
		}
		throw new IllegalStateException("No video with products in the first " + MAX_VIDEOS_FOR_PRODUCT + " videos");
	}

	/** True when the screen a video product opened ({@code destination}) shows its landmark. */
	public boolean showsDestination(Destination destination) {
		By landmark = destination == Destination.PRODUCT ? ProductScreen.LANDMARK : ProductListingScreen.LANDMARK;
		return isShown(landmark, Duration.ofSeconds(10));
	}

	/** System back from a product page or listing opened from TV; waits for the TV pager again. */
	public TvScreen backFromProduct() {
		back();
		return waitLoaded();
	}

	/**
	 * The category toggles over the video. They start from the saved Home choice ({@code VideoPageFragment.kt:224}
	 * in {@code onCreate}, applied by {@code setSuitaleBar} in {@code onViewCreated}); waits for them, clearing the
	 * rating sheet if it covers them.
	 */
	/** True when the filter icon shows over the video. */
	public boolean hasFiltersButton() {
		return isShown(FILTERS_BUTTON, Duration.ofSeconds(10));
	}

	/** Taps the filter icon and reports whether the Filters sheet opened with its list. */
	public boolean openFilters() {
		new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(2));
		tap(FILTERS_BUTTON);
		return isShown(FILTER_SHEET_TITLE, Duration.ofSeconds(15)) && isShown(FILTER_LIST, Duration.ofSeconds(10));
	}

	/** Closes the Filters sheet with its close icon and reports whether TV's video pager is back. */
	public boolean closeFilters() {
		tap(FILTER_SHEET_CLOSE);
		return isGoneWithin(FILTER_SHEET_TITLE, Duration.ofSeconds(10)) && isShown(PAGER, Duration.ofSeconds(10));
	}

	public CategoryToggles categoryToggles() {
		new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1));
		visible(KURTI);
		return new CategoryToggles();
	}

	/** Leaves TV with its back button (system back if it is not shown); the bottom bar comes back. */
	public BottomNav leave() {
		if (!tapIfShown(BACK, Duration.ofSeconds(3))) {
			back();
		}
		BottomNav nav = new BottomNav();
		visible(BottomNav.BAR);
		return nav;
	}
}
