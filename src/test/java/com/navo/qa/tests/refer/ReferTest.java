package com.navo.qa.tests.refer;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

import org.testng.SkipException;
import org.testng.annotations.Test;

import com.navo.qa.core.AppControl;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.ReferScreen;
import com.navo.qa.screens.ReferScreen.Filter;
import com.navo.qa.tests.BaseTest;

public class ReferTest extends BaseTest {

	private static final String NINE_DIGITS = "900000000";
	/** Dummy number; it is only typed, never sent. */
	private static final String VALID_NUMBER = "9000000001";
	private static final String LEADING_ZERO = "0123456789";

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

	/**
	 * Send is re-evaluated on every change: enabled only for exactly 10 digits whose first digit is 1-9
	 * ({@code ReferEarnFragment.kt:231-234}). A leading 0 keeps it disabled, and emptying a valid number disables it
	 * again. Send is never tapped.
	 */
	@Test(groups = "regression", description = "REF-02: a number starting with 0, or a cleared one, keeps Invite disabled")
	public void sendDisabledForLeadingZeroAndCleared() {
		LoginFlow.ensureLoggedIn().waitLoaded();
		AppControl.openDeepLink("https://bizup.app/refer-earn");
		ReferScreen refer = new ReferScreen().waitLoaded();

		refer.enterPhone(LEADING_ZERO);
		assertEquals(refer.phoneText(), LEADING_ZERO, "Ten digits starting with 0 typed");
		assertFalse(refer.isSendEnabled(), "Invite disabled for a number starting with 0");

		refer.enterPhone(VALID_NUMBER);
		assertTrue(refer.isSendEnabled(), "Invite enabled for a valid 10-digit number");
		refer.clearPhone();
		assertFalse(refer.isSendEnabled(), "Invite disabled again after the number is cleared");
	}

	/**
	 * The input caps at 10 characters ({@code maxLength="10"}, {@code fragment_refer_earn.xml:262}): an 11th digit is
	 * dropped and the 10 kept still enable Invite. Send is never tapped.
	 */
	@Test(groups = "regression", description = "REF-02: an 11th digit is not accepted; the first 10 stay")
	public void eleventhDigitNotAccepted() {
		LoginFlow.ensureLoggedIn().waitLoaded();
		AppControl.openDeepLink("https://bizup.app/refer-earn");
		ReferScreen refer = new ReferScreen().waitLoaded();

		refer.enterPhone(VALID_NUMBER + "1");
		assertEquals(refer.phoneText(), VALID_NUMBER, "Only the first 10 of 11 typed digits kept");
		assertTrue(refer.isSendEnabled(), "Invite enabled for the 10 digits kept");
	}

	/**
	 * Each chip highlights when tapped and the pill shows the filtered count. Statuses other than joined/purchased map
	 * to pending ({@code ReferralStatus.fromString}), so the three filters partition the full list.
	 */
	@Test(groups = "regression", description = "REF-01: referral filter chips highlight and filter the count")
	public void referralChipsFilter() {
		LoginFlow.ensureLoggedIn().waitLoaded();
		AppControl.openDeepLink("https://bizup.app/refer-earn");
		ReferScreen refer = new ReferScreen().waitLoaded();
		assertTrue(refer.hasCountPill(), "Referral count pill shown");
		if (!refer.hasFilterChips()) {
			throw new SkipException("Referral filter chips not shown on this build: their HorizontalScrollView is "
					+ "visibility=gone in fragment_refer_earn");
		}

		Map<Filter, Integer> counts = new EnumMap<>(Filter.class);
		for (Filter filter : new Filter[] { Filter.PENDING, Filter.JOINED, Filter.PURCHASED, Filter.ALL }) {
			refer.filter(filter);
			assertEquals(refer.selectedFilter(), Optional.of(filter), "Chip highlighted after tapping " + filter);
			counts.put(filter, refer.referralCount());
		}

		int all = counts.get(Filter.ALL);
		assertEquals(counts.get(Filter.PENDING) + counts.get(Filter.JOINED) + counts.get(Filter.PURCHASED), all,
				"Pending + joined + purchased counts add up to all " + counts);
		assertEquals(refer.showsEmptyState(), all == 0, "Empty state shown exactly when there are no referrals " + counts);
	}
}
