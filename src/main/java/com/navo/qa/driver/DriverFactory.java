package com.navo.qa.driver;

import java.net.MalformedURLException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.navo.qa.config.Config;
import com.navo.qa.config.Platform;

import io.appium.java_client.AppiumClientConfig;
import io.appium.java_client.android.AndroidDriver;
import io.appium.java_client.android.options.UiAutomator2Options;

/** Builds an AndroidDriver for the configured platform. */
public final class DriverFactory {

	private static final Logger log = LogManager.getLogger(DriverFactory.class);

	/**
	 * Any URL works here: the BrowserStack SDK agent intercepts driver creation and routes it to BrowserStack
	 * with the capabilities from browserstack.yml.
	 */
	private static final String BROWSERSTACK_HUB = "https://hub-cloud.browserstack.com/wd/hub";

	private DriverFactory() {
	}

	public static AndroidDriver create() {
		Config cfg = Config.get();
		Platform platform = cfg.platform();
		AndroidDriver driver = platform == Platform.BROWSERSTACK ? createBrowserStack() : createLocal(cfg);
		// Explicit waits only (see BaseScreen); an implicit wait would silently stretch every negative check.
		driver.manage().timeouts().implicitlyWait(Duration.ZERO);
		// Listing pages run per-second countdown timers and marquees, so the UI is never idle: UiAutomator then waits
		// its full idle timeout before every lookup, misses elements and eventually crashes ("could not get idle
		// state", "socket hang up" on device). Explicit waits in BaseScreen handle settling instead.
		driver.setSetting(io.appium.java_client.Setting.WAIT_FOR_IDLE_TIMEOUT, 0);
		log.info("Driver started on {} (session {})", platform, driver.getSessionId());
		return driver;
	}

	static UiAutomator2Options localOptions(Config cfg) {
		UiAutomator2Options options = new UiAutomator2Options()
				.setDeviceName(cfg.get("device.name", "Android"))
				.setAppPackage(cfg.appPackage())
				.setAutoGrantPermissions(true)
				.setNoReset(true)
				.setNewCommandTimeout(Duration.ofSeconds(cfg.getInt("wait.newcommand.seconds", 300)));

		String activity = cfg.value("app.activity");
		if (activity != null) {
			options.setAppActivity(activity);
		}
		String udid = cfg.value("device.udid");
		if (udid != null) {
			options.setUdid(udid);
		}
		String appPath = cfg.value("app.path");
		if (appPath != null) {
			Path apk = Paths.get(appPath).toAbsolutePath();
			if (!Files.isRegularFile(apk)) {
				throw new IllegalStateException("app.path does not exist: " + apk);
			}
			options.setApp(apk.toString());
		}
		return options;
	}

	private static AndroidDriver createLocal(Config cfg) {
		URL url = AppiumServer.url();
		log.info("Connecting to local Appium at {}", url);
		// Bound every Appium call: when the phone drops off USB a command can otherwise hang for hours (seen
		// 2026-12-14: one element/value call hung 2 h 20 min). Session start installs helper apps, so allow minutes.
		Duration readTimeout = Duration.ofSeconds(cfg.getInt("appium.read.timeout.seconds", 300));
		return new AndroidDriver(AppiumClientConfig.defaultConfig().baseUrl(url).readTimeout(readTimeout),
				localOptions(cfg));
	}

	private static AndroidDriver createBrowserStack() {
		try {
			return new AndroidDriver(new URL(BROWSERSTACK_HUB), new UiAutomator2Options());
		} catch (MalformedURLException e) {
			throw new IllegalStateException(e);
		}
	}
}
