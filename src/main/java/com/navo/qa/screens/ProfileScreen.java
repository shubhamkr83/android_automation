package com.navo.qa.screens;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

/** Profile ({@code ProfileFragment}, {@code fragment_profile}), opened from the Home header avatar. */
public class ProfileScreen extends BaseScreen {

	private static final By TITLE = id("tvYourProfile");
	/** Profile content; shown when the shimmer ends. */
	private static final By CONTENT = id("clProfile");
	private static final By SETTINGS = id("ivSetting");

	/** User detail fields; the app shows "Guest" for an empty business and "India" for an empty city. */
	public enum Field {
		NAME("tvYourName"), BUSINESS("tvBusiness"), CITY("tvCity"), MOBILE("tvMobNo");

		final String resourceId;

		Field(String resourceId) {
			this.resourceId = resourceId;
		}
	}

	public ProfileScreen waitLoaded() {
		visible(TITLE);
		return this;
	}

	public ProfileScreen waitContent() {
		visible(CONTENT);
		return this;
	}

	/** Scrolls the field into view and returns its text. */
	public String fieldText(Field field) {
		return scrollToId(field.resourceId).getText();
	}

	public SettingsScreen openSettings() {
		tap(SETTINGS);
		return new SettingsScreen().waitLoaded();
	}
}
