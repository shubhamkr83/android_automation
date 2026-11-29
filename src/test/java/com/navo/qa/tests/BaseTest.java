package com.navo.qa.tests;

import org.testng.annotations.AfterClass;
import org.testng.annotations.AfterSuite;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.BeforeSuite;

import com.navo.qa.config.Config;
import com.navo.qa.config.Platform;
import com.navo.qa.core.AppControl;
import com.navo.qa.driver.AppiumServer;
import com.navo.qa.driver.DriverManager;

import io.appium.java_client.android.AndroidDriver;

/**
 * Base for every UI test: one driver per test class (per thread), app restarted before each test method.
 * Tests call flows/screens and assert outcomes; they hold no locators.
 *
 * <p>Do not use {@code @Test(timeOut = ...)}: TestNG runs such a test on a separate worker thread, which has no
 * driver (the driver is per thread). Bound waits inside screens instead.
 */
public abstract class BaseTest {

	@BeforeSuite(alwaysRun = true)
	public void startServer() {
		if (Config.get().platform() == Platform.LOCAL) {
			AppiumServer.startIfConfigured();
		}
	}

	@BeforeClass(alwaysRun = true)
	public void startDriver() {
		DriverManager.start();
	}

	@BeforeMethod(alwaysRun = true)
	public void resetApp() {
		if (Config.get().getBool("app.restart.before.method", true)) {
			AppControl.restart();
		}
	}

	@AfterClass(alwaysRun = true)
	public void quitDriver() {
		DriverManager.quit();
	}

	@AfterSuite(alwaysRun = true)
	public void stopServer() {
		AppiumServer.stop();
	}

	protected AndroidDriver driver() {
		return DriverManager.getDriver();
	}
}
