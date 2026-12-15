package com.navo.qa.screens;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;

import javax.imageio.ImageIO;

import org.openqa.selenium.OutputType;
import org.openqa.selenium.Rectangle;

import com.navo.qa.core.BaseScreen;
import com.navo.qa.core.Pixels;
import com.navo.qa.screens.HomeScreen.Category;

/**
 * The Saree / Kurti / ReadyMade toggles. Home, Collections and TV each have their own copy with the same ids
 * ({@code btnSaree}/{@code btnKurti}/{@code btnReadyMade}) and the same {@code setSelectedState}: the selected pill is
 * tinted {@code black_2D2D2E} with a white label, the others {@code grey_EFF1F5} with a near-black label
 * ({@code HomePageFragment}, {@code MyCollectionFragment.kt:130-160}, {@code VideoPageFragment.kt:1041-1068}). Only the
 * colour tells them apart, so {@link #selected()} compares the pills' brightness on a screenshot.
 *
 * <p>Callers make sure the toggles are on screen (and not under the rating sheet) first.
 */
public class CategoryToggles extends BaseScreen {

	/**
	 * Minimum brightness gap (0-255) between the selected pill and the others: #2D2D2E with white text against #EFF1F5
	 * with near-black text.
	 */
	private static final double SELECTED_MARGIN = 40;

	/** The toggle that looks selected, or empty if none clearly does. */
	public Optional<Category> selected() {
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

	/** Polls until {@code category} looks selected; fails with a timeout naming it. */
	public CategoryToggles waitSelected(Category category, Duration within) {
		waitFor(within).withMessage(category + " not shown as selected")
				.until(d -> selected().filter(category::equals).isPresent());
		return this;
	}

	/** Taps {@code category} (a no-op in the app if it is already selected) and waits until it shows as selected. */
	public CategoryToggles select(Category category) {
		tap(category.button);
		waitFor().withMessage(category + " not shown as selected after tapping it")
				.until(d -> selected().filter(category::equals).isPresent());
		return this;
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
