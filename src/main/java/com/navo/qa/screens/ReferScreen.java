package com.navo.qa.screens;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;

import org.openqa.selenium.By;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.Rectangle;

import com.navo.qa.core.BaseScreen;
import com.navo.qa.core.Pixels;

/**
 * Refer &amp; earn ({@code ReferEarnFragment}, {@code fragment_refer_earn}), opened with the
 * {@code https://bizup.app/refer-earn} deep link (Profile's {@code ivRefer} is {@code visibility="gone"}).
 * Never tap Send ({@code refer_btn_send}: sends the referral and opens WhatsApp) or the contacts button
 * ({@code refer_btn_contact}: reads the phone's contacts).
 */
public class ReferScreen extends BaseScreen {

	private static final By PHONE = id("refer_input_phone");
	/** Send ("Invite"): read for its enabled state only, never tapped. */
	private static final By SEND = id("refer_btn_send");
	private static final By COUNT_PILL = id("refer_count_pill");

	/** Waits for the invite input, clearing the in-app rating sheet if it covers the screen first. */
	public ReferScreen waitLoaded() {
		SystemDialogs dialogs = new SystemDialogs();
		for (int i = 0; i < 3; i++) {
			By seen = waitForAny(Duration.ofSeconds(30), PHONE, COUNT_PILL, SystemDialogs.RATING_NOT_NOW)
					.orElseThrow(() -> new IllegalStateException("Refer & earn did not open"));
			if (seen != SystemDialogs.RATING_NOT_NOW) {
				visible(PHONE);
				return this;
			}
			dialogs.dismissRatingIfShown(Duration.ofSeconds(1));
		}
		throw new IllegalStateException("Rating sheet kept covering Refer & earn");
	}

	/**
	 * Replaces the phone input's text. The app re-evaluates Send on every change ({@code ReferEarnFragment.kt:228-243}):
	 * enabled only for exactly 10 digits starting 1-9.
	 */
	public ReferScreen enterPhone(String digits) {
		new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1));
		type(PHONE, digits);
		hideKeyboard();
		return this;
	}

	/** Empties the phone input; Send is re-evaluated on the change like any other edit. */
	public ReferScreen clearPhone() {
		new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1));
		visible(PHONE).clear();
		hideKeyboard();
		return this;
	}

	/** True when the invite phone input shows (the screen's landmark). */
	public boolean isLoaded(Duration within) {
		return isShown(PHONE, within);
	}

	public String phoneText() {
		return textOf(PHONE);
	}

	public boolean isSendEnabled() {
		return visible(SEND).isEnabled();
	}

	// ---- Referral list filters (REF-01) ----

	private static final By EMPTY_STATE = id("refer_empty_state");
	/** Pill text is "{count} log" ({@code submitFilteredList}); before the list loads its card is hidden. */
	private static final Pattern COUNT = Pattern.compile("^\\s*(\\d+)");
	/**
	 * Brightness gap (0-255) between the selected chip and the others: selected {@code bg_refer_chip_selected}
	 * (#1F2A3D, white text), the others {@code bg_refer_chip_unselected} (#F1F2F5, muted text).
	 */
	private static final double SELECTED_MARGIN = 40;

	/**
	 * Status filter chips. They carry no checked/selected state: {@code applyChipSelection} only swaps background and
	 * text colour, so {@link #selectedFilter()} compares their brightness.
	 */
	public enum Filter {
		ALL("chip_all"), PENDING("chip_pending"), JOINED("chip_joined"), PURCHASED("chip_purchased");

		final String resourceId;
		final By chip;

		Filter(String resourceId) {
			this.resourceId = resourceId;
			this.chip = id(resourceId);
		}
	}

	/**
	 * True if the filter chips can be scrolled into view. Their {@code HorizontalScrollView} is
	 * {@code visibility="gone"} in the 4.1.4 source layout and no code shows it, so a build may not have them.
	 */
	public boolean hasFilterChips() {
		new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1));
		try {
			scrollToId(Filter.ALL.resourceId);
			return true;
		} catch (NoSuchElementException e) {
			return false;
		}
	}

	/** Taps a chip and waits until it is the highlighted one. */
	public ReferScreen filter(Filter filter) {
		tap(filter.chip);
		waitFor().withMessage("Chip " + filter + " highlighted after tapping it")
				.until(d -> selectedFilter().orElse(null) == filter);
		return this;
	}

	/** True once the referral count pill shows (its card appears when the referrals list has loaded). */
	public boolean hasCountPill() {
		return isShown(COUNT_PILL, Duration.ofSeconds(30));
	}

	/** Number in the count pill: all referrals for ALL, the filtered ones otherwise. Waits for the list to load. */
	public int referralCount() {
		return waitFor().until(d -> {
			Matcher m = COUNT.matcher(visible(COUNT_PILL).getText());
			return m.find() ? Integer.valueOf(m.group(1)) : null;
		});
	}

	/** True when the "no referrals yet" message shows (the account has no referrals at all). */
	public boolean showsEmptyState() {
		return isShown(EMPTY_STATE, Duration.ofSeconds(3));
	}

	/** The chip that looks selected, or empty if none clearly does. */
	public Optional<Filter> selectedFilter() {
		BufferedImage screen = screenshot();
		Filter[] all = Filter.values();
		double[] luminance = new double[all.length];
		for (int i = 0; i < all.length; i++) {
			luminance[i] = Pixels.meanLuminance(crop(screen, visible(all[i].chip).getRect()));
		}
		int darkest = Pixels.darkestIndex(luminance, SELECTED_MARGIN);
		log.info("Refer chip brightness {} -> {}", Arrays.toString(luminance), darkest);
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

	/** System back from the page opened by Profile's refer banner; waits for Profile's content again. */
	public ProfileScreen backToProfile() {
		hideKeyboard();
		back();
		return new ProfileScreen().waitContent();
	}
}
