package com.navo.qa.screens;

import java.time.Duration;

import org.openqa.selenium.By;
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
		tap(PHONE_FIELD);
		for (char c : tenDigits.toCharArray()) {
			driver.pressKey(new KeyEvent(AndroidKey.valueOf("DIGIT_" + c)));
		}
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
}
