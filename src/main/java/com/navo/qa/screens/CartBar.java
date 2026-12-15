package com.navo.qa.screens;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;

import com.navo.qa.core.BaseScreen;

/**
 * Bottom cart bar ({@code view_cart_bar}, {@code CartBarController}) of Home, collection listings and search results:
 * the milestone pill on the left ({@code cvOfferCard}: next tier and "Shop for ₹X more") with its "Offers" chip, and
 * the "View Parcel ₹amount" pill on the right ({@code cvCartPill}). The amount is the server cart total. Read-only:
 * the Offers sheet ({@code CouponOfferBottomSheetFragment}) has nothing to tap and is closed with Back.
 */
public class CartBar extends BaseScreen {

	private static final By PARCEL_LABEL = id("tvCartLabel");
	private static final By PARCEL_AMOUNT = id("tvCartItemCount");
	private static final By OFFER_TITLE = id("tvOfferTitle");
	private static final By OFFER_SUBTITLE = id("tvOfferSubtitle");
	private static final By OFFERS_CHIP = id("tvOffersChip");
	/** Offers sheet: one row per tier, title then subtitle. */
	private static final By SHEET_TITLE = id("tvSheetTitle");
	private static final By TIER_TITLE = id("tvTierTitle");
	private static final By TIER_SUBTITLE = id("tvTierSubtitle");

	/** One tier row of the Offers sheet as shown. */
	public record SheetRow(String title, String subtitle) {
	}

	/** True when the bar's "View Parcel" pill shows within {@code within}. */
	public boolean isShown(Duration within) {
		return isShown(PARCEL_LABEL, within);
	}

	/** The "View Parcel" pill's amount, "₹19,020" → 19020. */
	public BigDecimal parcelAmount() {
		visible(PARCEL_LABEL);
		return waitFor().until(d -> CartScreen.parseRupees(textOf(PARCEL_AMOUNT)).orElse(null));
	}

	/**
	 * The "View Parcel" amount once it meets {@code condition} (e.g. differs from an earlier reading: the bar re-reads
	 * the server cart when Home's view is recreated), or empty when it does not within {@code within}.
	 */
	public Optional<BigDecimal> parcelAmountWhen(Predicate<BigDecimal> condition, Duration within) {
		visible(PARCEL_LABEL);
		try {
			return Optional.of(waitFor(within)
					.until(d -> CartScreen.parseRupees(textOf(PARCEL_AMOUNT)).filter(condition).orElse(null)));
		} catch (TimeoutException e) {
			return Optional.empty();
		}
	}

	/** True when the milestone pill (left of View Parcel) shows. */
	public boolean hasMilestonePill() {
		return isShown(OFFER_TITLE, Duration.ofSeconds(10));
	}

	/** Whether the milestone pill shows within {@code within}. */
	public boolean isMilestonePillShown(Duration within) {
		return isShown(OFFER_TITLE, within);
	}

	/** Whether the "Offers" chip shows within {@code within}. */
	public boolean isOffersChipShown(Duration within) {
		return isShown(OFFERS_CHIP, within);
	}

	public String milestoneTitle() {
		return textOf(OFFER_TITLE).trim();
	}

	public String milestoneSubtitle() {
		return textOf(OFFER_SUBTITLE).trim();
	}

	/** Opens the Offers sheet from the chip and returns its tier rows, top to bottom; closes it with Back. */
	public List<SheetRow> readOffersSheet() {
		tap(OFFERS_CHIP);
		visible(SHEET_TITLE);
		visible(TIER_TITLE);
		List<SheetRow> rows = new ArrayList<>();
		List<WebElement> titles = all(TIER_TITLE);
		List<WebElement> subtitles = all(TIER_SUBTITLE);
		for (int i = 0; i < titles.size() && i < subtitles.size(); i++) {
			rows.add(new SheetRow(titles.get(i).getText().trim(), subtitles.get(i).getText().trim()));
		}
		back();
		waitGone(SHEET_TITLE);
		return rows;
	}
}
