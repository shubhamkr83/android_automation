package com.navo.qa.tests.wallet;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.time.Duration;
import java.util.Optional;

import org.testng.SkipException;
import org.testng.annotations.Test;

import com.navo.qa.core.AppControl;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.WalletScreen;
import com.navo.qa.screens.WalletScreen.Transactions;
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

	/** Rows the wallet shows at first and adds per "Show More" ({@code WalletViewModel.DISPLAY_PAGE_SIZE}). */
	private static final int ROWS_PER_SHOW = 4;
	/** Taps at most: enough for 44 rows. */
	private static final int MAX_SHOW_MORE = 10;

	/**
	 * The wallet fetches every transaction at once and shows 4 more per "Show More", which shows while fewer rows are
	 * shown than the wallet has ({@code WalletFragment.observeViewModel}). So: 4 rows at first, each tap adds 1 to 4,
	 * and a tap that adds fewer than 4 showed the last ones, so "Show More" must hide.
	 */
	@Test(groups = "regression", description = "ORD-04: wallet Show More adds up to 4 transactions at a time and hides once all are shown")
	public void showMoreAddsFourTransactionsAtATime() {
		LoginFlow.ensureLoggedIn().waitLoaded();

		AppControl.openDeepLink("https://bizup.app/wallet");
		WalletScreen wallet = new WalletScreen().waitLoaded();
		Transactions shown = wallet.transactions();
		if (!shown.showMore()) {
			throw new SkipException("Wallet has " + shown.rows() + " transactions, all shown at once: Show More needs more than "
					+ ROWS_PER_SHOW);
		}
		assertEquals(shown.rows(), ROWS_PER_SHOW, "Wallet shows " + ROWS_PER_SHOW + " transactions at first (" + shown + ")");

		for (int i = 0; i < MAX_SHOW_MORE && shown.showMore(); i++) {
			Transactions after = wallet.showMore(shown, Duration.ofSeconds(10));
			int added = after.rows() - shown.rows();
			String step = "Show More #" + (i + 1) + ": " + shown + " -> " + after;
			assertTrue(added >= 1 && added <= ROWS_PER_SHOW, step + ": adds 1 to " + ROWS_PER_SHOW + " transactions");
			if (added < ROWS_PER_SHOW) {
				assertFalse(after.showMore(), step + ": hidden once the last transactions are shown");
			}
			shown = after;
		}
	}
}
