package com.navo.qa.screens;

import java.time.Duration;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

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
}
