package com.navo.qa.flows;

import java.time.Duration;

import com.navo.qa.config.Config;
import com.navo.qa.core.AppControl;
import com.navo.qa.screens.AppEntry;
import com.navo.qa.screens.HomeScreen;
import com.navo.qa.screens.LanguageScreen;
import com.navo.qa.screens.LanguageScreen.Language;

/**
 * Login journey for the <b>debug</b> build: language picker → login landing → phone sheet → Home (no OTP).
 * The login number comes from config key {@code test.phone} (env {@code NAVO_TEST_PHONE}).
 */
public final class LoginFlow {

	private static final Duration LOGIN_TIMEOUT = Duration.ofSeconds(45);
	private static final Duration ENTRY_TIMEOUT = Duration.ofSeconds(20);

	private LoginFlow() {
	}

	/** The login number as the 10 digits the app expects; accepts "+91", "91" or "0" prefixes, spaces and dashes. */
	public static String testPhone() {
		return normalizeIndianMobile(Config.get().require("test.phone"));
	}

	public static String normalizeIndianMobile(String raw) {
		String digits = raw.replaceAll("\\D", "");
		if (digits.length() == 12 && digits.startsWith("91")) {
			digits = digits.substring(2);
		} else if (digits.length() == 11 && digits.startsWith("0")) {
			digits = digits.substring(1);
		}
		if (!digits.matches("\\d{10}")) {
			throw new IllegalStateException(
					"test.phone must be a 10-digit Indian mobile number (optionally with +91), got " + digits.length()
							+ " digits");
		}
		return digits;
	}

	/** Clears app data (logged out, first launch) and returns the language picker. */
	public static LanguageScreen startFresh() {
		testPhone(); // fail on missing config before wiping app data
		AppControl.clearData();
		AppControl.launch();
		return new LanguageScreen().waitLoaded();
	}

	/** From the language picker (language already chosen), logs in with {@link #testPhone()} and returns Home. */
	public static HomeScreen completeLogin(LanguageScreen languageScreen) {
		String phone = testPhone();
		languageScreen.tapContinue().openPhoneSheet().submitPhone(phone);
		return new HomeScreen().waitLoadedAcceptingPrompts(LOGIN_TIMEOUT);
	}

	public static HomeScreen freshLogin(Language language) {
		return completeLogin(startFresh().choose(language));
	}

	/** Returns Home, logging in (in English) only if the app is not already logged in. */
	public static HomeScreen ensureLoggedIn() {
		testPhone();
		AppEntry.Landing landing = new AppEntry().detect(ENTRY_TIMEOUT)
				.orElseThrow(() -> new IllegalStateException("App showed neither Home nor the language picker"));
		if (landing == AppEntry.Landing.HOME) {
			return new HomeScreen();
		}
		return completeLogin(new LanguageScreen().choose(Language.ENGLISH));
	}
}
