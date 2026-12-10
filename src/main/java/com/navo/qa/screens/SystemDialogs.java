package com.navo.qa.screens;

import java.time.Duration;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

import io.appium.java_client.AppiumBy;

/** Dialogs that can cover the app after launch: permission prompts, the update dialog, rating sheet, campaigns. */
public class SystemDialogs extends BaseScreen {

	/** "Allow" on a runtime permission prompt; the package differs across Android versions and OEMs. */
	public static final By PERMISSION_ALLOW = AppiumBy
			.androidUIAutomator("new UiSelector().resourceIdMatches(\".*:id/permission_allow_button\")");

	/** "Later" on MainActivity's optional "New Update Available" AlertDialog. */
	public static final By UPDATE_LATER = AppiumBy
			.androidUIAutomator("new UiSelector().resourceId(\"android:id/button2\").text(\"Later\")");

	/** Title of MainActivity's non-cancelable "Update Required" dialog: the build under test is too old. */
	public static final By UPDATE_REQUIRED = AppiumBy
			.androidUIAutomator("new UiSelector().text(\"Update Required\")");

	/**
	 * "Not Now" on the in-app rating sheet ({@code CustomInAppReviewBottomSheet}, "Aapko Navo App Kaisa Laga"), which
	 * the app shows ~20 s after launch once session thresholds are met (ENG-01). {@code btnCancel} exists only in
	 * that layout. Never rate or submit.
	 */
	public static final By RATING_NOT_NOW = id("btnCancel");

	/**
	 * Dismiss button of a full-screen marketing campaign sent from the server (not in the app's code), e.g. the
	 * 10 Dec 2026 "Jacket Ka Jaljala" Navo Live popup with "लाइव देखें" (watch live) and "हटाएं" (dismiss). It
	 * hides Home from UiAutomator while it shows. Matched by exact button text, as text or content-desc (the
	 * campaign may render in a WebView). Never "Remove": that is the app's own cart button. Never tap "watch live".
	 */
	public static final By CAMPAIGN_DISMISS = AppiumBy
			.xpath("//*[@text='\u0939\u091F\u093E\u090F\u0902' or @content-desc='\u0939\u091F\u093E\u090F\u0902'"
					+ " or @text='Dismiss' or @content-desc='Dismiss']");

	/** Every blocker {@link #handle(By)} knows how to deal with; add these to a waitForAny alongside the target. */
	public static final By[] BLOCKERS = { PERMISSION_ALLOW, UPDATE_LATER, UPDATE_REQUIRED, RATING_NOT_NOW,
			CAMPAIGN_DISMISS };

	public static boolean isBlocker(By seen) {
		return seen == PERMISSION_ALLOW || seen == UPDATE_LATER || seen == UPDATE_REQUIRED || seen == RATING_NOT_NOW
				|| seen == CAMPAIGN_DISMISS;
	}

	/** Clears a blocker returned by waitForAny. A forced update cannot be cleared and fails with a clear message. */
	public void handle(By blocker) {
		if (blocker == UPDATE_REQUIRED) {
			throw new IllegalStateException("App shows 'Update Required': the backend demands a newer build than the "
					+ "one installed. Install a current debug APK.");
		}
		if (tapIfShown(blocker, Duration.ofSeconds(2))) {
			log.info("Dismissed blocking dialog: {}", blocker);
		}
	}

	/** Dismisses the rating sheet if it is showing; it can pop up over Home at any time after launch. */
	public boolean dismissRatingIfShown(Duration within) {
		boolean tapped = tapIfShown(RATING_NOT_NOW, within);
		if (tapped) {
			log.info("Dismissed the in-app rating sheet (Not Now)");
			waitGone(RATING_NOT_NOW);
		}
		return tapped;
	}
}
