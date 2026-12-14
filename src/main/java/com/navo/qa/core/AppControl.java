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

	private AppControl() {
	}

	/** Terminates and relaunches the app, then waits until it is in the foreground. */
	public static void restart() {
		AndroidDriver driver = DriverManager.getDriver();
		driver.terminateApp(Config.get().appPackage());
		launch();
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
		waitForeground(driver, pkg);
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
