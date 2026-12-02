package com.navo.qa.screens;

import java.time.Duration;

import org.openqa.selenium.By;
import org.openqa.selenium.Rectangle;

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
	/** Checkbox of an interest row ({@code interest_item}) inside the list {@code rvCategory}. */
	private static final By INTEREST_CHECKBOX = descendant("rvCategory", "checkBox");
	/**
	 * Hard-coded toast text (not a string resource), matched in the locator: a found toast element cannot be read
	 * (see {@link SellRegistrationScreen}).
	 */
	private static final By SELECT_INTEREST_TOAST = By.xpath("//android.widget.Toast[contains(@text, 'Select at least 1 interest')]");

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
		tapFinish();
		return isPresentWithin(SELECT_INTEREST_TOAST, Duration.ofSeconds(5));
	}

	/**
	 * Taps Finish in the top quarter of its rect. On the Galaxy A20 (Dec 2026) the bottom bar is drawn partly below the
	 * screen area UiAutomator works in (Finish's rect starts at y=1434, UiAutomator's area ends at 1423), so its
	 * visible bounds are empty and an element click lands nowhere; the top of the button is on screen.
	 */
	private void tapFinish() {
		Rectangle finish = clickable(FINISH).getRect();
		for (var checkbox : all(INTEREST_CHECKBOX)) {
			if ("true".equals(checkbox.getAttribute("checked"))) {
				throw new IllegalStateException("An interest is already selected; Finish would register the account as a"
						+ " seller. Not tapping Finish.");
			}
		}
		tapAt(finish.x + finish.width / 2, finish.y + finish.height / 4);
	}

	/** Back to the registration form. */
	public SellRegistrationScreen backToRegistration() {
		back();
		return new SellRegistrationScreen().waitLoaded();
	}
}
