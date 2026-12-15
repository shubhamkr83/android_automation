package com.navo.qa.screens;

import java.time.Duration;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

/** Settings ({@code SettingFragment}, {@code fragment_setting}). */
public class SettingsScreen extends BaseScreen {

	private static final By LOGOUT = id("btnLogout");
	/** Positive button of the "Logout / Are you sure?" AlertDialog. */
	private static final By DIALOG_YES = By.id("android:id/button1");
	/** Negative button ("No") of the same dialog; it only cancels the dialog ({@code SettingFragment.kt:183-187}). */
	private static final By DIALOG_NO = By.id("android:id/button2");
	private static final By WALLET = id("tvWallet");

	public SettingsScreen waitLoaded() {
		visible(LOGOUT);
		return this;
	}

	/** Logs out (confirming the dialog). The app clears user data and returns to the language picker. */
	public LanguageScreen logout() {
		tap(LOGOUT);
		tap(DIALOG_YES);
		return new LanguageScreen().waitLoaded();
	}

	/** Opens the logout dialog and answers "No"; never taps "Yes". Returns Settings once the dialog is gone. */
	public SettingsScreen cancelLogout() {
		tap(LOGOUT);
		tap(DIALOG_NO);
		waitGone(DIALOG_NO);
		return waitLoaded();
	}

	public boolean isLoaded(Duration within) {
		return isShown(LOGOUT, within);
	}

	/**
	 * Opens a static page row of {@code lvSetting}. The rows ({@code setting_list_item}, id {@code text1}) have no
	 * ids of their own, so they are found by their hard-coded English text ({@code SettingFragment.kt:63-72}).
	 */
	public WebPageScreen openPage(String rowText) {
		new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1));
		By row = text(rowText);
		if (!isShown(row, Duration.ofSeconds(3))) {
			scrollToText(rowText);
		}
		tap(row);
		return new WebPageScreen().waitLoaded();
	}

	/** App version name ({@code ivVersion}, set from {@code getAppVersion} in {@code onViewCreated}). */
	public String versionText() {
		return scrollToId("ivVersion").getText();
	}

	public WalletScreen openWallet() {
		new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1));
		tap(WALLET);
		return new WalletScreen().waitLoaded();
	}
}
