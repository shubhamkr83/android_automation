package com.navo.qa.tests.smoke;

import static org.testng.Assert.assertEquals;

import org.testng.annotations.Test;

import com.navo.qa.config.Config;
import com.navo.qa.tests.BaseTest;

import io.appium.java_client.appmanagement.ApplicationState;

/** Infrastructure check: the session starts and the app under test reaches the foreground. */
public class AppLaunchTest extends BaseTest {

	@Test(groups = { "smoke", "regression" }, description = "App launches and is in the foreground")
	public void appLaunches() {
		String pkg = Config.get().appPackage();
		assertEquals(driver().queryAppState(pkg), ApplicationState.RUNNING_IN_FOREGROUND,
				"App state for " + pkg);
		assertEquals(driver().getCurrentPackage(), pkg, "Foreground package");
	}
}
