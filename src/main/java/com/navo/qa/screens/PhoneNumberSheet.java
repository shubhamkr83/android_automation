package com.navo.qa.screens;

import java.time.Duration;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;

import com.navo.qa.core.BaseScreen;

import io.appium.java_client.android.nativekey.AndroidKey;
import io.appium.java_client.android.nativekey.KeyEvent;

/**
 * Phone number bottom sheet ({@code PhoneNumberBottomSheetFragment}).
 *
 * <p>Typing the 10th digit submits automatically (the app calls {@code btnSendOtp.callOnClick()} and then re-enables
 * the button, so an enabled Send button does not mean "not submitted"). On the <b>debug</b> build this logs in
 * directly (no OTP) and opens Home; release builds would show the OTP sheet instead, which is not modelled yet.
 */
public class PhoneNumberSheet extends BaseScreen {

	static final By PHONE_FIELD = id("etMobileNo");
	private static final By SEND = id("btnSendOtp");
	/** "Verifying" label shown while the login request is in flight. */
	private static final By VERIFYING = id("mtVerifying");

	/** Login after auto-submit can take a few seconds (install-referrer lookup, then the API call). */
	private static final Duration AUTO_SUBMIT_GRACE = Duration.ofSeconds(10);

	public PhoneNumberSheet waitLoaded() {
		visible(PHONE_FIELD);
		return this;
	}

	/**
	 * Types the number key by key (the field formats itself and auto-submits on the 10th digit). Taps Send only if,
	 * after a grace period, the sheet is still up and no request is in flight. Returns once the sheet is gone; the
	 * caller decides which screen to expect next.
	 */
	public void submitPhone(String tenDigits) {
		if (tenDigits == null || !tenDigits.matches("\\d{10}")) {
			throw new IllegalArgumentException("Phone number must be exactly 10 digits");
		}
		typeDigits(tenDigits);
		if (isGoneWithin(PHONE_FIELD, AUTO_SUBMIT_GRACE)) {
			return;
		}
		if (!isShown(VERIFYING, Duration.ofSeconds(1)) && isPresent(SEND)) {
			WebElement send = driver.findElement(SEND);
			if (send.isDisplayed() && send.isEnabled()) {
				log.info("Phone sheet still open {}s after the 10th digit; tapping Send", AUTO_SUBMIT_GRACE.getSeconds());
				send.click();
			}
		}
		waitGone(PHONE_FIELD);
	}

	/**
	 * Types fewer than 10 digits key by key. Nothing is submitted: the 10th digit is what auto-submits, and Send is
	 * enabled only from 10 digits ({@code PhoneNumberBottomSheetFragment.kt:164}, {@code android:enabled="false"} in
	 * {@code phone_number_bottom_sheet}).
	 */
	public PhoneNumberSheet typePartialNumber(String digits) {
		if (digits == null || !digits.matches("\\d{1,9}")) {
			throw new IllegalArgumentException("A partial number must be 1 to 9 digits");
		}
		typeDigits(digits);
		return this;
	}

	private void typeDigits(String digits) {
		tap(PHONE_FIELD);
		for (char c : digits.toCharArray()) {
			driver.pressKey(new KeyEvent(AndroidKey.valueOf("DIGIT_" + c)));
		}
	}

	public boolean isSendEnabled() {
		return visible(SEND).isEnabled();
	}

	/** Digits in the phone field; the app inserts a space after the fifth digit. */
	public String enteredDigits() {
		return textOf(PHONE_FIELD).replaceAll("\\D", "");
	}

	public boolean isShown(Duration within) {
		return isShown(PHONE_FIELD, within);
	}

	/** True once the phone field's raw text, formatting space included, is exactly {@code expected}. */
	public boolean showsText(String expected) {
		try {
			waitFor(Duration.ofSeconds(5)).until(d -> expected.equals(d.findElement(PHONE_FIELD).getText()));
			return true;
		} catch (TimeoutException e) {
			return false;
		}
	}

	/** Presses the keyboard's delete key once. */
	public PhoneNumberSheet pressBackspace() {
		driver.pressKey(new KeyEvent(AndroidKey.DEL));
		return this;
	}
}
