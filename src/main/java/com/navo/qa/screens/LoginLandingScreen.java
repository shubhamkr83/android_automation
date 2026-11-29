package com.navo.qa.screens;

import java.time.Duration;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

/**
 * Login landing ({@code LoginV2Activity}): a video carousel with a "+91" phone entry. The phone sheet opens on
 * tapping {@code tvPhone}, tapping a video, or by itself after about 25 seconds.
 */
public class LoginLandingScreen extends BaseScreen {

	private static final By VIDEOS = id("rvVideos");
	private static final By PHONE_ENTRY = id("tvPhone");

	public LoginLandingScreen waitLoaded() {
		// The phone sheet may already cover the landing screen if it auto-opened.
		if (!waitForAny(Duration.ofSeconds(20), VIDEOS, PhoneNumberSheet.PHONE_FIELD).isPresent()) {
			throw new IllegalStateException("Login landing screen did not load");
		}
		return this;
	}

	public PhoneNumberSheet openPhoneSheet() {
		if (!isPresent(PhoneNumberSheet.PHONE_FIELD)) {
			tap(PHONE_ENTRY);
		}
		return new PhoneNumberSheet().waitLoaded();
	}
}
