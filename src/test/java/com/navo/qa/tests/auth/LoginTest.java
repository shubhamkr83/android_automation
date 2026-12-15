package com.navo.qa.tests.auth;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.time.Duration;

import org.testng.annotations.Test;

import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.HomeScreen;
import com.navo.qa.screens.LanguageScreen;
import com.navo.qa.screens.LanguageScreen.Language;
import com.navo.qa.screens.PhoneNumberSheet;
import com.navo.qa.tests.BaseTest;

public class LoginTest extends BaseTest {

	@Test(groups = { "smoke", "regression" }, description = "Fresh install: choose English, log in, land on Home")
	public void freshLoginInEnglishLandsOnHome() {
		LanguageScreen language = LoginFlow.startFresh().choose(Language.ENGLISH);
		// MaterialButton renders its label in caps ("CONTINUE"), so compare case-insensitively.
		assertTrue(language.continueText().equalsIgnoreCase("Continue"),
				"Continue button should be in English after choosing English, was: " + language.continueText());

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

	/**
	 * Types only the first 9 digits of the test number, so nothing can be submitted for another number. The
	 * "Enter mobile number" toast of the Send handler ({@code PhoneNumberBottomSheetFragment.kt:196-199}) is not
	 * asserted: Send is disabled below 10 digits, and a disabled button gets no click.
	 */
	@Test(groups = { "regression" }, description = "AUTH-01: fewer than 10 digits keep Send disabled and the phone sheet open")
	public void shortPhoneNumberKeepsSendDisabled() {
		String nineDigits = LoginFlow.testPhone().substring(0, 9);
		PhoneNumberSheet sheet = LoginFlow.startFresh().choose(Language.ENGLISH).tapContinue().openPhoneSheet()
				.typePartialNumber(nineDigits);

		assertEquals(sheet.enteredDigits(), nineDigits, "Phone field holds the 9 typed digits");
		assertFalse(sheet.isSendEnabled(), "Send is disabled with 9 digits");
		assertTrue(sheet.isShown(Duration.ofSeconds(5)), "Phone sheet still open (no auto-submit before 10 digits)");

		// Leave the app logged in: a half-finished login made the next test's login land on the Terms page
		// (device, 2026-12-15).
		LoginFlow.freshLogin(Language.ENGLISH);
	}
}
