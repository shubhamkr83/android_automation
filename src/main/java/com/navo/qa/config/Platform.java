package com.navo.qa.config;

import java.util.Locale;

/** Where the Appium session runs. */
public enum Platform {
	/** Local device or emulator through an Appium server on this machine. */
	LOCAL,
	/** BrowserStack App Automate; capabilities come from browserstack.yml via the BrowserStack SDK agent. */
	BROWSERSTACK;

	public static Platform from(String value) {
		try {
			return valueOf(value.trim().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			throw new IllegalStateException("Unknown platform '" + value + "'. Use 'local' or 'browserstack'.", e);
		}
	}
}
