# Navo Buyer App: Android Automation

End-to-end UI tests for the Navo (formerly Bizup) buyer Android app (debug build `com.sot.bizup.debug`), built on
Appium (UiAutomator2), TestNG and Java 17. They run on a local device/emulator or on BrowserStack App Automate,
and produce an Extent HTML report with an optional email summary.

> **Status (2026-12-31):** 59 of the 84 catalogued flows are automated (smoke: 16 tests, green on a phone in
> ~10 min; regression selects 153 tests; unit: 134 framework self-tests). Known app bugs #10–#17 are reported as **KNOWN BUG** (a skip), not as
> failures. Flows still waiting on test data (coupon key, second account, banners, orders) skip with the reason.
> Branch `new_version` targets app 4.1.x; the old 2.16.x/3.0.x tests remain on `main`.

## Coverage

Full catalogue of app flows (84, with priority, suite, status, last safe step and source references): [docs/flows.md](docs/flows.md).

| Test | Flow | Suite |
|---|---|---|
| `AppLaunchTest.appLaunches` | - | smoke, regression |
| `LoginTest.freshLoginInEnglishLandsOnHome` | AUTH-01 | smoke, regression |
| `LoginTest.shortPhoneNumberKeepsSendDisabled` | AUTH-01 (< 10 digits) | regression |
| `LoginTest.freshLoginInHindiLandsOnHome` | AUTH-02 | regression |
| `LogoutTest.logoutReturnsToLanguagePickerAndStaysLoggedOut` | AUTH-03 | regression |
| `LogoutTest.logoutNoKeepsUserLoggedIn` | AUTH-03 / SET-01 | regression |
| `LogoutTest.loginAgainAfterLogoutLandsOnHome` | AUTH-03 | regression |
| `HomeTest.homeShowsProfileAndBottomNav` | HOME-01 | smoke, regression |
| `HomeTest.everyVisibleBottomTabOpensItsScreen` | NAV-01 | smoke, regression |
| `HomeTest.categoryChoicePersistsAcrossRestart` | HOME-02 | smoke, regression |
| `HomeTest.categoryChoiceCarriesToCollectionsAndTv` | HOME-02 (carries to Collections and TV) | regression |
| `HomeTest.feedProductOpensProductPage` | HOME-03 | smoke, regression |
| `SearchTest.textSearchOpensProductPage` | SRCH-01 | smoke, regression |
| `SearchTest.shortQueryFetchesNothing` | SRCH-01 (2-character boundary) | regression |
| `SearchTest.nonsenseQueryShowsNoResults` | SRCH-01 (no results) | regression |
| `CollectionsTest.collectionTileOpensListing` | COLL-01 | smoke, regression |
| `TvTest.swipeAndOpenVideoProduct` | TV-01 | smoke, regression |
| `TvTest.filterIconOpensFilterSheet` | TV-01 | regression (skips: no filter icon in this build) |
| `OrdersTest.ordersShowRowsOrEmptyState` | ORD-01 | smoke, regression |
| `OrdersTest.ordersPageOnWithoutRepeats` | ORD-01 (paging, no duplicates) | regression |
| `ProfileTest.profileShowsUserDetails` | PROF-01 | smoke, regression |
| `ChatTest.homeChatShowsGreetingAndCloses` | CHAT-01 | smoke, regression |
| `CartTest.addToCartShowsCartPill` | PDP-01 | smoke, regression |
| `CartTest.productPageOpensCart` | PDP-02 | smoke, regression |
| `CartTest.homeCartPillOpensCart` | CART-01 (also HOME-08) | smoke, regression |
| `CartTest.cartReachesPaymentDetailsAndBack` | CART-06 | smoke, regression |
| `CartTest.lowOrderSheetPaysTheBookingAmount` | CART-06 | regression (skips: sheet not shown for this account) |
| `CartTest.secondPlaceOrderSkipsLowOrderSheet` | CART-06 | regression (skips: sheet not shown for this account) |
| `HomeTest.railItemOpensListing` | HOME-04 | regression |
| `CollectionsTest.listingSortFilterAndOpenProduct` | COLL-02 | regression |
| `SortTest.sortOptionOrdersListingAndPersists` (2 pages × 5 options) | LIST-01 | regression (price cases end KNOWN BUG #13 when the cards are in MRP order) |
| `SortTest.priceSortHoldsOnCollectionPageTwo` | LIST-01 (page 2) | regression (ends KNOWN BUG #13 while the sort uses MRP) |
| `FilterTest.filterNarrowsListingToMatches` (2 pages × Style, Price) | LIST-02 | regression (collection Style skips when the collection has no Style group; Price cases end KNOWN BUG #14 when only MRP is in range) |
| `FilterTest.combinedFiltersNarrowAndClearRestores` (2 pages) | LIST-03 | regression (combination skipped as N/A on a collection with no Style group) |
| `CartTest.couponApplyAndRemoveChangesTotal` | CART-05 | regression (seeds a staging coupon; skips without `NAVO_SEED_INTERNAL_KEY`) |
| `FilterTest.clearAllKeepsSort` | LIST-03 (Clear All keeps the sort) | regression |
| `FilterTest.closingFilterSheetDiscardsChoice` | LIST-02 (close discards the choice) | regression |
| `OrdersTest.orderDetailShowsStatus` | ORD-02 | regression (skips with no orders) |
| `ProfileTest.languageSwitchChangesStrings` | PROF-02 | regression (ends KNOWN BUG #10 while the app bug stands) |
| `ProfileTest.editDetailsDialogValidates` | PROF-03 | regression |
| `ProfileTest.shortPincodeClearsCityAndState` | PROF-03 (short pincode) | regression |
| `ChatTest.cannedKeywordGetsBotReply` | CHAT-02 | regression |
| `ChatTest.chatSourceShowsItsOpenerAndChips` (7 sources) | CHAT-01 | regression |
| `ChatTest.blankInputSendsNothing` | CHAT-02 | regression |
| `ChatTest.offerSynonymsGetOffersReply` | CHAT-02 (offer / COUPON / chhoot) | regression |
| `ReferTest.sendEnabledOnlyForValidNumber` | REF-02 | regression |
| `ReferTest.sendDisabledForLeadingZeroAndCleared` | REF-02 | regression |
| `ReferTest.eleventhDigitNotAccepted` | REF-02 | regression |
| `HomeTest.headerActionsOpenTheirScreens` | HOME-07 | regression |
| `HomeTest.headerNameOpensAddressForm` | HOME-07 (address form opens, Back closes) | regression |
| `SearchTest.recentSearchChipRefillsQuery` | SRCH-02 | regression |
| `SearchTest.recentSearchesRemoveAndClear` | SRCH-02 (remove one, Clear all) | regression |
| `SearchTest.bucketChipFiltersResults` | SRCH-03 | regression |
| `SearchTest.uncheckingBucketChipRestoresResults` | SRCH-03 (unchecking restores results) | regression |
| `SearchTest.searchDeepLinkShowsResults` | SRCH-04 | regression |
| `TvTest.navoLivePageLoads` | TV-03 | regression |
| `DeepLinkTest.pushLinksOpenTargetScreens` | ENG-03 | regression |
| `DeepLinkTest.unknownPathKeepsAppRunningAndBackReturnsHome` | ENG-03 | regression (unknown path opens the website in a browser tab; Back returns to Home) |
| `DeepLinkTest.profileLinkOpensProfile` | ENG-03 | regression |
| `DeepLinkTest.orderDetailsLinkWithoutIdDoesNotCrash` | ENG-03 | regression (ends KNOWN BUG #15 while the app crashes) |
| `ProductTest.imageOpensFullScreen` | PDP-03 | regression |
| `ProductTest.similarProductsOpenAnotherProduct` | PDP-04 | regression |
| `CartTest.emptyCartShowsEmptyState` | CART-03 (also CART-14: pill and Offers chip hidden when empty) | regression |
| `WalletTest.walletShowsBalance` | ORD-04 | regression |
| `WalletTest.showMoreAddsFourTransactionsAtATime` | ORD-04 (Load more) | regression |
| `ProfileTest.sellOnNavoValidatesWithoutRegistering` | PROF-04 | regression |
| `ProfileTest.sellOnNavoRejectsBlankFields` | PROF-04 (blank fields) | regression |
| `ProfileTest.kycButtonShown` | PROF-05 | regression (skips: hidden in build) |
| `ProfileTest.parcelShortcutOpensCart` | PROF-07 | regression (skips: hidden in build) |
| `ProfileTest.referBannerOpensReferEarn` | PROF-09 | regression |
| `SettingsTest.staticPagesOpen` | SET-01 | regression |
| `SettingsTest.walletFromSettings` | SET-02 | regression |
| `ChatTest.referCardLinkOpensReferEarn` | CHAT-03 | regression |
| `ChatTest.settingCardLinkOpensSettings` | CHAT-03 | regression |
| `ChatTest.profileCardLinkOpensProfile` | CHAT-03 | regression |
| `ChatTest.expertCardShowsCallMeReply` | CHAT-04 | regression |
| `ReferTest.referralChipsFilter` | REF-01 | regression (skips: hidden in build) |
| `HomeTest.liveButtonOutsideHoursShowsAlert` | HOME-09 | regression (skips: live button hidden for this account (RC `home_live_option`, repeat buyer, or VC popup not seen)) |
| `ProfileTest.visitedVideosOpenTv` | TV-04 | regression |
| `ProfileTest.continueWatchingOpensListing` | PROF-08 | regression |
| `ProductTest.shareOpensChooserAndCloses` | PDP-05 | regression |
| `ProductTest.couponStripOpensCouponPage` | PDP-06 | regression (skips: RC pdp_coupons off) |
| `CartTest.cartHelpOpensChat` | CART-08 | regression |
| `CartMathTest.cartBillAddsUp` | CART-09 | regression |
| `CartMathTest.freeDeliveryHintFollowsTheRule` | CART-09 | regression |
| `CartMathTest.quantityChangeRecomputesLineAndBill` | CART-09 | regression |
| `CartMathTest.cartItemOpensMatchingPdp` | CART-10 | regression |
| `CartMathTest.quantitySheetOffersOneToMaxAndLowersToOne` | CART-10 | regression |
| `CartMathTest.paymentPageBillAddsUp` | CART-11 | regression |
| `CartMathTest.paymentPageShowsCartsFreeDeliveryHint` | CART-11 | regression |
| `MilestoneTest.milestoneCouponsApplyAndRemoveWithCartValue` | CART-12 | regression |
| `MilestoneTest.viewParcelAmountMatchesCartOnAllPages` | CART-13 | regression (KNOWN BUG #11 while View Parcel uses the discounted total) |
| `MilestoneTest.viewParcelUpdatesAfterCartQuantityChange` | CART-13 | regression (bar vs cart via the KNOWN BUG #11 check) |
| `MilestoneTest.milestoneDetailsShownBesideViewParcel` | CART-14 | regression (KNOWN BUG #12 while the milestone pill uses the discounted total) |
| `SpecialStoreTest.tabsAndStorePageShowDealPrices` | STORE-01 | regression |
| `SpecialStoreTest.cardOpensProductAtDealPrice` | STORE-02 | regression |
| `SpecialStoreTest.lockedBelowThreshold` | STORE-03 | regression |
| `SpecialStoreTest.pickKeepReplaceAndRemoveDeal` | STORE-04 | regression |
| `SpecialStoreTest.dealLeavesCartBelowThreshold` | STORE-05 | regression |
| `ChatTest.newChatAndCloseDialogs` | CHAT-05 | regression |
| `ChatTest.newChatCancelKeepsHistory` | CHAT-05 | regression |
| `ChatTest.closeDialogNoKeepsChat` | CHAT-01/05 (close dialog "No") | regression |
| `ProfileTest.communityBannerShown` | PROF-06 | regression |
| `CollectionsTest.occasionPageLoads` | COLL-03 | quarantine (needs test.occasion.slug) |
| `SellerTest (3 tests)` | SELL-01..03 | regression via `/seller/<id>` deep link (skips without `test.seller.id`; KNOWN BUG #3 until the app routes it) |
| `LoginTest.fifthDigitAddsSpaceAndBackspaceRemovesIt` | AUTH-01 (phone spacing) | regression |
| `LoginTest.languageDefaultsToHindiAndLastTapWins` | AUTH-01/02 (default Hindi; last tap wins) | regression |
| `HomeTest.retappingSelectedTabStaysOnIt` | NAV-01 | regression |
| `HomeTest.backFromOtherTabsReturnsHome` | NAV-01 | regression |
| `HomeTest.oneBackAfterRetappingTabReturnsHome` | NAV-01 | regression (ends KNOWN BUG #17 while re-tapping a tab needs two Backs) |
| `HomeTest.tappingSelectedCategoryDoesNotReload` | HOME-02 | regression |
| `HomeTest.backFromProductKeepsDeepScroll` | HOME-03 | regression |
| `HomeTest.featuredCoverOpensCollection` | HOME-04 | regression |
| `HomeTest.topStripItemOpensProductListing` | HOME-04 | regression |
| `CollectionsTest.backFromListingKeepsToggleAndScroll` | COLL-01 | regression |
| `SearchTest.blankQueryIsNotSearchedOrSaved` | SRCH-01 (blank query) | regression |
| `SearchTest.recentSearchesKeepTenNewestFirst` | SRCH-02 (10 newest first) | regression (ends with Clear all: wipes the device's recent searches) |
| `SearchTest.recentSearchesIgnoreCase` | SRCH-02 (case-insensitive) | regression |
| `SearchTest.emptyQueryDeepLinkShowsNoResults` | SRCH-04 | regression |
| `SearchTest.shortQueryDeepLinkShowsNoResults` | SRCH-04 | regression |
| `DeepLinkTest.navofashionLinkOpensSameScreen` | ENG-03 | regression |
| `DeepLinkTest.settingsLinkOpensSettings` | SET-01 | regression |
| `DeepLinkTest.cartLinkOpensCart` | CART-01 | regression |
| `DeepLinkTest.cartLinkDuringAppStartOpensCart` | CART-01 | regression (ends KNOWN BUG #16 when the cart never loads; timing-dependent) |
| `CartTest.cartBackSheetShowsEverySixthBack` | CART-01 (Back sheet on Backs 2 and 8) | regression (clears app data) |
| `CartTest.productPagePlaceOrderIconOpensCart` | PDP-02 | regression |
| `OrdersTest.orderInvoiceOpensCustomTab` | ORD-02 (invoice) | regression (skips: the first order has no invoice yet; downloads the invoice PDF into the app's folder on each run) |
| `ProfileTest.backFromReferReturnsToProfile` | PROF-09 | regression |
| `SettingsTest.backFromWalletReturnsToSettings` | SET-02 | regression |
| `ChatTest.expertCardFollowsExpertHours` | CHAT-04 (expert hours) | regression |
| `TvTest.navoLivePullToRefreshKeepsList` | TV-03 (pull to refresh) | regression |

Login journey modelled (debug build): `LanguageScreen` → `LoginLandingScreen` → `PhoneNumberSheet` → `HomeScreen`,
driven by `flows/LoginFlow`. Tests that just need a logged-in app call `LoginFlow.ensureLoggedIn()`.

Notes for device runs:
- Cart tests **add products to the test account's cart** (items stay) and need a **saved delivery address**;
  they stop at payment details and never tap Pay now / Confirm Order.
- Login tests **wipe the app's data on the connected device** (`mobile: clearApp`) to start from first launch.
- Use an **india-zone** test account for full coverage: other zones hide the Collection and TV tabs (the tab test
  adapts) and the Home search icon.
- If the backend demands a newer build, the app shows "Update Required" and tests fail with that message;
  install a current debug APK.

## Project layout

```
src/main/java/com/navo/qa/
  config/      Config (layered settings), Platform (local | browserstack)
  driver/      DriverManager (ThreadLocal driver), DriverFactory, AppiumServer
  core/        BaseScreen (waits, taps, typing, scroll, swipe), AppControl (restart, clear data)
  screens/     one class per app screen: the ONLY place locators live
  flows/       reusable multi-screen journeys (LoginFlow; checkout etc. later)
  reporting/   TestListener, ExtentManager, RetryAnalyzer, RunSummary, EmailReporter
src/main/resources/
  config.properties   committed defaults (no secrets)
  log4j2.xml
src/test/java/com/navo/qa/
  tests/       BaseTest + test classes, tagged with TestNG groups (smoke, regression, quarantine)
  unit/        framework self-tests (no device needed)
testng/        smoke.xml, regression.xml, unit.xml
browserstack.yml      BrowserStack SDK config (no credentials)
```

### Rules that keep this maintainable

- **Locators live only in `screens/`**, as `By` fields built with `id("resourceName")`. Prefer resource-ids;
  use text or XPath only when the view has no id.
- **Screens extend `BaseScreen` directly**, never each other. An action that navigates returns the next screen.
- **Tests hold no locators.** They call flows/screens and assert outcomes.
- **No `Thread.sleep`, no catch-and-log.** Wait for a condition; let failures throw.
- **One codebase for all app versions.** Version differences go through config or groups, not copied folders.
- **Flaky test?** Tag it `quarantine` (both suites exclude it) and fix it within the week.

## Setup

Prerequisites: JDK 17+, Maven 3.9+, Node.js, Android SDK (`adb`), and Appium 2 with the UiAutomator2 driver:

```bash
npm install -g appium@2
appium driver install uiautomator2@4   # driver 5+ requires Appium 3
```

Device: install the **debug** build (`com.sot.bizup.debug`), enable USB debugging, and check `adb devices`.

Troubleshooting:
- `INSTALL_FAILED_UPDATE_INCOMPATIBLE ... io.appium.uiautomator2.server`: the phone has Appium helper apps from
  another machine. Remove them (`adb uninstall io.appium.uiautomator2.server.test` and
  `adb uninstall io.appium.uiautomator2.server`); Appium reinstalls its own.
- App opens Android's app chooser / "Cannot start the application": debug builds also have LeakCanary's launcher,
  so `app.activity` must stay set to `com.bizup.deeplink.DeeplinkActivity` (the default in `config.properties`).

Local secrets: copy `config.local.properties.example` to `config.local.properties` (git-ignored) and fill it in,
or set environment variables instead.

### Configuration

Every key in [`config.properties`](src/main/resources/config.properties) can be overridden, highest priority first:

1. `-Dkey=value` on the command line
2. an environment variable: `NAVO_` + the key upper-cased with dots as underscores (`email.password` → `NAVO_EMAIL_PASSWORD`)
3. `config.local.properties` in the project root
4. `config.properties` defaults

Main keys: `platform`, `app.package`, `app.path`, `device.udid`, `appium.server.start`, `appium.url`,
`wait.explicit.seconds`, `retry.max`, `email.*`, and **`test.phone`** (10-digit login number, required by login
tests; set `NAVO_TEST_PHONE` or put it in `config.local.properties`, never in a committed file).

## Running

```bash
mvn test                          # smoke suite on a local device (starts Appium automatically)
mvn test -Dsuite=regression       # full regression
mvn test -Dsuite=unit             # framework self-tests, no device needed
mvn test -Ddevice.udid=R58N...    # pick a device when several are connected
mvn test -Dapp.path="apps/Navo-4.1.4(197)-debug.apk"   # install this APK first
mvn test -Dsuite=regression -Dtestng.mode.dryrun=true   # list which tests a suite selects, without a device
```

### BrowserStack

1. Export `BROWSERSTACK_USERNAME` and `BROWSERSTACK_ACCESS_KEY`.
2. Upload the APK and put the returned `bs://...` id in `browserstack.yml` (`app:`).
3. Run `mvn test -P browserstack` (add `-Dsuite=regression` for the full run).

The profile attaches the BrowserStack SDK java agent, which routes the session to the devices in `browserstack.yml`.

## Reports

- HTML report: `reports/TestReport_<timestamp>.html`, with failure screenshots in `reports/screenshots/`
- Logs: `logs/TestLogs_<date_hour>.log`
- Email: set `email.enabled=true`, `email.recipients`, and `NAVO_EMAIL_USERNAME` / `NAVO_EMAIL_PASSWORD`
  (for Gmail, an App Password). By default it is sent only when something failed or was skipped.

`reports/`, `logs/`, `test-output/` and APKs are git-ignored. Keep APKs in `apps/`.
