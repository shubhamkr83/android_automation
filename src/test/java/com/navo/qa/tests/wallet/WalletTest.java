package com.navo.qa.tests.wallet;

import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.util.Optional;

import org.testng.annotations.Test;

import com.navo.qa.core.AppControl;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.WalletScreen;
import com.navo.qa.tests.BaseTest;

/** NCash wallet, read only. */
public class WalletTest extends BaseTest {

	@Test(groups = "regression", description = "ORD-04: the wallet deep link shows the balance (and FAQ when present)")
	public void walletShowsBalance() {
		LoginFlow.ensureLoggedIn().waitLoaded();

		AppControl.openDeepLink("https://bizup.app/wallet");
		WalletScreen wallet = new WalletScreen().waitLoaded();
		String balance = wallet.balanceText();
		assertTrue(balance.matches(".*\\d.*"), "Wallet balance shows an amount: '" + balance + "'");

		Optional<String> faq = wallet.faqTitle();
		faq.ifPresent(title -> assertFalse(title.isEmpty(), "FAQ section has a title"));
	}
}
