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
		DriverManager.restartIfDead();
		if (Config.get().getBool("app.restart.before.method", true)) {
			AppControl.restart();
		}
	}

	/**
	 * With {@code driver.reuse=true} (default) one session serves the whole suite: a new session per class cost
	 * ~10 s each on device, and the app is restarted before every test anyway ({@link #resetApp()}), with a dead
	 * session replaced there. Set it false for parallel runs, where each thread's driver must be quit by its class.
	 */
	@AfterClass(alwaysRun = true)
	public void quitDriver() {
		if (!Config.get().getBool("driver.reuse", true)) {
			DriverManager.quit();
		}
	}

	@AfterSuite(alwaysRun = true)
	public void stopServer() {
		DriverManager.quit();
		AppiumServer.stop();
	}

	protected AndroidDriver driver() {
		return DriverManager.getDriver();
	}
}
