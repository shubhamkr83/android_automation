package com.navo.qa.tests.auth;

import static org.testng.Assert.assertTrue;

import java.time.Duration;

import org.testng.annotations.Test;

import com.navo.qa.core.AppControl;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.AppEntry;
import com.navo.qa.screens.LanguageScreen;
import com.navo.qa.tests.BaseTest;

public class LogoutTest extends BaseTest {

	@Test(groups = { "regression" }, description = "Logout from Settings returns to the language picker and stays logged out")
	public void logoutReturnsToLanguagePickerAndStaysLoggedOut() {
		LanguageScreen afterLogout = LoginFlow.ensureLoggedIn().openProfile().openSettings().logout();
		assertTrue(afterLogout.isLoaded(Duration.ofSeconds(5)), "Language picker shown after logout");

		AppControl.restart();

		assertTrue(new AppEntry().detect(Duration.ofSeconds(20)).filter(l -> l == AppEntry.Landing.LANGUAGE).isPresent(),
				"After relaunch the app is still logged out (language picker, not Home)");
	}
}
