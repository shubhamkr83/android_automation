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
import org.openqa.selenium.OutputType;
import org.openqa.selenium.Rectangle;

import com.navo.qa.core.BaseScreen;
import com.navo.qa.core.Pixels;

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
