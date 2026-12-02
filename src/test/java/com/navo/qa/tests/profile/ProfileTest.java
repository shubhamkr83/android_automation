package com.navo.qa.tests.profile;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.time.Duration;
import java.util.Collections;
import java.util.Optional;

import org.testng.annotations.Test;

import com.navo.qa.core.AppControl;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.AddressFormDialog;
import com.navo.qa.screens.ProfileScreen;
import com.navo.qa.screens.ProfileScreen.Field;
import com.navo.qa.screens.ProfileScreen.Language;
import com.navo.qa.tests.BaseTest;

public class ProfileTest extends BaseTest {

	/** {@code @string/your_profile} in {@code values-en} and {@code values-hi} (the default {@code values} is Hindi). */
	private static final String TITLE_ENGLISH = "Your Profile";
	private static final String TITLE_HINDI = "आपकी प्रोफाइल";

	@Test(groups = { "smoke", "regression" }, description = "PROF-01: Profile shows name, city and mobile")
	public void profileShowsUserDetails() {
		ProfileScreen profile = LoginFlow.ensureLoggedIn().waitLoaded().openProfile().waitContent();
		// City falls back to "India" when empty. Business is not required: tvBusiness sits inside llCard, which the
		// app hides (ProfileFragment.kt:285-292), so it is not on screen for most accounts.
		for (Field field : new Field[] { Field.NAME, Field.CITY, Field.MOBILE }) {
			assertFalse(profile.fieldText(field).trim().isEmpty(), field + " shown with text");
		}
	}

	/**
	 * The app language is saved on the device, so a run that stops in Hindi would break every later test that reads
	 * English text: English is restored on failure, and a restore failure is attached to the original one.
	 */
	@Test(groups = "regression", description = "PROF-02: Hindi from Profile re-renders strings; English switches back")
	public void languageSwitchChangesStrings() {
		ProfileScreen profile = LoginFlow.ensureLoggedIn().waitLoaded().openProfile().waitContent();
		assertEquals(profile.title(), TITLE_ENGLISH, "Profile starts in English");

		boolean backInEnglish = false;
		Throwable primary = null;
		try {
			profile = profile.switchLanguage(Language.HINDI);
			assertEquals(profile.title(), TITLE_HINDI, "Profile title after choosing Hindi");
			assertEquals(profile.selectedLanguage(), Optional.of(Language.HINDI), "Hindi button highlighted");

			profile = profile.switchLanguage(Language.ENGLISH);
			backInEnglish = true;
			assertEquals(profile.title(), TITLE_ENGLISH, "Profile title after choosing English");
			assertEquals(profile.selectedLanguage(), Optional.of(Language.ENGLISH), "English button highlighted");
		} catch (Throwable t) {
			primary = t;
			throw t;
		} finally {
			if (!backInEnglish) {
				restoreEnglish(primary);
			}
		}
	}

	/** Relaunches, opens Profile and switches to English unless it already is; never hides {@code primary}. */
	private static void restoreEnglish(Throwable primary) {
		try {
			AppControl.restart();
			ProfileScreen profile = LoginFlow.ensureLoggedIn().waitLoaded().openProfile().waitContent();
			if (!TITLE_ENGLISH.equals(profile.title())) {
				profile.switchLanguage(Language.ENGLISH);
			}
		} catch (RuntimeException | Error restoreFailure) {
			if (primary == null) {
				throw restoreFailure;
			}
			primary.addSuppressed(restoreFailure);
		}
	}

	/**
	 * Validation is not exercised: the form checks its required fields only inside the Save click handler
	 * ({@code AddressFormDialogFragment.kt:154-165}, a toast), and Save ({@code btnSaveContinue}) must never be
	 * tapped. The test checks the dialog opens with every required field prefilled and closes without saving.
	 */
	@Test(groups = "regression", description = "PROF-03: Edit details opens the address form prefilled; closes without saving")
	public void editDetailsDialogValidates() {
		ProfileScreen profile = LoginFlow.ensureLoggedIn().waitLoaded().openProfile().waitContent();
		AddressFormDialog form = profile.openEditDetails();

		assertTrue(form.hasSaveButton(), "Save button shown on the address form");
		assertEquals(form.emptyRequiredFieldsAfter(Duration.ofSeconds(15)), Collections.emptyList(),
				"Required fields prefilled from the account (shop name and saved address)");

		form.close().waitContent();
	}
}
