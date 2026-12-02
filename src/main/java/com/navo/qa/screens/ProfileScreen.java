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
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.Rectangle;

import com.navo.qa.core.BaseScreen;
import com.navo.qa.core.Pixels;
import com.navo.qa.screens.TvScreen.Destination;

/** Profile ({@code ProfileFragment}, {@code fragment_profile}), opened from the Home header avatar. */
public class ProfileScreen extends BaseScreen {

	/** Screen title; text from {@code @string/your_profile}, so it follows the app language. */
	private static final By TITLE = id("tvYourProfile");
	/** Profile content; shown when the shimmer ends. */
	private static final By CONTENT = id("clProfile");
	private static final By SETTINGS = id("ivSetting");
	/** Pencil next to the name; opens {@code AddressFormDialogFragment} (source "profile"). */
	private static final By EDIT_DETAILS = id("tvEditProfile");

	/** After a language tap the app restarts MainActivity; allow for the relaunch and the Home load behind it. */
	private static final Duration RELAUNCH_TIMEOUT = Duration.ofSeconds(30);
	/**
	 * Minimum brightness gap (0-255) between the selected language button and the other: selected is brand orange
	 * (#F57400) with white text, the other white with black text ({@code ProfileFragment.kt:363-389}).
	 */
	private static final double SELECTED_MARGIN = 40;

	/** User detail fields; the app shows "Guest" for an empty business and "India" for an empty city. */
	public enum Field {
		NAME("tvYourName"), BUSINESS("tvBusiness"), CITY("tvCity"), MOBILE("tvMobNo");

		final String resourceId;

		Field(String resourceId) {
			this.resourceId = resourceId;
		}
	}

	/** The two language buttons of the "Select Language" card. */
	public enum Language {
		ENGLISH("mbEnglish"), HINDI("mbHindi");

		final String resourceId;
		final By button;

		Language(String resourceId) {
			this.resourceId = resourceId;
			this.button = id(resourceId);
		}
	}

	public ProfileScreen waitLoaded() {
		visible(TITLE);
		return this;
	}

	public ProfileScreen waitContent() {
		visible(CONTENT);
		return this;
	}

	/** Screen title text: "Your Profile" in English, "आपकी प्रोफाइल" in Hindi. */
	public String title() {
		return textOf(TITLE);
	}

	/** Scrolls the field into view and returns its text. */
	public String fieldText(Field field) {
		return scrollToId(field.resourceId).getText();
	}

	/** Profile entry points below the user card. */
	public enum Entry {
		/** "Sell on Navo": opens the seller registration ({@code EditProfileActivity}). */
		SELL("mbSell"),
		/** KYC via WhatsApp: shown-check only, NEVER tapped (it opens WhatsApp). */
		KYC("mbKyc"),
		/** Parcel shortcut: opens the cart only when the app has a stored cart id ({@code ProfileFragment.kt:396-413}). */
		PARCEL("mbParcel"),
		/** Refer banner image; the {@code ivRefer} icon is {@code visibility="gone"}. */
		REFER_BANNER("ivRefferBanner"),
		/** "View all" of the visited-videos card; gone for one-day-delivery users ({@code ProfileFragment.hideItem}). */
		VISITED_VIDEOS("mbViewAll"),
		/**
		 * WhatsApp community banner: shown only with an image URL from RC {@code wa_community_banner}
		 * ({@code ProfileFragment.kt:358}). Shown-check only, NEVER tapped (it opens an external link).
		 */
		COMMUNITY("ivJoinCommunity");

		final String resourceId;
		final By locator;

		Entry(String resourceId) {
			this.resourceId = resourceId;
			this.locator = id(resourceId);
		}
	}

	/**
	 * True if the entry can be scrolled into view. {@code mbKyc} and {@code mbParcel} are {@code visibility="gone"}
	 * in the 4.1.4 source layout with no code that shows them, so a build may not have them.
	 */
	public boolean hasEntry(Entry entry) {
		new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1));
		try {
			scrollToId(entry.resourceId);
			return true;
		} catch (NoSuchElementException e) {
			return false;
		}
	}

	/** True if the entry is displayed; call after {@link #hasEntry(Entry)} has scrolled it into view. */
	public boolean isEntryShown(Entry entry) {
		return isShown(entry.locator, Duration.ofSeconds(3));
	}

	/**
	 * True when the entry has a non-empty box that overlaps the screen; call after {@link #hasEntry(Entry)} has
	 * scrolled it into view. Reads bounds only, never taps.
	 */
	public boolean isEntryOnScreen(Entry entry) {
		if (!isShown(entry.locator, Duration.ofSeconds(3))) {
			return false;
		}
		Rectangle r = visible(entry.locator).getRect();
		Dimension screen = driver.manage().window().getSize();
		return r.width > 0 && r.height > 0 && r.x < screen.width && r.y < screen.height && r.x + r.width > 0
				&& r.y + r.height > 0;
	}

	public VisitedVideosScreen openVisitedVideos() {
		tapEntry(Entry.VISITED_VIDEOS);
		return new VisitedVideosScreen().waitLoaded();
	}

	/**
	 * Continue-watching card ({@code card_last_visited_seller}) in {@code rvVideos}. Tapping the thumbnail reaches the
	 * card's click listener, which opens the video's collection.
	 */
	private static final By CONTINUE_ITEM = descendant("rvVideos", "ivThumbnail");

	/**
	 * True when the continue-watching strip shows a card. The section ({@code tvSectionText}, {@code rvVideos}) is
	 * gone for one-day-delivery users and when the journey-collections call returns nothing
	 * ({@code ProfileFragment.kt:229-257}); the cards arrive after Profile opens, so this waits for them.
	 */
	public boolean hasContinueWatching() {
		new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1));
		try {
			scrollToId("tvSectionText");
			scrollToId("rvVideos");
		} catch (NoSuchElementException e) {
			return false;
		}
		return isShown(CONTINUE_ITEM, Duration.ofSeconds(15));
	}

	/**
	 * Taps the first continue-watching card; call after {@link #hasContinueWatching()}. A collection of type
	 * "product" opens {@code NewProductFragment}, others {@code NewCollectionFragment} (both a product listing); a
	 * product page is accepted too. Fails if nothing opens: the app ignores a card whose video has no collection.
	 */
	public Destination openContinueWatching() {
		tap(CONTINUE_ITEM);
		By seen = waitForAny(Duration.ofSeconds(20), ProductListingScreen.LANDMARK, ProductScreen.LANDMARK)
				.orElseThrow(() -> new IllegalStateException("Tapping a continue-watching card opened nothing"));
		return seen == ProductScreen.LANDMARK ? Destination.PRODUCT : Destination.LISTING;
	}

	/** True when the screen a continue-watching card opened ({@code destination}) shows its landmark. */
	public boolean showsDestination(Destination destination) {
		By landmark = destination == Destination.PRODUCT ? ProductScreen.LANDMARK : ProductListingScreen.LANDMARK;
		return isShown(landmark, Duration.ofSeconds(10));
	}

	/** System back from the listing or product page a card opened; waits for Profile's content again. */
	public ProfileScreen backFromDestination() {
		back();
		return waitContent();
	}

	public SellRegistrationScreen openSellOnNavo() {
		tapEntry(Entry.SELL);
		return new SellRegistrationScreen().waitLoaded();
	}

	public ReferScreen openReferBanner() {
		tapEntry(Entry.REFER_BANNER);
		return new ReferScreen().waitLoaded();
	}

	/** Taps the parcel shortcut expecting the cart, answering the cart-entry dialogs on the way. */
	public CartScreen openParcelCart() {
		return CartScreen.enter(() -> tapEntry(Entry.PARCEL));
	}

	/**
	 * Taps the parcel shortcut expecting nothing to happen (no stored cart). True if, after {@code within}, neither
	 * the cart nor a cart-entry dialog showed and Profile is still on screen.
	 */
	public boolean parcelTapStaysOnProfile(Duration within) {
		tapEntry(Entry.PARCEL);
		By[] cartSigns = Arrays.copyOf(CartInterruptions.ON_ENTRY, CartInterruptions.ON_ENTRY.length + 1);
		cartSigns[cartSigns.length - 1] = CartScreen.LANDMARK;
		return waitForAny(within, cartSigns).isEmpty() && isShown(TITLE, Duration.ofSeconds(3));
	}

	private void tapEntry(Entry entry) {
		if (entry == Entry.KYC) {
			throw new IllegalArgumentException("mbKyc opens WhatsApp and is never tapped");
		}
		if (entry == Entry.COMMUNITY) {
			throw new IllegalArgumentException("ivJoinCommunity opens an external link and is never tapped");
		}
		new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1));
		scrollToId(entry.resourceId);
		tap(entry.locator);
	}

	public SettingsScreen openSettings() {
		tap(SETTINGS);
		return new SettingsScreen().waitLoaded();
	}

	/** Opens the edit-details address form. Never save it (see {@link AddressFormDialog}). */
	public AddressFormDialog openEditDetails() {
		new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1));
		tap(EDIT_DETAILS);
		return new AddressFormDialog().waitLoaded();
	}

	/**
	 * Taps a language button. The app saves the choice and restarts MainActivity ({@code updateLocale} →
	 * {@code finish()} + {@code startActivity}), so this waits until the current Profile is gone, then for Profile or
	 * Home (clearing launch dialogs), reopening Profile from Home. Fails if the title never changes: tapping the
	 * language already in use reloads to the same text, so call it only for the other language.
	 */
	public ProfileScreen switchLanguage(Language language) {
		String before = title();
		new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1));
		scrollToId(language.resourceId);
		tap(language.button);
		waitFor(RELAUNCH_TIMEOUT)
				.withMessage("Profile still titled '" + before + "' after tapping " + language.resourceId)
				.until(d -> d.findElements(TITLE).stream().noneMatch(e -> e.isDisplayed() && before.equals(e.getText())));

		SystemDialogs dialogs = new SystemDialogs();
		for (int i = 0; i < 4; i++) {
			By seen = waitForAny(RELAUNCH_TIMEOUT, HomeScreen.withBlockers(TITLE, HomeScreen.FEED)).orElseThrow(
					() -> new IllegalStateException("Neither Profile nor Home shown after switching to " + language));
			if (seen == TITLE) {
				return waitContent();
			}
			if (seen == HomeScreen.FEED) {
				return new HomeScreen().openProfile().waitContent();
			}
			dialogs.handle(seen);
		}
		throw new IllegalStateException("Dialogs kept covering the app after switching to " + language);
	}

	/**
	 * The language button that looks selected, or empty if neither clearly does. The app marks it only by colour
	 * (no {@code selected} or {@code checked} state), so the two buttons' brightness is compared on one screenshot.
	 */
	public Optional<Language> selectedLanguage() {
		scrollToId(Language.HINDI.resourceId);
		BufferedImage screen = screenshot();
		Language[] all = Language.values();
		double[] luminance = new double[all.length];
		for (int i = 0; i < all.length; i++) {
			luminance[i] = Pixels.meanLuminance(crop(screen, visible(all[i].button).getRect()));
		}
		int darkest = Pixels.darkestIndex(luminance, SELECTED_MARGIN);
		log.info("Language button brightness {} -> {}", Arrays.toString(luminance), darkest);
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
}
