package com.navo.qa.screens;

import java.time.Duration;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

/**
 * First-launch language picker ({@code LanguageActivity}). Shown when there is no access token.
 * Hindi is preselected. The language labels are not clickable; their background images are.
 */
public class LanguageScreen extends BaseScreen {

	public enum Language {
		ENGLISH, HINDI
	}

	static final By TITLE = id("tvChooseLanguage");
	private static final By HINDI = id("ivHindiBg");
	private static final By ENGLISH = id("ivEnglishBg");
	private static final By CONTINUE = id("mbContinue");

	public LanguageScreen waitLoaded() {
		visible(TITLE);
		return this;
	}

	public boolean isLoaded(Duration within) {
		return isShown(TITLE, within);
	}

	public LanguageScreen choose(Language language) {
		tap(language == Language.ENGLISH ? ENGLISH : HINDI);
		return this;
	}

	/** Text of the Continue button; it switches with the chosen language ("Continue" / Hindi). */
	public String continueText() {
		return textOf(CONTINUE);
	}

	public LoginLandingScreen tapContinue() {
		tap(CONTINUE);
		return new LoginLandingScreen().waitLoaded();
	}
}
