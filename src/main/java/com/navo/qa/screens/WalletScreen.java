package com.navo.qa.screens;

import java.time.Duration;
import java.util.function.Supplier;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;

import com.navo.qa.core.BaseScreen;

import io.appium.java_client.Setting;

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

	/** FAQ section title; optional (data dependent). */
	private static final By FAQ = id("tvSectionFaq");

	/** The balance as displayed (e.g. "₹120"), waiting until it is filled in. */
	public String balanceText() {
		return waitFor().withMessage("Wallet balance stayed empty").until(d -> {
			String t = textOf(LANDMARK).trim();
			return t.isEmpty() ? null : t;
		});
	}

	/** Scrolls the wallet down once and returns the FAQ title, or empty when the wallet shows no FAQ. */
	public java.util.Optional<String> faqTitle() {
		swipe(Direction.UP);
		return all(FAQ).stream().filter(org.openqa.selenium.WebElement::isDisplayed).findFirst()
				.map(e -> e.getText().trim());
	}

	/** Loading shimmer; while it shows, the content ({@code contentContainer}) is gone. */
	private static final By SHIMMER = id("shimmerContainer");
	/** A transaction row ({@code item_wallet_transaction}, root has no id): its title. */
	private static final By TRANSACTION_ROW = descendant("rvTransactions", "tvTransactionTitle");
	/** "Show More" ({@code tvLoadMore}): shown while fewer rows are shown than the wallet has. */
	private static final By SHOW_MORE = id("tvLoadMore");

	/** The transaction rows the wallet shows (on screen or not) and whether "Show More" is shown. */
	public record Transactions(int rows, boolean showMore) {
		@Override
		public String toString() {
			return rows + " rows, Show More " + (showMore ? "shown" : "hidden");
		}
	}

	/**
	 * The transactions once loaded. The layout starts with an empty list and "Show More" visible, before the shimmer
	 * and the data, so that state never counts as loaded (it is also what a failed load leaves: the wait fails).
	 */
	public Transactions transactions() {
		return withOffScreenViews(() -> waitFor(Duration.ofSeconds(30))
				.withMessage("Wallet transactions did not load").until(d -> loadedTransactions()));
	}

	/**
	 * Taps "Show More" (scrolled into view) and returns the transactions once the row count has changed from
	 * {@code before}, or as they are after {@code within} if it never does.
	 */
	public Transactions showMore(Transactions before, Duration within) {
		scrollToId("tvLoadMore");
		tap(SHOW_MORE);
		return withOffScreenViews(() -> {
			try {
				return waitFor(within).until(d -> {
					Transactions now = loadedTransactions();
					return now != null && now.rows() != before.rows() ? now : null;
				});
			} catch (TimeoutException e) {
				return waitFor().withMessage("Wallet transactions did not load").until(d -> loadedTransactions());
			}
		});
	}

	/** Null while loading (shimmer, or the layout's initial empty list with "Show More"). */
	private Transactions loadedTransactions() {
		if (isPresent(SHIMMER) || !isPresent(LANDMARK)) {
			return null;
		}
		int rows = all(TRANSACTION_ROW).size();
		boolean more = isPresent(SHOW_MORE);
		return rows == 0 && more ? null : new Transactions(rows, more);
	}

	/**
	 * Runs {@code read} with UiAutomator reporting off-screen views too, so rows below the fold count. The rows sit in
	 * a wrap-content RecyclerView inside a NestedScrollView, so all of them are laid out; gone views stay unreported.
	 */
	private <T> T withOffScreenViews(Supplier<T> read) {
		driver.setSetting(Setting.ALLOW_INVISIBLE_ELEMENTS, true);
		try {
			return read.get();
		} finally {
			driver.setSetting(Setting.ALLOW_INVISIBLE_ELEMENTS, false);
		}
	}

	/** System back from a wallet opened from Settings ({@code tvWallet}); waits for Settings again. */
	public SettingsScreen backToSettings() {
		back();
		return new SettingsScreen().waitLoaded();
	}
}
