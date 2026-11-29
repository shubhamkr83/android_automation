package com.navo.qa.tests.profile;

import static org.testng.Assert.assertFalse;

import org.testng.annotations.Test;

import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.ProfileScreen;
import com.navo.qa.screens.ProfileScreen.Field;
import com.navo.qa.tests.BaseTest;

public class ProfileTest extends BaseTest {

	@Test(groups = { "smoke", "regression" }, description = "PROF-01: Profile shows name, city and mobile")
	public void profileShowsUserDetails() {
		ProfileScreen profile = LoginFlow.ensureLoggedIn().waitLoaded().openProfile().waitContent();
		// City falls back to "India" when empty. Business is not required: tvBusiness sits inside llCard, which the
		// app hides (ProfileFragment.kt:285-292), so it is not on screen for most accounts.
		for (Field field : new Field[] { Field.NAME, Field.CITY, Field.MOBILE }) {
			assertFalse(profile.fieldText(field).trim().isEmpty(), field + " shown with text");
		}
	}
}
