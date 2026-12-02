package com.navo.qa.screens;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;

import javax.imageio.ImageIO;

import org.openqa.selenium.By;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;

import com.navo.qa.core.AppControl;
import com.navo.qa.core.BaseScreen;
import com.navo.qa.core.Pixels;

/** Home tab ({@code HomePageFragment} inside {@code MainActivity}). */
public class HomeScreen extends BaseScreen {

	static final By FEED = id("rvHome");
	private static final By SEARCH = id("ivSearch");
	private static final By PROFILE = id("ivProfile");
	/** Neha chat entry; shown only when Remote Config {@code bot_allowed} is on. */
	private static final By CHAT = id("ivWhatsapp");
	private static final By SHIMMER = id("profileShimmerLayout");
	/** Parcel pill of the bottom cart bar ({@code view_cart_bar}); the bar shows only when the server cart has items. */
	private static final By CART_PILL = id("cvCartPill");
	/** Any item of the feed (banner, rail, product card, ...). */
	private static final By FEED_ITEM = children("rvHome");
	/** Product card ({@code product_item_layout}, root {@code clItem}) placed directly in the feed. */
	private static final By FEED_PRODUCT = child("rvHome", "clItem");

	private static final int MAX_FEED_SCROLLS = 12;
	private static final Duration FEED_LOAD_TIMEOUT = Duration.ofSeconds(30);

	/**
	 * Category toggles under the header. The app marks the selected one only by colour (dark pill, white label;
	 * {@code HomePageFragment.setSelectedState}), so {@link #selectedCategory()} compares the pills' brightness.
	 * The choice is saved ({@code userPreferences.suitableFor}) and shared with Collections and TV.
	 */
	public enum Category {
		SAREE("btnSaree", "tvSaree"), KURTI("btnKurti", "tvKurti"), READYMADE("btnReadyMade", "tvReadyMade");

		final By button;
		final By label;

		Category(String buttonId, String labelId) {
			this.button = id(buttonId);
			this.label = id(labelId);
		}
	}

	/**
	 * Minimum brightness gap (0-255) between the selected label and the others: the selected pill is #2D2D2E with
	 * white text, the others #EFF1F5 with near-black text.
	 */
	private static final double SELECTED_MARGIN = 40;

	public HomeScreen waitLoaded() {
		visible(FEED);
		return this;
	}

	/**
	 * Waits for Home after login or launch, clearing dialogs that can cover it on first load (POST_NOTIFICATIONS
	 * prompt on Android 13+, optional update dialog). Fails if Home does not appear within {@code within}.
	 */
	public HomeScreen waitLoadedAcceptingPrompts(Duration within) {
		long deadline = System.nanoTime() + within.toNanos();
		SystemDialogs dialogs = new SystemDialogs();
		while (System.nanoTime() < deadline) {
			Duration left = Duration.ofNanos(deadline - System.nanoTime());
			By seen = waitForAny(left, withBlockers(FEED)).orElse(null);
			if (seen == null) {
				break;
			}
			if (seen == FEED) {
				return this;
			}
			dialogs.handle(seen);
		}
		throw new IllegalStateException("Home did not load within " + within.getSeconds() + "s");
	}

	static By[] withBlockers(By... targets) {
		By[] all = java.util.Arrays.copyOf(targets, targets.length + SystemDialogs.BLOCKERS.length);
		System.arraycopy(SystemDialogs.BLOCKERS, 0, all, targets.length, SystemDialogs.BLOCKERS.length);
		return all;
	}

	public boolean isLoaded(Duration within) {
		return isShown(FEED, within);
	}

	public boolean hasSearch() {
		return isShown(SEARCH, Duration.ofSeconds(5));
	}

	public boolean hasProfile() {
		return isShown(PROFILE, Duration.ofSeconds(5));
	}

	/** True once the shimmer is gone and the feed shows at least one item. */
	public boolean hasFeedItems() {
		return isGoneWithin(SHIMMER, Duration.ofSeconds(20)) && isShown(FEED_ITEM, Duration.ofSeconds(20));
	}

	/**
	 * Waits until the shimmer is gone and the feed shows an item. On a weak network the feed can stay on the shimmer
	 * for good and the app has no retry UI, so the app is restarted once and the wait repeated. Fails if the feed
	 * still does not load.
	 */
	public HomeScreen waitFeedLoaded() {
		new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1));
		if (feedLoaded(FEED_LOAD_TIMEOUT)) {
			return this;
		}
		log.warn("Home feed still on the shimmer after {}s; restarting the app once", FEED_LOAD_TIMEOUT.getSeconds());
		AppControl.restart();
		waitLoadedAcceptingPrompts(Duration.ofSeconds(45));
		if (feedLoaded(FEED_LOAD_TIMEOUT)) {
			log.warn("Home feed loaded after the restart recovery");
			return this;
		}
		throw new IllegalStateException(
				"Home feed did not load (shimmer still showing after a restart): backend or network problem");
	}

	private boolean feedLoaded(Duration within) {
		try {
			waitFor(within).until(d -> d.findElements(SHIMMER).stream().noneMatch(e -> e.isDisplayed())
					&& d.findElements(FEED_ITEM).stream().anyMatch(e -> e.isDisplayed()));
			return true;
		} catch (TimeoutException e) {
			return false;
		}
	}

	private static final By SAREE_BUTTON = id("btnSaree");

	/**
	 * Waits until {@code toggle} is visible, dismissing the in-app rating sheet if it shows first. The sheet appears
	 * ~20 s after each launch, possibly in the middle of a wait (seen on device), and hides the toggles.
	 */
	private void showToggles(By toggle) {
		SystemDialogs dialogs = new SystemDialogs();
		for (int i = 0; i < 3; i++) {
			By seen = waitForAny(Duration.ofSeconds(20), toggle, SystemDialogs.RATING_NOT_NOW).orElseThrow(
					() -> new IllegalStateException("Category toggles not shown on Home"));
			if (seen == toggle) {
				return;
			}
			dialogs.dismissRatingIfShown(Duration.ofSeconds(1));
		}
		throw new IllegalStateException("Rating sheet kept covering Home");
	}

	/** The toggle that looks selected, or empty if none clearly does. */
	public Optional<Category> selectedCategory() {
		showToggles(SAREE_BUTTON);
		// One full screenshot, cropped to each whole pill. Per-element screenshots of the small labels came back
		// almost white on device (~249 for all three), so they could not tell the pills apart.
		BufferedImage screen = screenshot();
		Category[] all = Category.values();
		double[] luminance = new double[all.length];
		for (int i = 0; i < all.length; i++) {
			luminance[i] = Pixels.meanLuminance(crop(screen, visible(all[i].button).getRect()));
		}
		int darkest = Pixels.darkestIndex(luminance, SELECTED_MARGIN);
		log.info("Category pill brightness {} -> {}", Arrays.toString(luminance), darkest);
		return darkest < 0 ? Optional.empty() : Optional.of(all[darkest]);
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

	/** Polls until {@code category} looks selected; fails with a timeout naming it. */
	public HomeScreen waitCategorySelected(Category category, Duration within) {
		waitFor(within).withMessage(category + " not shown as selected")
				.until(d -> selectedCategory().filter(category::equals).isPresent());
		return this;
	}

	/** Taps the category (a no-op in the app if it is already selected) and waits until it shows as selected. */
	public HomeScreen selectCategory(Category category) {
		showToggles(category.button);
		tap(category.button);
		waitFor().until(d -> selectedCategory().filter(category::equals).isPresent());
		return this;
	}

	/**
	 * Scrolls the feed to the first product card sitting well inside the screen (not under the header or the bottom
	 * bar) and opens it.
	 */
	public ProductScreen openFirstProduct() {
		waitFeedLoaded();
		Dimension screen = driver.manage().window().getSize();
		for (int i = 0; i <= MAX_FEED_SCROLLS; i++) {
			for (WebElement card : all(FEED_PRODUCT)) {
				Rectangle r = card.getRect();
				int centerY = r.y + r.height / 2;
				// Re-read the position so a card still moving after the last swipe is not tapped.
				if (card.isDisplayed() && centerY > screen.height * 0.2 && centerY < screen.height * 0.7
						&& r.equals(card.getRect())) {
					card.click();
					return new ProductScreen().waitLoaded();
				}
			}
			swipe(Direction.UP);
		}
		throw new IllegalStateException("No product card in the Home feed after " + MAX_FEED_SCROLLS + " scrolls");
	}

	/**
	 * Top product strip item ({@code top_sample_products}: the round {@code ivImage} carries the click), in the feed's
	 * {@code product_filter} slot or the sticky strip; both are a {@code rvItems}. Collection-type items open
	 * {@code NewCollectionFragment}, the rest {@code NewProductFragment}: both are a {@link ProductListingScreen}.
	 */
	private static final By RAIL_ITEM = descendant("rvItems", "ivImage");
	/** Featured collection cover ({@code collection_group_items}); opens {@code NewCollectionFragment}. */
	private static final By FEATURED_COLLECTION = id("ivFullImage");

	/**
	 * Scrolls the feed to the first top-strip item or featured collection cover sitting well inside the screen and
	 * opens it (HOME-04).
	 */
	public ProductListingScreen openRailCollection() {
		waitFeedLoaded();
		Dimension screen = driver.manage().window().getSize();
		for (int i = 0; i <= MAX_FEED_SCROLLS; i++) {
			for (By rail : new By[] { RAIL_ITEM, FEATURED_COLLECTION }) {
				for (WebElement item : all(rail)) {
					Rectangle r = item.getRect();
					int centerY = r.y + r.height / 2;
					if (item.isDisplayed() && centerY > screen.height * 0.15 && centerY < screen.height * 0.75
							&& r.equals(item.getRect())) {
						item.click();
						return new ProductListingScreen().waitLoaded();
					}
				}
			}
			swipe(Direction.UP);
		}
		throw new IllegalStateException(
				"No top-strip item or featured collection in the Home feed after " + MAX_FEED_SCROLLS + " scrolls");
	}

	/** Story circle image ({@code stories_item}, carries the click) in the feed's stories rail ({@code bizup_stories}). */
	private static final By STORY = descendant("rvStories", "bgImage");
	/** NCash header pill; shown only when the wallet total is above zero ({@code HomePageFragmentWallet.kt}). */
	private static final By WALLET = id("llWallet");

	/** Scrolls the feed to the first story sitting well inside the screen and opens the story viewer (HOME-06). */
	public StoriesScreen openFirstStory() {
		waitFeedLoaded();
		Dimension screen = driver.manage().window().getSize();
		for (int i = 0; i <= MAX_FEED_SCROLLS; i++) {
			for (WebElement story : all(STORY)) {
				Rectangle r = story.getRect();
				int centerY = r.y + r.height / 2;
				if (story.isDisplayed() && centerY > screen.height * 0.15 && centerY < screen.height * 0.75
						&& r.equals(story.getRect())) {
					story.click();
					return new StoriesScreen().waitLoaded();
				}
			}
			swipe(Direction.UP);
		}
		throw new IllegalStateException("No story in the Home feed after " + MAX_FEED_SCROLLS + " scrolls");
	}

	/** True when the header shows the NCash pill (the wallet is fetched after Home loads, so this waits a little). */
	public boolean hasWalletPill() {
		return isShown(WALLET, Duration.ofSeconds(10));
	}

	/** Opens the wallet from the header NCash pill. */
	public WalletScreen openWallet() {
		tap(WALLET);
		return new WalletScreen().waitLoaded();
	}

	/** Opens search. The icon is hidden outside the india zone and for one-day-delivery users. */
	public SearchScreen openSearch() {
		tap(SEARCH);
		return new SearchScreen().waitLoaded();
	}

	/** Opens Neha chat from the header (source {@code home}). */
	public ChatScreen openChat() {
		tap(CHAT);
		return new ChatScreen().waitLoaded();
	}

	/** True when the cart bar's parcel pill shows (the server cart has items). */
	public boolean hasCartPill(Duration within) {
		return isShown(CART_PILL, within);
	}

	/** Opens the cart from the cart bar's parcel pill, through the entry interruptions (see {@link CartScreen}). */
	public CartScreen openCart() {
		return CartScreen.enter(() -> tap(CART_PILL));
	}

	public BottomNav bottomNav() {
		return new BottomNav();
	}

	public ProfileScreen openProfile() {
		tap(PROFILE);
		return new ProfileScreen().waitLoaded();
	}
}
