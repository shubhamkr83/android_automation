package com.navo.qa.screens;

import java.time.Duration;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

import io.appium.java_client.AppiumBy;

/** Android system dialogs that can cover the app (runtime permission prompts). */
public class SystemDialogs extends BaseScreen {

	/** "Allow" on a runtime permission prompt; the package differs across Android versions and OEMs. */
	public static final By PERMISSION_ALLOW = AppiumBy
			.androidUIAutomator("new UiSelector().resourceIdMatches(\".*:id/permission_allow_button\")");

	/** Taps "Allow" if a permission prompt (e.g. POST_NOTIFICATIONS on Android 13+) shows up. */
	public boolean allowPermissionIfShown(Duration within) {
		boolean tapped = tapIfShown(PERMISSION_ALLOW, within);
		if (tapped) {
			log.info("Allowed a runtime permission prompt");
		}
		return tapped;
	}
}
