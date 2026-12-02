package com.navo.qa.tests.refer;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import org.testng.annotations.Test;

import com.navo.qa.core.AppControl;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.ReferScreen;
import com.navo.qa.tests.BaseTest;

public class ReferTest extends BaseTest {

	private static final String NINE_DIGITS = "900000000";
	/** Dummy number; it is only typed, never sent. */
	private static final String VALID_NUMBER = "9000000001";

	/**
	 * Opened through the deep link: Profile's {@code ivRefer} is hidden in the layout. Send is enabled in the layout
	 * until the input first changes, so only states after typing are checked.
	 */
	@Test(groups = "regression", description = "REF-02: Invite is enabled only for a valid 10-digit number")
	public void sendEnabledOnlyForValidNumber() {
		LoginFlow.ensureLoggedIn().waitLoaded();
		AppControl.openDeepLink("https://bizup.app/refer-earn");
		ReferScreen refer = new ReferScreen().waitLoaded();

		refer.enterPhone(NINE_DIGITS);
		assertEquals(refer.phoneText(), NINE_DIGITS, "Nine digits typed");
		assertFalse(refer.isSendEnabled(), "Invite disabled for 9 digits");

		refer.enterPhone(VALID_NUMBER);
		assertEquals(refer.phoneText(), VALID_NUMBER, "Ten digits typed");
		assertTrue(refer.isSendEnabled(), "Invite enabled for a valid 10-digit number");
	}
}
