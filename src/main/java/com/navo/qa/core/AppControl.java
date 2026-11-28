package com.navo.qa.core;

import java.time.Duration;

import org.openqa.selenium.support.ui.WebDriverWait;

import com.navo.qa.config.Config;
import com.navo.qa.driver.DriverManager;

import io.appium.java_client.android.AndroidDriver;
import io.appium.java_client.appmanagement.ApplicationState;

/** App lifecycle helpers for the app under test. */
public final class AppControl {

	private AppControl() {
	}

	/** Terminates and relaunches the app, then waits until it is in the foreground. */
	public static void restart() {
		AndroidDriver driver = DriverManager.getDriver();
		String pkg = Config.get().appPackage();
		driver.terminateApp(pkg);
		driver.activateApp(pkg);
		waitForeground(driver, pkg);
	}

	public static void launch() {
		AndroidDriver driver = DriverManager.getDriver();
		String pkg = Config.get().appPackage();
		driver.activateApp(pkg);
		waitForeground(driver, pkg);
	}

	/** Wipes app data (logged-out, first-launch state). Uses Appium's mobile: clearApp, so it also works remotely. */
	public static void clearData() {
		AndroidDriver driver = DriverManager.getDriver();
		String pkg = Config.get().appPackage();
		driver.executeScript("mobile: clearApp", java.util.Collections.singletonMap("appId", pkg));
	}

	private static void waitForeground(AndroidDriver driver, String pkg) {
		new WebDriverWait(driver, Duration.ofSeconds(Config.get().getInt("wait.explicit.seconds", 20)))
				.until(d -> driver.queryAppState(pkg) == ApplicationState.RUNNING_IN_FOREGROUND);
	}
}
