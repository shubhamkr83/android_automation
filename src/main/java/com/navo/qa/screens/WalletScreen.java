package com.navo.qa.screens;

import java.time.Duration;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

/**
 * NCash wallet ({@code WalletFragment}, {@code wallet_fragment}), opened from the Home header pill {@code llWallet},
 * Profile, Settings or the {@code https://bizup.app/wallet} deep link. The content (balance card) replaces a shimmer
 * once the wallet loads.
 */
public class WalletScreen extends BaseScreen {

	/** Balance amount in the wallet card; only this layout has it. */
	static final By LANDMARK = id("tvWalletBalance");

	/** Waits for the balance card, clearing the in-app rating sheet if it covers the screen first. */
	public WalletScreen waitLoaded() {
		SystemDialogs dialogs = new SystemDialogs();
		for (int i = 0; i < 3; i++) {
			By seen = waitForAny(Duration.ofSeconds(30), LANDMARK, SystemDialogs.RATING_NOT_NOW)
					.orElseThrow(() -> new IllegalStateException("Wallet did not open"));
			if (seen == LANDMARK) {
				return this;
			}
			dialogs.dismissRatingIfShown(Duration.ofSeconds(1));
		}
		throw new IllegalStateException("Rating sheet kept covering the wallet");
	}

	public boolean isLoaded(Duration within) {
		return isShown(LANDMARK, within);
	}

	/** Text of the wallet balance ({@code tvWalletBalance}). */
	public String balanceText() {
		return visible(LANDMARK).getText();
	}
}
