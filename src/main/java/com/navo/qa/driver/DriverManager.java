package com.navo.qa.driver;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import io.appium.java_client.android.AndroidDriver;

/** Holds one driver per thread so test classes can run in parallel (e.g. BrowserStack parallels). */
public final class DriverManager {

	private static final Logger log = LogManager.getLogger(DriverManager.class);
	private static final ThreadLocal<AndroidDriver> DRIVER = new ThreadLocal<>();
	/** Why the last {@link #start()} on this thread failed; cleared by a successful start. */
	private static final ThreadLocal<Throwable> START_FAILURE = new ThreadLocal<>();

	private DriverManager() {
	}

	public static AndroidDriver getDriver() {
		AndroidDriver driver = DRIVER.get();
		if (driver == null) {
			throw missingDriver(START_FAILURE.get());
		}
		return driver;
	}

	/**
	 * The error for a missing driver. When {@link #start()} failed on this thread, names that failure and chains it,
	 * so tests skipped after a failed start report the real cause (e.g. session not created), not a missing base class.
	 */
	public static IllegalStateException missingDriver(Throwable startFailure) {
		if (startFailure == null) {
			return new IllegalStateException("No driver for this thread. Is the test extending BaseTest?");
		}
		return new IllegalStateException("No driver: driver start failed: " + startFailure, startFailure);
	}

	/** The current thread's driver, or {@code null}. For listeners that must not throw. */
	public static AndroidDriver getDriverOrNull() {
		return DRIVER.get();
	}

	public static void start() {
		if (DRIVER.get() != null) {
			return;
		}
		try {
			DRIVER.set(DriverFactory.create());
			START_FAILURE.remove();
		} catch (RuntimeException | Error e) {
			log.error("Driver did not start", e);
			START_FAILURE.set(e);
			throw e;
		}
	}

	/**
	 * Replaces a dead session (UiAutomator2 crash, "socket hang up", Appium server gone) with a fresh one, so one
	 * crash fails one test instead of the rest of the class. Does nothing when there is no driver: a failed start is
	 * reported by {@link #start()} and not retried here.
	 */
	public static void restartIfDead() {
		AndroidDriver driver = DRIVER.get();
		if (driver == null || SessionHealth.isAlive(() -> driver.manage().window().getSize())) {
			return;
		}
		log.warn("Replacing the dead driver session");
		quit();
		AppiumServer.restartIfStopped();
		start();
	}

	public static void quit() {
		START_FAILURE.remove();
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
