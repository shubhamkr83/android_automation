package com.navo.qa.tests.profile;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.testng.SkipException;
import org.testng.annotations.Test;

import com.navo.qa.reporting.KnownBug;
import com.navo.qa.core.AppControl;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.AddressFormDialog;
import com.navo.qa.screens.CartScreen;
import com.navo.qa.screens.HomeScreen;
import com.navo.qa.screens.ProductListingScreen;
import com.navo.qa.screens.ProductScreen;
import com.navo.qa.screens.ProfileScreen;
import com.navo.qa.screens.ProfileScreen.Entry;
import com.navo.qa.screens.ProfileScreen.Field;
import com.navo.qa.screens.ProfileScreen.Language;
import com.navo.qa.screens.ReferScreen;
import com.navo.qa.screens.SellInterestsScreen;
import com.navo.qa.screens.SellRegistrationScreen;
import com.navo.qa.screens.SellRegistrationScreen.RequiredField;
import com.navo.qa.screens.TvScreen.Destination;
import com.navo.qa.screens.VisitedVideosScreen;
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
	 *
	 * <p>Known app defect (build 4.1.4, seen on device Dec 2026): when the app was cold-started in English, tapping
	 * Hindi saves the choice and relaunches to Home, but the static strings stay English (Profile still reads "Your
	 * Profile", also after reopening it) until the next cold start. Switching after a Hindi cold start works. This
	 * test then fails at "Profile title after choosing Hindi", which is the defect, not a wait problem.
	 */
	@Test(groups = "regression", description = "PROF-02: Hindi from Profile re-renders strings; English switches back")
	public void languageSwitchChangesStrings() {
		ProfileScreen profile = LoginFlow.ensureLoggedIn().waitLoaded().openProfile().waitContent();
		assertEquals(profile.title(), TITLE_ENGLISH, "Profile starts in English");

		boolean backInEnglish = false;
		Throwable primary = null;
		try {
			profile = profile.switchLanguage(Language.HINDI);
			// App bug #10: after a cold start in English the switch saves but the strings stay English.
			String titleAfterHindi = profile.title();
			KnownBug.check(10, "language switch does not apply after an English cold start",
					TITLE_ENGLISH.equals(titleAfterHindi)
							&& profile.selectedLanguage().equals(Optional.of(Language.HINDI)), // choice saved, text not
					() -> assertEquals(titleAfterHindi, TITLE_HINDI, "Profile title after choosing Hindi"));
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
	 * tapped. The test checks the dialog shows every required field and Save, that the fields the account has data
	 * for (its saved delivery address) are prefilled, and that it closes without saving. Shop name is only required
	 * to be shown: it is prefilled from the locally stored shop name, which the test account does not have (empty
	 * on device, Dec 2026), and the account's data is not the test's to change.
	 */
	@Test(groups = "regression", description = "PROF-03: Edit details opens the address form prefilled; closes without saving")
	public void editDetailsDialogValidates() {
		ProfileScreen profile = LoginFlow.ensureLoggedIn().waitLoaded().openProfile().waitContent();
		AddressFormDialog form = profile.openEditDetails();

		assertTrue(form.hasSaveButton(), "Save button shown on the address form");
		assertEquals(form.requiredFieldsNotShown(), Collections.emptyList(), "Required fields shown on the address form");
		assertEquals(form.emptyFieldsAfter(Duration.ofSeconds(15), AddressFormDialog.RequiredField.SAVED_ADDRESS), Collections.emptyList(),
				"Saved-address fields prefilled from the account");

		form.close().waitContent();
	}

	/**
	 * Stops before registering: Finish is tapped only with no interest selected. Dummy values go only into required
	 * fields the account leaves empty; when none is empty, the shop name is cleared in the form to exercise the
	 * validation and then typed back (Next saves nothing).
	 */
	@Test(groups = "regression", description = "PROF-04: Sell on Navo validates the form and the interests step without registering")
	public void sellOnNavoValidatesWithoutRegistering() {
		ProfileScreen profile = LoginFlow.ensureLoggedIn().waitLoaded().openProfile().waitContent();
		SellRegistrationScreen form = profile.openSellOnNavo();

		List<RequiredField> empty = form.emptyRequiredFields();
		String clearedShop = null;
		if (empty.isEmpty()) {
			clearedShop = form.text(RequiredField.SHOP);
			form.enter(RequiredField.SHOP, "");
		}
		assertTrue(form.nextShowsRequiredInfoToast(), "'Please enter required info' toast with an empty required field "
				+ (empty.isEmpty() ? "(shop name cleared)" : empty));

		if (clearedShop != null) {
			form.enter(RequiredField.SHOP, clearedShop);
		}
		for (RequiredField field : empty) {
			form.enter(field, DUMMY.get(field));
		}
		assertEquals(form.emptyRequiredFields(), Collections.emptyList(), "Required fields filled before Next");

		SellInterestsScreen interests = form.next();
		assertTrue(interests.finishWithoutInterestShowsToast(), "'Select at least 1 interest' toast on Finish with none selected");

		interests.backToRegistration().back();
		// Profile is still scrolled down to Sell on Navo, so its title is off screen: wait for its content.
		profile.waitContent();
	}

	/**
	 * Any pincode that is not 6 digits clears City and State ({@code AddressFormDialogFragment.kt:140-148}). The form is
	 * closed without saving, and reopening it must show the account's pincode again (nothing was saved).
	 */
	@Test(groups = "regression", description = "PROF-03: a pincode shortened below 6 digits clears City and State; closing discards it")
	public void shortPincodeClearsCityAndState() {
		ProfileScreen profile = LoginFlow.ensureLoggedIn().waitLoaded().openProfile().waitContent();
		AddressFormDialog form = profile.openEditDetails();
		List<AddressFormDialog.RequiredField> pinCityState = List.of(AddressFormDialog.RequiredField.PINCODE,
				AddressFormDialog.RequiredField.CITY, AddressFormDialog.RequiredField.STATE);
		if (!form.emptyFieldsAfter(Duration.ofSeconds(15), pinCityState).isEmpty()) {
			form.close();
			throw new SkipException("Address form has no saved pincode, city and state to clear (needs a saved delivery address)");
		}
		String pincode = form.text(AddressFormDialog.RequiredField.PINCODE).trim();
		assertEquals(pincode.length(), 6, "Saved pincode has 6 digits: '" + pincode + "'");

		String shortened = pincode.substring(0, 5);
		form.enter(AddressFormDialog.RequiredField.PINCODE, shortened);
		assertEquals(form.text(AddressFormDialog.RequiredField.PINCODE), shortened, "Pincode shortened to 5 digits");
		assertEquals(form.text(AddressFormDialog.RequiredField.CITY), "", "City cleared by the short pincode");
		assertEquals(form.text(AddressFormDialog.RequiredField.STATE), "", "State cleared by the short pincode");

		profile = form.close().waitContent();
		form = profile.openEditDetails();
		assertEquals(form.emptyFieldsAfter(Duration.ofSeconds(15), pinCityState), Collections.emptyList(),
				"Pincode, city and state prefilled again after closing without saving");
		assertEquals(form.text(AddressFormDialog.RequiredField.PINCODE).trim(), pincode, "Saved pincode unchanged");
		form.close().waitContent();
	}

	/**
	 * Next trims name, shop name and city before checking them ({@code UpdateProfileFragment.kt:121-125}). Each case
	 * makes exactly one field invalid (empty fields are first filled with dummies, in the form only), expects the "enter
	 * required info" toast with the form still shown, then puts the field back. Next never succeeds, so nothing is
	 * saved; Back closes the form.
	 */
	@Test(groups = "regression", description = "PROF-04: Sell on Navo rejects a blank or whitespace-only name, shop name or city")
	public void sellOnNavoRejectsBlankFields() {
		ProfileScreen profile = LoginFlow.ensureLoggedIn().waitLoaded().openProfile().waitContent();
		SellRegistrationScreen form = profile.openSellOnNavo();
		for (RequiredField field : form.emptyRequiredFields()) {
			form.enter(field, DUMMY.get(field));
		}
		assertEquals(form.emptyRequiredFields(), Collections.emptyList(), "Required fields filled before the checks");

		Object[][] cases = { { RequiredField.NAME, "" }, { RequiredField.CITY, "" }, { RequiredField.SHOP, "   " },
				{ RequiredField.CITY, "   " } };
		for (Object[] c : cases) {
			RequiredField field = (RequiredField) c[0];
			String value = (String) c[1];
			String label = field + (value.isEmpty() ? " empty" : " whitespace-only");
			String before = form.text(field);
			form.enter(field, value);
			assertTrue(form.nextShowsRequiredInfoToast(), "'Please enter required info' toast with " + label);
			assertTrue(form.isOnForm(), "Registration form still shown after Next with " + label);
			form.enter(field, before);
		}

		form.back();
		profile.waitContent();
	}

	private static final Map<RequiredField, String> DUMMY = Map.of(RequiredField.NAME, "QA Test", RequiredField.SHOP,
			"QA Shop", RequiredField.CITY, "Delhi");

	/**
	 * Shown-check only: tapping KYC opens WhatsApp, which the tests never do. Skips when the build hides the button
	 * ({@code mbKyc} not on Profile after scrolling: build 4.1.4 on device, Dec 2026).
	 */
	@Test(groups = "regression", description = "PROF-05: KYC button shown on Profile (not tapped)")
	public void kycButtonShown() {
		ProfileScreen profile = LoginFlow.ensureLoggedIn().waitLoaded().openProfile().waitContent();
		if (!profile.hasEntry(Entry.KYC)) {
			throw new SkipException("KYC button is hidden in this build (fragment_profile/mbKyc)");
		}
		assertTrue(profile.isEntryShown(Entry.KYC), "KYC button (mbKyc) shown on Profile");
	}

	/**
	 * Shown-check only: the banner opens an external link, which the tests never do. Skips when Profile has no banner
	 * (RC {@code wa_community_banner} empty, or not a seller account).
	 */
	@Test(groups = "regression", description = "PROF-06: WhatsApp community banner shown on Profile (not tapped)")
	public void communityBannerShown() {
		ProfileScreen profile = LoginFlow.ensureLoggedIn().waitLoaded().openProfile().waitContent();
		if (!profile.hasEntry(Entry.COMMUNITY)) {
			throw new SkipException("Community banner is hidden in this build (fragment_profile/ivJoinCommunity: RC "
					+ "wa_community_banner, sellers only)");
		}
		assertTrue(profile.isEntryOnScreen(Entry.COMMUNITY),
				"Community banner (ivJoinCommunity) displayed with a non-empty box on screen");
	}

	/**
	 * Whether the account has a cart is read from Home's cart pill (shown only when the server cart has items). The
	 * shortcut itself checks the locally stored cart id, so a pill/id mismatch fails here. Never taps Place Order.
	 */
	@Test(groups = "regression", description = "PROF-07: Parcel shortcut opens the cart when there is one, else does nothing")
	public void parcelShortcutOpensCart() {
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded();
		boolean hasCart = home.hasCartPill(Duration.ofSeconds(10));
		ProfileScreen profile = home.openProfile().waitContent();
		if (!profile.hasEntry(Entry.PARCEL)) {
			throw new SkipException("Parcel shortcut (mbParcel) not shown on this build: visibility=gone in fragment_profile");
		}

		if (hasCart) {
			CartScreen cart = profile.openParcelCart();
			assertTrue(cart.hasItems(), "Cart opened from the parcel shortcut lists items");
		} else {
			assertTrue(profile.parcelTapStaysOnProfile(Duration.ofSeconds(5)), "Parcel shortcut with no cart stays on Profile");
		}
	}

	/** Needs watched videos on the test account; skips for one-day-delivery accounts, where Profile hides the card. */
	@Test(groups = "regression", description = "TV-04: Profile View all lists visited videos; a video opens TV; Back returns")
	public void visitedVideosOpenTv() {
		ProfileScreen profile = LoginFlow.ensureLoggedIn().waitLoaded().openProfile().waitContent();
		if (!profile.hasEntry(Entry.VISITED_VIDEOS)) {
			throw new SkipException("Visited videos is hidden for this account (fragment_profile/mbViewAll: one-day-delivery)");
		}
		VisitedVideosScreen visited = profile.openVisitedVideos();
		assertTrue(visited.hasVideos(), "Visited videos list shows a video (needs watched videos on the test account)");

		// Fails unless the TV pager (view_pager_stories) shows.
		visited.openFirstVideo();
		visited.backFromTv();
		assertTrue(visited.hasVideos(), "Visited videos list shown again after Back from TV");
		visited.leave();
	}

	/** Skips when Profile hides the continue-watching strip (one-day-delivery) or the account has no journey. */
	@Test(groups = "regression", description = "PROF-08: a continue-watching card opens its listing; Back returns to Profile")
	public void continueWatchingOpensListing() {
		ProfileScreen profile = LoginFlow.ensureLoggedIn().waitLoaded().openProfile().waitContent();
		if (!profile.hasContinueWatching()) {
			throw new SkipException("Continue watching is hidden or empty for this account (fragment_profile/rvVideos)");
		}
		Destination opened = profile.openContinueWatching();
		if (opened == Destination.LISTING) {
			assertTrue(new ProductListingScreen().hasProducts(), "Opened listing shows at least one product card");
		} else {
			assertFalse(new ProductScreen().title().isEmpty(), "Opened product page shows a product title");
		}
		profile.backFromDestination();
	}

	@Test(groups = "regression", description = "PROF-09: Profile refer banner opens Refer & earn")
	public void referBannerOpensReferEarn() {
		ProfileScreen profile = LoginFlow.ensureLoggedIn().waitLoaded().openProfile().waitContent();
		ReferScreen refer = profile.openReferBanner();
		assertTrue(refer.hasCountPill(), "Refer & earn shows its referral count pill");
	}

	/** The banner navigates to Refer & earn on top of Profile ({@code ui/profile/ProfileFragment.kt:558-560}). */
	@Test(groups = "regression", description = "PROF-09: Back from Refer & earn returns to Profile")
	public void backFromReferReturnsToProfile() {
		ProfileScreen profile = LoginFlow.ensureLoggedIn().waitLoaded().openProfile().waitContent();
		ReferScreen refer = profile.openReferBanner();

		// Fails unless Profile's content shows again.
		profile = refer.backToProfile();
		assertFalse(refer.isLoaded(Duration.ofSeconds(1)), "Refer & earn closed after Back");
		assertTrue(profile.hasEntry(Entry.REFER_BANNER), "Profile shows its refer banner again after Back");
	}
}
