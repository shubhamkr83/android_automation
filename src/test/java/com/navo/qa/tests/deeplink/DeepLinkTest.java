package com.navo.qa.tests.deeplink;

import static org.testng.Assert.assertTrue;

import java.time.Duration;

import org.testng.annotations.Test;

import com.navo.qa.core.AppControl;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.HomeScreen;
import com.navo.qa.screens.ReferScreen;
import com.navo.qa.screens.WalletScreen;
import com.navo.qa.tests.BaseTest;

/**
 * Real FCM pushes open {@code MainActivity} (not exported), so they cannot be injected from outside; a push's
 * {@code metaData.link} is opened as the equivalent app deep link instead.
 */
public class DeepLinkTest extends BaseTest {

	/** Read only: never taps Refer's Send ({@code refer_btn_send}) or contacts button. */
	@Test(groups = "regression", description = "ENG-03: push links (refer-earn, wallet) open their target screens")
	public void pushLinksOpenTargetScreens() {
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded();

		AppControl.openDeepLink("https://bizup.app/refer-earn");
		ReferScreen refer = new ReferScreen().waitLoaded();
		assertTrue(refer.isLoaded(Duration.ofSeconds(5)), "Refer & earn shows its invite input");
		refer.hideKeyboard();
		refer.back();
		assertTrue(home.isLoaded(Duration.ofSeconds(10)), "Back on Home from Refer & earn");

		AppControl.openDeepLink("https://bizup.app/wallet");
		WalletScreen wallet = new WalletScreen().waitLoaded();
		assertTrue(wallet.isLoaded(Duration.ofSeconds(5)), "Wallet shows its balance");
	}
}
