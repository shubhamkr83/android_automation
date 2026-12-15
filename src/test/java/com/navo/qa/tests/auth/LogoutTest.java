package com.navo.qa.tests.auth;

import static org.testng.Assert.assertTrue;

import java.time.Duration;

import org.testng.annotations.Test;

import com.navo.qa.core.AppControl;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.AppEntry;
import com.navo.qa.screens.HomeScreen;
import com.navo.qa.screens.LanguageScreen;
import com.navo.qa.screens.LanguageScreen.Language;
import com.navo.qa.screens.SettingsScreen;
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

	/** Never taps "Yes": only the dialog's "No", which just cancels it ({@code SettingFragment.kt:183-187}). */
	@Test(groups = { "regression" }, description = "AUTH-03/SET-01: answering No in the logout dialog keeps the user logged in")
	public void logoutNoKeepsUserLoggedIn() {
		SettingsScreen settings = LoginFlow.ensureLoggedIn().waitLoaded().openProfile().waitContent().openSettings()
				.cancelLogout();
		assertTrue(settings.isLoaded(Duration.ofSeconds(5)), "Still on Settings after answering No");

		AppControl.restart();

		assertTrue(new AppEntry().detect(Duration.ofSeconds(20)).filter(l -> l == AppEntry.Landing.HOME).isPresent(),
				"After relaunch the app is still logged in (Home, not the language picker)");
	}

	/** Leaves the app logged in, as the next tests expect. */
	@Test(groups = { "regression" }, description = "AUTH-03: after logout, logging in again lands on Home")
	public void loginAgainAfterLogoutLandsOnHome() {
		LanguageScreen afterLogout = LoginFlow.ensureLoggedIn().openProfile().openSettings().logout();

		HomeScreen home = LoginFlow.completeLogin(afterLogout.choose(Language.ENGLISH));

		assertTrue(home.bottomNav().isShown(), "Bottom navigation on Home after logging in again");
		assertTrue(home.hasProfile(), "Profile icon on Home after logging in again");
	}
}
