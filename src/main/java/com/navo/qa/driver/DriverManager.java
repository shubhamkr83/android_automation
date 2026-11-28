package com.navo.qa.driver;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import io.appium.java_client.android.AndroidDriver;

/** Holds one driver per thread so test classes can run in parallel (e.g. BrowserStack parallels). */
public final class DriverManager {

	private static final Logger log = LogManager.getLogger(DriverManager.class);
	private static final ThreadLocal<AndroidDriver> DRIVER = new ThreadLocal<>();

	private DriverManager() {
	}

	public static AndroidDriver getDriver() {
		AndroidDriver driver = DRIVER.get();
		if (driver == null) {
			throw new IllegalStateException("No driver for this thread. Is the test extending BaseTest?");
		}
		return driver;
	}

	/** The current thread's driver, or {@code null}. For listeners that must not throw. */
	public static AndroidDriver getDriverOrNull() {
		return DRIVER.get();
	}

	public static void start() {
		if (DRIVER.get() != null) {
			return;
		}
		DRIVER.set(DriverFactory.create());
	}

	public static void quit() {
		AndroidDriver driver = DRIVER.get();
		if (driver == null) {
			return;
		}
		try {
			driver.quit();
		} catch (RuntimeException e) {
			log.warn("Driver quit failed: {}", e.getMessage());
		} finally {
			DRIVER.remove();
		}
	}
}
