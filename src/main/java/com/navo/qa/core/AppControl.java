package com.navo.qa.core;

import java.time.Duration;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import org.openqa.selenium.support.ui.WebDriverWait;

import com.navo.qa.config.Config;
import com.navo.qa.driver.DriverManager;

import io.appium.java_client.android.AndroidDriver;
import io.appium.java_client.appmanagement.ApplicationState;

/** App lifecycle helpers for the app under test. */
public final class AppControl {

	private static final org.apache.logging.log4j.Logger log = org.apache.logging.log4j.LogManager.getLogger(AppControl.class);

	private AppControl() {
	}

	/** Terminates and relaunches the app, then waits until it is in the foreground. */
	public static void restart() {
		terminate();
		launch();
	}

	/** Stops the app's process (the next deep link or launch is a cold start). */
	public static void terminate() {
		DriverManager.getDriver().terminateApp(Config.get().appPackage());
	}

	/** System Back, for screens outside the app (a browser tab opened over it). */
	public static void back() {
		DriverManager.getDriver().navigate().back();
	}

	/** True when the app leaves the foreground within {@code within} (a crash, or another app taking the screen). */
	public static boolean leavesForegroundWithin(Duration within) {
		try {
			new org.openqa.selenium.support.ui.WebDriverWait(DriverManager.getDriver(), Waits.scaled(within))
					.until(d -> !isInForeground());
			return true;
		} catch (org.openqa.selenium.TimeoutException e) {
			return false;
		}
	}

	/** True when the app under test is running in the foreground (false after a crash or when sent to background). */
	public static boolean isInForeground() {
		return DriverManager.getDriver().queryAppState(Config.get().appPackage()) == ApplicationState.RUNNING_IN_FOREGROUND;
	}

	/**
	 * Brings the app to the foreground. When {@code app.activity} is set, starts that activity explicitly: debug
	 * builds also have LeakCanary's launcher activity, and a plain "launch the app" would hit Android's chooser.
	 */
	public static void launch() {
		AndroidDriver driver = DriverManager.getDriver();
		Config cfg = Config.get();
		String pkg = cfg.appPackage();
		String activity = cfg.value("app.activity");
		if (activity == null) {
			driver.activateApp(pkg);
		} else {
			Map<String, Object> args = new HashMap<>();
			args.put("intent", pkg + "/" + activity);
			args.put("wait", true);
			driver.executeScript("mobile: startActivity", args);
		}
		closeLeftoverBrowserTabs(driver, pkg);
		waitForeground(driver, pkg);
	}

	/**
	 * A link the app hands to the website opens a Chrome Custom Tab inside the app's own task, and it stays on top of
	 * that task across force-stop and relaunch (device, 2026-12-15: every later test's launch failed). Back closes it.
	 */
	private static void closeLeftoverBrowserTabs(AndroidDriver driver, String pkg) {
		for (int i = 0; i < 3 && !pkg.equals(driver.getCurrentPackage()); i++) {
			log.info("Closing {} left on top of the app (a Custom Tab from an earlier link)", driver.getCurrentPackage());
			driver.navigate().back();
		}
	}

	/** Opens an app deep link (e.g. {@code https://bizup.app/chat?source=home}) in the app under test. */
	public static void openDeepLink(String url) {
		AndroidDriver driver = DriverManager.getDriver();
		Map<String, Object> args = new HashMap<>();
		args.put("url", url);
		args.put("package", Config.get().appPackage());
		driver.executeScript("mobile: deepLink", args);
	}

	/** Wipes app data (logged-out, first-launch state). Uses Appium's mobile: clearApp, so it also works remotely. */
	public static void clearData() {
		AndroidDriver driver = DriverManager.getDriver();
		driver.executeScript("mobile: clearApp", Collections.singletonMap("appId", Config.get().appPackage()));
	}

	private static void waitForeground(AndroidDriver driver, String pkg) {
		new WebDriverWait(driver, Waits.scaled(Duration.ofSeconds(Config.get().getInt("wait.explicit.seconds", 20))))
				.until(d -> driver.queryAppState(pkg) == ApplicationState.RUNNING_IN_FOREGROUND);
	}
}
