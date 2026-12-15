package com.navo.qa.screens;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;

import com.navo.qa.core.BaseScreen;

/**
 * Address form ({@code AddressFormDialogFragment}, {@code address_form_layout}), opened from Profile's edit-details
 * pencil. Read-only: never tap Save ({@code btnSaveContinue}), which updates the account's address. The form has no
 * close icon of its own (only the shop-name step has {@code ivCloseShopName}); the dialog is cancelable, so Back
 * closes it without saving.
 */
public class AddressFormDialog extends BaseScreen {

	/**
	 * Close icon of the shop-name step ({@code view_shop_name_step}), shown first when the shop-name experiment is on
	 * ({@code AddressFormDialogFragment.kt:116,126,377}); it dismisses the whole form.
	 */
	private static final By SHOP_NAME_CLOSE = id("ivCloseShopName");

	/** Save button: asserted present, never tapped. */
	private static final By SAVE = id("btnSaveContinue");

	/**
	 * The fields Save requires ({@code AddressFormDialogFragment.kt:161}). Prefilled from the account: shop from
	 * {@code userPreferences.shopName}, the rest from the saved cart address ({@code observeCartAddress}); city and
	 * state are then refreshed from the pincode serviceability check.
	 */
	public enum RequiredField {
		SHOP("etShop"), ROAD("etRoad"), PINCODE("etPincode"), CITY("etCity"), STATE("etState");

		/**
		 * Fields prefilled from the account's saved delivery address. Shop is not among them: it comes from the
		 * locally stored shop name, which an account may not have.
		 */
		public static final Set<RequiredField> SAVED_ADDRESS = EnumSet.of(ROAD, PINCODE, CITY, STATE);

		final By locator;

		RequiredField(String resourceId) {
			this.locator = id(resourceId);
		}
	}

	public AddressFormDialog waitLoaded() {
		visible(RequiredField.ROAD.locator);
		return this;
	}

	/** Waits for the form on either step (shop name or address); fails if neither shows. */
	public AddressFormDialog waitOpened() {
		if (!waitForAny(Duration.ofSeconds(15), SHOP_NAME_CLOSE, RequiredField.ROAD.locator).isPresent()) {
			throw new IllegalStateException("Address form did not open");
		}
		return this;
	}

	/** True while either step of the form is on screen. */
	public boolean isOpen() {
		return isPresent(SHOP_NAME_CLOSE) || isPresent(RequiredField.ROAD.locator);
	}

	public boolean hasSaveButton() {
		return isShown(SAVE, Duration.ofSeconds(5));
	}

	/** Required fields that are not on screen (absent or not displayed). */
	public List<RequiredField> requiredFieldsNotShown() {
		List<RequiredField> missing = new ArrayList<>();
		for (RequiredField field : RequiredField.values()) {
			if (all(field.locator).stream().noneMatch(e -> e.isDisplayed())) {
				missing.add(field);
			}
		}
		return missing;
	}

	/**
	 * Waits up to {@code within} for each of {@code fields} to show text (the prefill arrives from an API call), then
	 * returns the ones still empty. The fields have no hint, so an empty field reads as "".
	 */
	public List<RequiredField> emptyFieldsAfter(Duration within, Collection<RequiredField> fields) {
		try {
			waitFor(within).until(d -> emptyFields(fields).isEmpty());
		} catch (TimeoutException e) {
			// Not a failure here: the caller asserts on the returned list, which names the empty fields.
		}
		return emptyFields(fields);
	}

	private List<RequiredField> emptyFields(Collection<RequiredField> fields) {
		List<RequiredField> empty = new ArrayList<>();
		for (RequiredField field : fields) {
			if (textOf(field.locator).trim().isEmpty()) {
				empty.add(field);
			}
		}
		return empty;
	}

	/** The field's current text ("" when empty: the fields have no hint). */
	public String text(RequiredField field) {
		return textOf(field.locator);
	}

	/**
	 * Replaces the field's text in the form only (Save is never tapped). Any pincode that is not 6 digits makes the
	 * app clear City and State ({@code AddressFormDialogFragment.kt:140-148}).
	 */
	public AddressFormDialog enter(RequiredField field, String value) {
		type(field.locator, value);
		hideKeyboard();
		return this;
	}

	/** Closes the form with Back (no save) and returns Profile. */
	public ProfileScreen close() {
		hideKeyboard();
		back();
		waitGone(RequiredField.ROAD.locator);
		return new ProfileScreen().waitLoaded();
	}

	/**
	 * Closes the form opened from the Home header without saving: the shop-name step's close icon if that step shows,
	 * otherwise Back (the dialog is cancelable). Returns Home.
	 */
	public HomeScreen closeToHome() {
		hideKeyboard();
		if (!tapIfShown(SHOP_NAME_CLOSE, Duration.ofSeconds(1))) {
			back();
		}
		waitGone(SHOP_NAME_CLOSE);
		waitGone(RequiredField.ROAD.locator);
		return new HomeScreen().waitLoaded();
	}
}
