package com.navo.qa.screens;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;

import com.navo.qa.core.BaseScreen;

/**
 * "Sell on Navo" registration ({@code EditProfileActivity} → {@code UpdateProfileFragment}, {@code fragment_register}),
 * opened from Profile's {@code mbSell}. Next ({@code btnNext}) only validates and moves on to the interests screen
 * ({@code UpdateProfileFragment.kt:121-144}); nothing is saved before Finish on interests.
 */
public class SellRegistrationScreen extends BaseScreen {

	private static final By NEXT = id("btnNext");
	/**
	 * Back row: visible only in sell mode ({@code UpdateProfileFragment.setUI}); plain profile edit hides it and labels
	 * {@code btnNext} "Submit", whose click calls {@code register()} and saves the form.
	 */
	private static final By BACK_ROW = id("llBack");
	private static final java.util.Set<String> SUBMIT_LABELS = java.util.Set.of("Submit", "जमा करे");
	/**
	 * The "enter required info" toast: {@code @string/enter_info} in {@code values-en} and {@code values} (Hindi).
	 * UiAutomator2 exposes a toast as an {@code android.widget.Toast} node in the page source while it shows, but the
	 * found element cannot be read (getText answers "stale element": seen on device, Dec 2026), so the text is matched
	 * in the locator.
	 */
	private static final By ENTER_INFO_TOAST = By.xpath("//android.widget.Toast[@text='Please enter required info.'"
			+ " or @text='प्लीज जरूरी इनफो डालो।']");
	private static final Duration TOAST_TIMEOUT = Duration.ofSeconds(5);

	/** Fields Next requires (name, shop name, city); the app prefills them from the saved user. */
	public enum RequiredField {
		NAME("etName"), SHOP("etBizName"), CITY("etCity");

		final String resourceId;
		final By locator;

		RequiredField(String resourceId) {
			this.resourceId = resourceId;
			this.locator = id(resourceId);
		}
	}

	public SellRegistrationScreen waitLoaded() {
		visible(RequiredField.SHOP.locator);
		visible(NEXT);
		return this;
	}

	/**
	 * Required fields with no text. A {@code TextInputEditText} reports its hint as text while empty, so a field whose
	 * text equals its hint counts as empty.
	 */
	public List<RequiredField> emptyRequiredFields() {
		List<RequiredField> empty = new ArrayList<>();
		for (RequiredField field : RequiredField.values()) {
			if (isEmpty(scrollToId(field.resourceId))) {
				empty.add(field);
			}
		}
		return empty;
	}

	private static boolean isEmpty(WebElement field) {
		String text = field.getText() == null ? "" : field.getText().trim();
		String hint = field.getAttribute("hint");
		return text.isEmpty() || (hint != null && text.equals(hint.trim()));
	}

	/** The field's current text (the hint when empty). */
	public String text(RequiredField field) {
		return scrollToId(field.resourceId).getText();
	}

	/** Replaces the field's text (in the form only: nothing is saved before Finish). */
	public SellRegistrationScreen enter(RequiredField field, String value) {
		scrollToId(field.resourceId);
		type(field.locator, value);
		hideKeyboard();
		return this;
	}

	/** Taps Next while a required field is empty; true if the "enter required info" toast shows. */
	public boolean nextShowsRequiredInfoToast() {
		requireSellMode();
		// A toast from an earlier tap still in the page source would answer for this one. Presence, not visibility:
		// a toast node cannot be read once found (see ENTER_INFO_TOAST), so a visibility check calls it gone at once.
		waitFor(Duration.ofSeconds(10)).withMessage("An earlier 'enter required info' toast is still shown")
				.until(d -> d.findElements(ENTER_INFO_TOAST).isEmpty());
		tap(NEXT);
		return isPresentWithin(ENTER_INFO_TOAST, TOAST_TIMEOUT);
	}

	/** Throws unless this is the sell-on-Navo form: tapping "Submit" of the profile edit would save dummy data. */
	private void requireSellMode() {
		String label = textOf(NEXT).trim();
		if (!isShown(BACK_ROW, Duration.ofSeconds(3)) || SUBMIT_LABELS.contains(label)) {
			throw new IllegalStateException("Not the sell-on-Navo form (button reads '" + label
					+ "', back row shown: " + isPresent(BACK_ROW) + "); not tapping it");
		}
	}

	/** True while the registration form (shop name and Next) is shown, i.e. Next did not move on. */
	public boolean isOnForm() {
		return isShown(NEXT, Duration.ofSeconds(3)) && isPresent(RequiredField.SHOP.locator);
	}

	/** Taps Next with every required field filled; the app moves to the interests screen. */
	public SellInterestsScreen next() {
		requireSellMode();
		tap(NEXT);
		return new SellInterestsScreen().waitLoaded();
	}
}
