package com.navo.qa.screens;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

/** Settings ({@code SettingFragment}). */
public class SettingsScreen extends BaseScreen {

	private static final By LOGOUT = id("btnLogout");
	/** Positive button of the "Logout / Are you sure?" AlertDialog. */
	private static final By DIALOG_YES = By.id("android:id/button1");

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
}
