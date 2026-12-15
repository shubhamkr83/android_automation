package com.navo.qa.screens;

import java.time.Duration;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

/**
 * Navo Live events page ({@code NavoLiveFragment}, {@code fragment_navo_live}), opened with the
 * {@code https://bizup.app/navo-live} deep link. After loading it shows the list {@code rvNavoLive} (event cards, or
 * an empty-state card) or the error block {@code llNavoLiveError} with Retry. Never tap an event's Join (opens the
 * external live link) or Register (asks for the notification permission).
 */
public class NavoLiveScreen extends BaseScreen {

	public enum State {
		LIST, ERROR
	}

	/** Header title; only this layout has it. */
	private static final By TITLE = id("tvNavoLiveTitle");
	/** Any row of the list; the list is only filled once the page content has loaded. */
	private static final By ROW = children("rvNavoLive");
	private static final By LIST = id("rvNavoLive");
	private static final By ERROR = id("llNavoLiveError");
	private static final By RETRY = id("btnNavoLiveRetry");

	/** Waits for the header, clearing the in-app rating sheet if it covers the screen first. */
	public NavoLiveScreen waitLoaded() {
		SystemDialogs dialogs = new SystemDialogs();
		for (int i = 0; i < 3; i++) {
			By seen = waitForAny(Duration.ofSeconds(30), TITLE, SystemDialogs.RATING_NOT_NOW)
					.orElseThrow(() -> new IllegalStateException("Navo Live did not open"));
			if (seen == TITLE) {
				return this;
			}
			dialogs.dismissRatingIfShown(Duration.ofSeconds(1));
		}
		throw new IllegalStateException("Rating sheet kept covering Navo Live");
	}

	/** Waits until the page shows its list or its error block; fails if it shows neither (still loading). */
	public State state() {
		By seen = waitForAny(Duration.ofSeconds(30), ROW, ERROR)
				.orElseThrow(() -> new IllegalStateException("Navo Live shows neither its list nor its error state"));
		return seen == ROW ? State.LIST : State.ERROR;
	}

	/** Rows of the list (event cards, or the empty-state card). */
	public int rowCount() {
		return all(ROW).size();
	}

	/** True when the error block shows its Retry button (read only here). */
	public boolean hasRetry() {
		return isShown(RETRY, Duration.ofSeconds(5));
	}

	/**
	 * Pull-to-refresh spinner: the id-less image SwipeRefreshLayout ({@code srlNavoLive}) adds beside the list, gone
	 * while nothing refreshes.
	 */
	private static final By REFRESH_SPINNER = By.xpath("//*[@resource-id='" + rid("srlNavoLive") + "']/android.widget.ImageView");

	/**
	 * Pulls the list down from its top, which starts a refresh ({@code NavoLiveFragment.kt:104}). Returns whether the
	 * spinner was seen afterwards: best effort only, because it hides as soon as the reply arrives, which can be
	 * before the first look, so false does not mean it never showed.
	 */
	public boolean pullToRefresh() {
		new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1));
		dragListBackward(LIST, 0.6);
		boolean seen = isShown(REFRESH_SPINNER, Duration.ofSeconds(2));
		log.info("Pull-to-refresh spinner seen: {}", seen);
		return seen;
	}

	/** True once no refresh spinner shows; false if it is still turning after {@code within}. */
	public boolean refreshStops(Duration within) {
		return isGoneWithin(REFRESH_SPINNER, within);
	}
}
