package com.navo.qa.tests.auth;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import org.testng.annotations.Test;

import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.HomeScreen;
import com.navo.qa.screens.LanguageScreen;
import com.navo.qa.screens.LanguageScreen.Language;
import com.navo.qa.tests.BaseTest;

public class LoginTest extends BaseTest {

	@Test(groups = { "smoke", "regression" }, description = "Fresh install: choose English, log in, land on Home")
	public void freshLoginInEnglishLandsOnHome() {
		LanguageScreen language = LoginFlow.startFresh().choose(Language.ENGLISH);
		assertEquals(language.continueText(), "Continue", "Continue button after choosing English");

		HomeScreen home = LoginFlow.completeLogin(language);

		assertTrue(home.bottomNav().isShown(), "Bottom navigation visible on Home");
	}

	@Test(groups = { "regression" }, description = "Fresh install: choose Hindi, log in, land on Home")
	public void freshLoginInHindiLandsOnHome() {
		LanguageScreen language = LoginFlow.startFresh().choose(Language.HINDI);
		assertTrue(language.continueText().matches(".*[\\u0900-\\u097F].*"),
				"Continue button should be in Devanagari after choosing Hindi, was: " + language.continueText());

		HomeScreen home = LoginFlow.completeLogin(language);

		assertTrue(home.bottomNav().isShown(), "Bottom navigation visible on Home");
	}
}
