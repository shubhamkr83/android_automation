package com.navo.qa.tests.settings;

import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.time.Duration;
import java.util.List;

import org.testng.annotations.Test;

import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.SettingsScreen;
import com.navo.qa.screens.WalletScreen;
import com.navo.qa.screens.WebPageScreen;
import com.navo.qa.tests.BaseTest;

public class SettingsTest extends BaseTest {

	/**
	 * Row texts of {@code lvSetting} ({@code SettingFragment.kt:63-72}). "Support" is left out: its URL is Remote
	 * Config {@code settings_support}, which may point at WhatsApp, and the tests never open WhatsApp.
	 */
	private static final List<String> STATIC_PAGES = List.of("FAQs", "About Us", "Terms & Conditions", "Privacy Policy",
			"Shipping Policy", "Return Policy", "Refund Policy");
	private static final Duration PAGE_LOAD_TIMEOUT = Duration.ofSeconds(30);

	@Test(groups = "regression", description = "SET-01: each Settings static page opens in the web view; version shown")
	public void staticPagesOpen() {
		SettingsScreen settings = LoginFlow.ensureLoggedIn().waitLoaded().openProfile().waitContent().openSettings();
		assertFalse(settings.versionText().trim().isEmpty(), "App version shown on Settings");

		for (String page : STATIC_PAGES) {
			WebPageScreen web = settings.openPage(page);
			assertTrue(web.finishesLoading(PAGE_LOAD_TIMEOUT), "Web page '" + page + "' finished loading");
			settings = web.backToSettings();
		}
	}

	@Test(groups = "regression", description = "SET-02: Wallet opens from Settings")
	public void walletFromSettings() {
		SettingsScreen settings = LoginFlow.ensureLoggedIn().waitLoaded().openProfile().waitContent().openSettings();
		WalletScreen wallet = settings.openWallet();
		assertFalse(wallet.balanceText().trim().isEmpty(), "Wallet balance shown");
	}

	/** Wallet opens on top of Settings ({@code ui/settings/SettingFragment.kt:87-89}). */
	@Test(groups = "regression", description = "SET-02: Back from Wallet returns to Settings")
	public void backFromWalletReturnsToSettings() {
		SettingsScreen settings = LoginFlow.ensureLoggedIn().waitLoaded().openProfile().waitContent().openSettings();
		WalletScreen wallet = settings.openWallet();

		// Fails unless Settings shows again.
		settings = wallet.backToSettings();
		assertFalse(wallet.isLoaded(Duration.ofSeconds(1)), "Wallet closed after Back");
		assertFalse(settings.versionText().isBlank(), "Settings shows the app version after Back");
	}
}
