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

	private static final int MAX_VIDEOS_FOR_PRODUCT = 5;

	public TvScreen waitLoaded() {
		visible(PAGER);
		return this;
	}

	/** Element id of the video on screen; changes when the pager moves to another video. */
	private Optional<String> currentVideo() {
		return all(PLAYER).stream().filter(WebElement::isDisplayed).findFirst()
				.map(e -> ((RemoteWebElement) e).getId());
	}

	/** Swipes up and reports whether another video took the screen. */
	public boolean swipeToNextVideo() {
		// Videos can take a while to load on mobile data (black screen with a spinner), so allow longer here.
		String before = waitFor(Duration.ofSeconds(60)).until(d -> currentVideo().orElse(null));
		swipe(Direction.UP);
		return waitForAnyChange(before);
	}

	private boolean waitForAnyChange(String before) {
		try {
			waitFor(Duration.ofSeconds(30)).until(d -> currentVideo().filter(v -> !v.equals(before)).isPresent());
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
		for (int i = 0; i < MAX_VIDEOS_FOR_PRODUCT; i++) {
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
