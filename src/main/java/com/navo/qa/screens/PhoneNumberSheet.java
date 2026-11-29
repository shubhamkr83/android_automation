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
 * <p>Typing the 10th digit submits automatically. On the <b>debug</b> build this logs in directly (no OTP) and
 * opens Home; release builds would show the OTP sheet instead, which this framework does not model yet.
 */
public class PhoneNumberSheet extends BaseScreen {

	static final By PHONE_FIELD = id("etMobileNo");
	private static final By SEND = id("btnSendOtp");

	public PhoneNumberSheet waitLoaded() {
		visible(PHONE_FIELD);
		return this;
	}

	/**
	 * Types the number key by key (the field formats itself as you type and auto-submits on the 10th digit), and
	 * taps Send only if the sheet is still waiting afterwards. Returns once the sheet is gone; the caller decides
	 * which screen to expect next.
	 */
	public void submitPhone(String tenDigits) {
		if (tenDigits == null || !tenDigits.matches("\\d{10}")) {
			throw new IllegalArgumentException("Phone number must be exactly 10 digits");
		}
		tap(PHONE_FIELD);
		for (char c : tenDigits.toCharArray()) {
			driver.pressKey(new KeyEvent(AndroidKey.valueOf("DIGIT_" + c)));
		}
		if (isShown(PHONE_FIELD, Duration.ofSeconds(3)) && isPresent(SEND)) {
			WebElement send = driver.findElement(SEND);
			if (send.isDisplayed() && send.isEnabled()) {
				log.info("Phone sheet did not auto-submit; tapping Send");
				send.click();
			}
		}
		waitGone(PHONE_FIELD);
	}
}
