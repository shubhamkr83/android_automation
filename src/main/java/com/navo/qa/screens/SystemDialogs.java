package com.navo.qa.screens;

import java.time.Duration;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

import io.appium.java_client.AppiumBy;

/** Dialogs that can cover the app after launch: runtime permission prompts and the in-app update dialog. */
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

	/** Every blocker {@link #handle(By)} knows how to deal with; add these to a waitForAny alongside the target. */
	public static final By[] BLOCKERS = { PERMISSION_ALLOW, UPDATE_LATER, UPDATE_REQUIRED, RATING_NOT_NOW };

	public static boolean isBlocker(By seen) {
		return seen == PERMISSION_ALLOW || seen == UPDATE_LATER || seen == UPDATE_REQUIRED || seen == RATING_NOT_NOW;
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
