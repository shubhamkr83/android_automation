package com.navo.qa.tests.profile;

import static org.testng.Assert.assertFalse;

import org.testng.annotations.Test;

import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.ProfileScreen;
import com.navo.qa.screens.ProfileScreen.Field;
import com.navo.qa.tests.BaseTest;

public class ProfileTest extends BaseTest {

	@Test(groups = { "smoke", "regression" }, description = "PROF-01: Profile shows name, business, city and mobile")
	public void profileShowsUserDetails() {
		ProfileScreen profile = LoginFlow.ensureLoggedIn().waitLoaded().openProfile().waitContent();
		// Business falls back to "Guest" and city to "India" when empty, so every field has text.
		for (Field field : Field.values()) {
			assertFalse(profile.fieldText(field).trim().isEmpty(), field + " shown with text");
		}
	}
}
