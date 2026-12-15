package com.navo.qa.tests.auth;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.time.Duration;
import java.util.Optional;

import org.testng.annotations.Test;
import org.testng.asserts.SoftAssert;

import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.HomeScreen;
import com.navo.qa.screens.LanguageScreen;
import com.navo.qa.screens.LanguageScreen.Language;
import com.navo.qa.screens.PhoneNumberSheet;
import com.navo.qa.screens.ProfileScreen;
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

	/**
	 * {@code PhoneNumberBottomSheetFragment.kt:166-181}: the 5th digit appends a space; deleting that space also takes
	 * the 5th digit, leaving four. Five made-up digits only, so nothing can be submitted.
	 */
	@Test(groups = { "regression" }, description = "AUTH-01: the 5th digit adds a space to the phone number; deleting removes it")
	public void fifthDigitAddsSpaceAndBackspaceRemovesIt() {
		PhoneNumberSheet sheet = LoginFlow.startFresh().choose(Language.ENGLISH).tapContinue().openPhoneSheet()
				.typePartialNumber("98765");
		assertTrue(sheet.showsText("98765 "), "Space added after the 5th digit");

		sheet.pressBackspace();
		assertTrue(sheet.showsText("9876"), "One delete removes the space together with the 5th digit");

		LoginFlow.freshLogin(Language.ENGLISH); // leave the app logged in, as in shortPhoneNumberKeepsSendDisabled
	}

	/**
	 * Two cases in one test, because the first must end with a fresh English login and the second is one. Checks are
	 * soft so that a wrong Hindi default neither hides the second case nor leaves the app in Hindi for later tests.
	 * Source: {@code LanguageActivity.kt:109} (default "hi"), {@code :132} (Continue applies the saved choice),
	 * {@code :159-164} (every tap saves its language).
	 */
	@Test(groups = { "regression" }, description = "AUTH-01/AUTH-02: no language chosen logs in in Hindi; Hindi then English logs in in English")
	public void languageDefaultsToHindiAndLastTapWins() {
		SoftAssert softly = new SoftAssert();

		LanguageScreen picker = LoginFlow.startFresh();
		String untouched = picker.continueText();
		softly.assertTrue(untouched.matches(".*[\\u0900-\\u097F].*"),
				"Continue button in Devanagari before any choice, was: " + untouched);
		ProfileScreen profile = openProfile(LoginFlow.completeLogin(picker));
		softly.assertEquals(profile.title(), "आपकी प्रोफाइल", "Profile title after login without choosing a language");
		softly.assertEquals(profile.selectedLanguage(), Optional.of(ProfileScreen.Language.HINDI),
				"Language highlighted on Profile after login without choosing one");

		picker = LoginFlow.startFresh().choose(Language.HINDI).choose(Language.ENGLISH);
		String afterEnglish = picker.continueText();
		softly.assertTrue(afterEnglish.equalsIgnoreCase("Continue"),
				"Continue button in English after Hindi then English, was: " + afterEnglish);
		profile = openProfile(LoginFlow.completeLogin(picker));
		softly.assertEquals(profile.title(), "Your Profile", "Profile title after Hindi then English");
		softly.assertEquals(profile.selectedLanguage(), Optional.of(ProfileScreen.Language.ENGLISH),
				"Language highlighted on Profile after Hindi then English");

		softly.assertAll();
	}

	/** First launch can show a permission prompt after Home: let the feed load and clear prompts first. */
	private static ProfileScreen openProfile(HomeScreen home) {
		return home.waitFeedLoaded().waitLoadedAcceptingPrompts(Duration.ofSeconds(20)).openProfile().waitContent();
	}
}
