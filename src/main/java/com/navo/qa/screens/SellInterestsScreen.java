package com.navo.qa.screens;

import java.time.Duration;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

/**
 * Interests step of "Sell on Navo" ({@code UpdateInterestsFragment}, {@code fragment_interests}).
 *
 * <p><b>Never select an interest and tap Finish</b>: with an interest selected Finish registers the account as a
 * seller ({@code register()}). The selection list ({@code catList}) fills only from item taps
 * ({@code UpdateInterestsFragment.kt:101-106}); this class never taps an item, so Finish only shows the
 * "Select at least 1 interest" toast ({@code UpdateInterestsFragment.kt:91-98}).
 */
public class SellInterestsScreen extends BaseScreen {

	private static final By FINISH = id("btnFinish");
	private static final By BACK_TO_REGISTER = id("ivBackToRegister");
	private static final By TOAST = By.xpath("//android.widget.Toast");
	/** Hard-coded toast text (not a string resource). */
	private static final String SELECT_INTEREST = "Select at least 1 interest";

	public SellInterestsScreen waitLoaded() {
		visible(BACK_TO_REGISTER);
		visible(FINISH);
		return this;
	}

	/**
	 * Taps Finish with no interest selected (no item is ever tapped here) and returns whether the
	 * "Select at least 1 interest" toast shows. Waits for that text, so a toast left over from the previous step
	 * does not count.
	 */
	public boolean finishWithoutInterestShowsToast() {
		tap(FINISH);
		try {
			waitFor(Duration.ofSeconds(5)).until(d -> d.findElements(TOAST).stream()
					.anyMatch(t -> t.getText() != null && t.getText().contains(SELECT_INTEREST)));
			return true;
		} catch (org.openqa.selenium.TimeoutException e) {
			return false;
		}
	}

	/** Back to the registration form. */
	public SellRegistrationScreen backToRegistration() {
		back();
		return new SellRegistrationScreen().waitLoaded();
	}
}
