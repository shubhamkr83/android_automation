package com.navo.qa.screens;

import java.time.Duration;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

/**
 * Occasion (campaign) page ({@code OccasionPageFragment}, {@code fragment_occasion_page}), opened from an occasion
 * banner or {@code https://bizup.app/occasion/<slug>}. A failed load shows no error: the shimmer stops and the list
 * stays empty ({@code OccasionPageFragment.kt:157-162}).
 */
public class OccasionScreen extends BaseScreen {

	private static final By LIST = id("rvOccasion");
	private static final By ROW = children("rvOccasion");
	private static final By SHIMMER = id("shimmerOccasion");

	public OccasionScreen waitLoaded() {
		visible(LIST);
		return this;
	}

	/** True when the shimmer has stopped and the page lists at least one row. */
	public boolean hasRows() {
		isGoneWithin(SHIMMER, Duration.ofSeconds(30));
		return isShown(ROW, Duration.ofSeconds(10));
	}
}
