package com.navo.qa.screens;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

/** Profile ({@code ProfileFragment}), opened from the Home header avatar. */
public class ProfileScreen extends BaseScreen {

	private static final By TITLE = id("tvYourProfile");
	private static final By SETTINGS = id("ivSetting");

	public ProfileScreen waitLoaded() {
		visible(TITLE);
		return this;
	}

	public SettingsScreen openSettings() {
		tap(SETTINGS);
		return new SettingsScreen().waitLoaded();
	}
}
