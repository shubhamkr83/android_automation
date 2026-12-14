package com.navo.qa.driver;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.openqa.selenium.WebDriverException;

/** Decides whether a driver session still answers. Kept free of the driver itself so it can be unit-tested. */
public final class SessionHealth {

	private static final Logger log = LogManager.getLogger(SessionHealth.class);

	private SessionHealth() {
	}

	/**
	 * Runs a cheap session command (use one the UiAutomator2 server answers, e.g. the window size, not an adb one). Any {@link WebDriverException} (no such session, UiAutomator2 crashed, Appium
	 * server unreachable) means the session is dead; other exceptions are bugs and propagate.
	 */
	public static boolean isAlive(Runnable probe) {
		try {
			probe.run();
			return true;
		} catch (WebDriverException e) {
			log.warn("Driver session is not answering: {}", firstLine(e.getMessage()));
			return false;
		}
	}

	private static String firstLine(String s) {
		if (s == null) {
			return "";
		}
		int nl = s.indexOf('\n');
		return nl < 0 ? s : s.substring(0, nl);
	}
}
