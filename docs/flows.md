# Navo Buyer App: User Flow Catalogue

Source: app repo `D:\Navo\workspace\android`, branch `po_journey` @ `476a5970` ("release 4.1.4"), **debug build**
`com.sot.bizup.debug` (versionCode 197). Mapped from source code on 2026-11-29; IDs are Android resource-ids
(the XML `android:id`, which is what Appium matches, not the Kotlin ViewBinding name; use `id("name")` in screens). Source paths are under `app/src/main/java/com/bizup/` unless they start with `res/`.

**How to read**
- **Priority:** P1 = core navigation / revenue path, P2 = important secondary, P3 = nice to have.
- **Suite:** `smoke` (fast, every build) or `regression` (nightly / pre-release).
- **⛔** marks an irreversible, real-world action (payment, order, message, submission). Tests stop at the
  *last safe step* named in the flow.
- **Status:** `Automated` (test exists and passes on device), `Partial` (some checks automated), `Planned`,
  `Needs fixture` (needs seeded data / Remote Config / backend stub), `Manual only`.
- RC = Firebase Remote Config key (`RemoteConfig.kt`, `RCKeys`).

---

## 1. Coverage

| ID | Flow | Pri | Suite | Status |
|---|---|---|---|---|
| AUTH-01 | Fresh login (English) → Home | P1 | smoke | Automated (`LoginTest.freshLoginInEnglishLandsOnHome`) |
| AUTH-02 | Fresh login (Hindi) → Home | P1 | regression | Automated (`LoginTest.freshLoginInHindiLandsOnHome`) |
| AUTH-03 | Logout and stay logged out | P1 | regression | Automated (`LogoutTest`) |
| NAV-01 | Bottom tabs open their screens | P1 | smoke | Automated (`HomeTest.everyVisibleBottomTabOpensItsScreen`) |
| HOME-01 | Home loads and shows the feed | P1 | smoke | Automated (`HomeTest.homeShowsProfileAndBottomNav`) |
| HOME-02 | Switch category Saree / Kurti / ReadyMade | P1 | smoke | Automated (`HomeTest.categoryChoicePersistsAcrossRestart`) |
| HOME-03 | Open a product from the feed | P1 | smoke | Automated (`HomeTest.feedProductOpensProductPage`) |
| HOME-04 | Open a collection from Home rails | P1 | regression | Automated (`HomeTest.railItemOpensListing`) |
| HOME-05 | Tap a banner | P2 | regression | Needs fixture |
| HOME-06 | Open stories | P2 | regression | Removed from app (stories no longer exist) |
| HOME-07 | Header actions (search, profile, chat, wallet) | P2 | regression | Automated (`HomeTest.headerActionsOpenTheirScreens`) |
| HOME-08 | Cart bar → cart | P1 | regression | Covered by CART-01 |
| HOME-09 | Live video-call button | P3 | regression | Implemented (`HomeTest.liveButtonOutsideHoursShowsAlert`); skips: live button hidden for this account (RC `home_live_option`, repeat buyer, or VC popup not seen) |
| SRCH-01 | Text search → product page | P1 | smoke | Automated (`SearchTest.textSearchOpensProductPage`); 2-char boundary `SearchTest.shortQueryFetchesNothing` (regression, not yet run on a device) |
| SRCH-02 | Recent searches and trending | P2 | regression | Automated (`SearchTest.recentSearchChipRefillsQuery`) |
| SRCH-03 | Filter results with bucket chips | P2 | regression | Automated (`SearchTest.bucketChipFiltersResults`) |
| SRCH-04 | Search deep link with query | P2 | regression | Automated (`SearchTest.searchDeepLinkShowsResults`) |
| SRCH-05 | Visual search (photo) | P2 | regression | Needs fixture |
| COLL-01 | Collections tab → open collection | P1 | smoke | Automated (`CollectionsTest.collectionTileOpensListing`) |
| COLL-02 | Listing: sort, filter, open product | P1 | regression | Automated (`CollectionsTest.listingSortFilterAndOpenProduct`) |
| COLL-03 | Occasion page | P3 | regression | Quarantined (`CollectionsTest.occasionPageLoads`): needs `test.occasion.slug` |
| LIST-01 | Sort options on collection and product listing pages | P1 | regression | Automated (`SortTest.sortOptionOrdersListingAndPersists`, 2 pages × 5 options); price cases FAILING on app bug #13 (price sort uses MRP) whenever a discounted card breaks the order |
| LIST-02 | Each filter type on collection and product listing pages | P1 | regression | Automated (`FilterTest.filterNarrowsListingToMatches`, 2 pages × Style, Price); collection Style skipped when the collection has no Style group; Price cases FAIL on app bug #14 (price filter matches the MRP) whenever a discounted card's MRP alone is in range |
| LIST-03 | Combined filters and Clear All on collection and product listing pages | P1 | regression | Automated (`FilterTest.combinedFiltersNarrowAndClearRestores`, 2 pages); `FilterTest.clearAllKeepsSort` (collection): sort, filter, Clear All keeps the sort — the sheet sends `sort = null` but both listings ignore it (`NewCollectionFragment.kt:900-944`, `NewProductFragment.kt:975-1010`), so not an app bug; a collection with no Style group runs Price alone and Clear All, then skips the combination as N/A; device run 2026-12-04 (after the review fixes): PRODUCT passed; COLLECTION ran Price alone and Clear All (passed), then skipped the combination because the collection has no Style group |
| TV-01 | TV feed: swipe and open product | P1 | smoke | Automated (`TvTest.swipeAndOpenVideoProduct`) |
| TV-02 | Contact seller from a video | P2 | regression | Manual only |
| TV-03 | Navo Live events page | P2 | regression | Automated (`TvTest.navoLivePageLoads`) |
| TV-04 | Visited videos | P3 | regression | Automated (`ProfileTest.visitedVideosOpenTv`) |
| TV-05 | Story share studio | P3 | regression | Not applicable (story studio disabled: `STATUS_BANAO_ENABLED = false`; stories removed) |
| PDP-01 | Add product to cart | P1 | smoke | Automated (`CartTest.addToCartShowsCartPill`) |
| PDP-02 | Product page → cart | P1 | smoke | Automated (`CartTest.productPageOpensCart`) |
| PDP-03 | Full-screen images | P2 | regression | Automated (`ProductTest.imageOpensFullScreen`) |
| PDP-04 | View similar products | P2 | regression | Automated (`ProductTest.similarProductsOpenAnotherProduct`); watch: failed once, passed on rerun |
| PDP-05 | Share a product (stop at chooser) | P3 | regression | Automated (`ProductTest.shareOpensChooserAndCloses`; never picks an app) |
| PDP-06 | Product coupon strip → coupon page | P3 | regression | Implemented (`ProductTest.couponStripOpensCouponPage`); skips: strip hidden (RC `pdp_coupons`) |
| SELL-01 | Browse a seller's catalogue | P2 | regression | Implemented (`SellerTest.sellerTabsLoad`): in regression via the `/seller/<id>` deep link; skips until `test.seller.id` is set (KNOWN BUG #3) |
| SELL-02 | Follow / unfollow a seller | P2 | regression | Implemented (`SellerTest.followThenUnfollowRestoresState`): in regression via the `/seller/<id>` deep link; skips until `test.seller.id` is set (KNOWN BUG #3) |
| SELL-03 | Order from a seller page → cart | P2 | regression | Implemented (`SellerTest.sellerOrderOpensCart`): in regression via the `/seller/<id>` deep link; skips until `test.seller.id` is set (KNOWN BUG #3) |
| CART-01 | Open the cart | P1 | smoke | Automated (`CartTest.homeCartPillOpensCart`) |
| CART-02 | Cart offers sheet | P2 | regression | Needs fixture |
| CART-03 | Empty cart | P2 | regression | Automated (`CartTest.emptyCartShowsEmptyState`; empties the test cart) |
| CART-04 | Delivery address form (no save) | P1 | regression | Needs fixture (account without address) |
| CART-05 | Apply / remove a coupon | P1 | regression | Implemented (`CartTest.couponApplyAndRemoveChangesTotal`); seeds a ₹50 SERVICE coupon on staging via `CartFlow.cartWithCoupon` when none applies — skips until `NAVO_SEED_INTERNAL_KEY` is set and the APK uses `sapi` |
| CART-06 | Cart → payment details (last safe screen) | P1 | smoke | Automated (`CartTest.cartReachesPaymentDetailsAndBack`) |
| CART-07 | Order confirmation after payment | P1 | regression | Needs fixture |
| CART-08 | Cart help and back sheets | P3 | regression | Automated (`CartTest.cartHelpOpensChat`; never sends, never WhatsApp) |
| CART-09 | Cart bill adds up | P1 | regression | Automated (`CartMathTest.cartBillAddsUp`) |
| CART-10 | Cart item opens its product page | P1 | regression | Automated (`CartMathTest.cartItemOpensMatchingPdp`) |
| CART-11 | Payment page bill adds up | P1 | regression | Automated (`CartMathTest.paymentPageBillAddsUp`; never taps Pay) |
| CART-12 | Milestone coupons apply and drop with cart value | P1 | regression | Automated (`MilestoneTest.milestoneCouponsApplyAndRemoveWithCartValue`; tiers none/₹250/₹400/₹600 verified up and down) |
| CART-13 | View Parcel amount matches the cart on every page | P1 | regression | Automated (`MilestoneTest.viewParcelAmountMatchesCartOnAllPages`); FAILING on app bug #11 (discounted cart) |
| CART-14 | Milestone pill and Offers sheet beside View Parcel | P1 | regression | Automated (`MilestoneTest.milestoneDetailsShownBesideViewParcel`); FAILING on app bug #12 (discounted cart) |
| STORE-01 | Special Price Store: Home row price tabs and store page | P2 | regression | Automated (`SpecialStoreTest.tabsAndStorePageShowDealPrices`); phone-checked 2026-12-31 |
| STORE-02 | Special Price Store: deal product page at the deal price | P2 | regression | Automated (`SpecialStoreTest.cardOpensProductAtDealPrice`); phone-checked 2026-12-31 |
| STORE-03 | Special Price Store: locked below the threshold | P2 | regression | Automated (`SpecialStoreTest.lockedBelowThreshold`); phone-checked 2026-12-31 |
| STORE-04 | Special Price Store: add, keep, replace and remove a deal | P1 | regression | Automated (`SpecialStoreTest.pickKeepReplaceAndRemoveDeal`); phone-checked 2026-12-31 |
| STORE-05 | Special Price Store: deal leaves the cart with the regular items | P2 | regression | Automated (`SpecialStoreTest.dealLeavesCartBelowThreshold`); phone-checked 2026-12-31 |
| ORD-01 | Orders list / empty state | P1 | smoke | Automated (`OrdersTest.ordersShowRowsOrEmptyState`) |
| ORD-02 | Order detail | P1 | regression | Automated (`OrdersTest.orderDetailShowsStatus`); status section checked against the first row and the summary line (strengthened 2026-12-14, not yet run on a device) |
| ORD-03 | Exchange request up to Submit | P2 | regression | Needs fixture |
| ORD-04 | Wallet (read-only) | P2 | regression | Automated (`WalletTest.walletShowsBalance`) |
| PROF-01 | Open Profile | P1 | smoke | Automated (`ProfileTest.profileShowsUserDetails`) |
| PROF-02 | Switch language from Profile | P1 | regression | Implemented (`ProfileTest.languageSwitchChangesStrings`); blocked by app bug #10 (language switch after cold start in English) |
| PROF-03 | Edit details dialog (no save) | P1 | regression | Automated (`ProfileTest.editDetailsDialogValidates`) |
| PROF-04 | Sell on Navo up to Finish | P2 | regression | Automated (`ProfileTest.sellOnNavoValidatesWithoutRegistering`) |
| PROF-05 | KYC via WhatsApp (intent only) | P2 | regression | Implemented (`ProfileTest.kycButtonShown`); skips: button hidden in this build |
| PROF-06 | Join community (intent only) | P3 | regression | Automated (`ProfileTest.communityBannerShown`; shown-check, never tapped) |
| PROF-07 | Parcel / cart shortcut | P2 | regression | Implemented (`ProfileTest.parcelShortcutOpensCart`); skips: button hidden in this build |
| PROF-08 | Watched videos | P3 | regression | Automated (`ProfileTest.continueWatchingOpensListing`) |
| PROF-09 | Refer & earn from Profile | P2 | regression | Automated (`ProfileTest.referBannerOpensReferEarn`) |
| SET-01 | Settings static pages | P2 | regression | Automated (`SettingsTest.staticPagesOpen`) |
| SET-02 | Wallet from Settings | P2 | regression | Automated (`SettingsTest.walletFromSettings`) |
| SET-03 | Help screen via chat link | P3 | regression | Needs fixture (no chat card links to the help screen) |
| CHAT-01 | Open chat, greeting per source | P1 | smoke | Automated (`ChatTest.homeChatShowsGreetingAndCloses`; per source: `ChatTest.chatSourceShowsItsOpenerAndChips`) |
| CHAT-02 | Send message / canned keyword reply | P1 | regression | Automated (`ChatTest.cannedKeywordGetsBotReply`; blank input: `ChatTest.blankInputSendsNothing`) |
| CHAT-03 | Card links from chat | P2 | regression | Automated (`ChatTest.referCardLinkOpensReferEarn`) |
| CHAT-04 | Expert hand-off card | P2 | regression | Automated (`ChatTest.expertCardShowsCallMeReply`; never opens WhatsApp or a call) |
| CHAT-05 | New chat / close chat dialogs | P3 | regression | Automated (`ChatTest.newChatAndCloseDialogs`) |
| CHAT-06 | Photo / mic in chat | P3 | regression | Manual only |
| REF-01 | View and filter referrals | P2 | regression | Implemented (`ReferTest.referralChipsFilter`); skips: filter chips hidden in this build |
| REF-02 | Invite a friend up to Send | P1 | regression | Automated (`ReferTest.sendEnabledOnlyForValidNumber`, `ReferTest.sendDisabledForLeadingZeroAndCleared`) |
| ENG-01 | In-app rating sheet | P2 | regression | Needs fixture |
| ENG-02 | Video-call rating after order | P3 | regression | Needs fixture |
| ENG-03 | Push notification → deep link | P2 | regression | Automated (`DeepLinkTest.pushLinksOpenTargetScreens`; unknown path: `DeepLinkTest.unknownPathKeepsAppRunningAndBackReturnsHome`) |

Infrastructure check `AppLaunchTest.appLaunches` (smoke) is not a user flow and is not listed.

---

## 2. Global rules (apply to every flow)

### Gates that change what is on screen
| Gate | Effect |
|---|---|
| `userPreferences.zone != "india"` | Collection and TV tabs hidden; Home `ivSearch` hidden. **Use an india-zone test account.** |
| `userPreferences.onedaydelivery` | Home `ivSearch` hidden; Profile continue-watching / visited sections hidden; listing header/cart variants. |
| `isRepeatBuyer` | Floating chat entry hidden; cart `layoutHelp` goes to WhatsApp; live button hidden; low-order sheet skipped. |
| `notSeller` user **and** RC `payment_allowed` = false | Cart entry shows a WhatsApp KYC dialog instead of the cart. |
| `experimentalSegment` a / b | Orders empty-state copy (b); PhonePe status-check path (a). |
| RC flags | Named per flow (`bot_allowed`, `coupon_offer`, `visual_search_enabled`, `exchange_allowed_b`, ...). |

### Interruptions
| Interruption | When | Framework |
|---|---|---|
| Notification permission (Android 13+) | First Home load after fresh install | Handled (`SystemDialogs.PERMISSION_ALLOW`) |
| "New Update Available" / "Update Required" | Backend demands newer build | Handled ("Later" / clear failure) |
| Location prompt | No user location, or session 10 | To handle |
| `HomePopupBottomSheet` | Feedback / advance-payment popup from API | To handle |
| `OrderConfirmationBFragment` | Pending order confirmation | To handle |
| `CustomInAppReviewBottomSheet` | ~20 s after launch once thresholds are met (ENG-01) | Handled ("Not Now" `btnCancel`; also waited for around the category toggles) |
| `AdBottomSheetFragment` | Opening cart at cart session 0, 4, 9 | Handled (`CartInterruptions`: `btnSkip`) |
| `PreEnquiryDialogFragment` | Cart/enquiry entry when pre-enquiry not answered | Handled on cart entry (`CartInterruptions`: shop name + `mbSubmit`) |
| `LowOrderBottomSheetFragment` | Cart total < minimum order (CART-06) | Handled (`CartInterruptions`: continue) |
| Home feed shimmer never ends (weak network, no retry UI) | Home load | Handled (`HomeScreen.waitFeedLoaded`: restart the app once, then fail) |
| Coach marks | First use of live button, etc. | To handle |

### Safety (never automate these)
Pay / Confirm Order anywhere (cart `mbPay` on payment details, Orders `btn_pay`), rating stars on orders, exchange
`btnSubmit`, claim submit, refer `refer_btn_send`, address `btnSaveContinue`, seller registration `btnFinish` with an interest selected,
sending WhatsApp messages, starting calls / video calls, uploading photos, picking an app in the share chooser.
`OrderConfirmationBottomSheetFragment` "try again" (`bookAmountClickedAgain` creates a payment link and opens the
gateway), and the pre-enquiry dialog's `mbPositive` ("dukaan nahi hai": sets `notSeller`, which gates the cart behind
the KYC dialog). The low-order sheet's "Pay ₹X" (`mbPay` inside `clBottomSheetRoot`) only navigates to payment
details, so it is safe to tap, once, and the next screen must not be tapped.
On accounts where the floating live button `btnChat` shows (bottom-right, ~90dp above the bottom), taps on feed cards near it inside expert hours could hit it — tests tap feed cards only in the 20–70% height band.

### Debug-build behaviour
- Login skips OTP: phone number → Home directly.
- Neha chat answers keywords such as "refer", "expert", "offer", "trust", "video", "collection", "reorder"
  locally (canned, no backend) and shows debug-only chips, new-chat and attach buttons.
- LeakCanary adds a second launcher activity: always launch `com.bizup.deeplink.DeeplinkActivity` explicitly.

---

## 3. Deep-link jump table

Logged-in user only (deep links go to `MainActivity` without a login check).
`adb shell am start -a android.intent.action.VIEW -d "<uri>" com.sot.bizup.debug` — `navofashion.in` is rewritten
to `bizup.app`; routes match by substring.

| URI | Lands on |
|---|---|
| `https://bizup.app/my-profile` | Profile |
| `https://bizup.app/my-profile/settings` | Settings |
| `https://bizup.app/wallet` | Wallet |
| `https://bizup.app/refer-earn` | Refer & earn |
| `https://bizup.app/chat?source=<s>&refId=<id>` | Neha chat (source defaults to `notification`) |
| `https://bizup.app/cart[/<id>]` | Cart (`/cart/<id>` opens it twice — app bug). Hangs on the loading placeholder if it arrives while the app is still starting (app bug #16) |
| `https://bizup.app/payment/<id>` | PaymentFragment ⛔ (auto-starts gateway — do not use) |
| `https://bizup.app/collection/<id>` / `/collection/all` | Collection listing / Collections tab |
| `https://bizup.app/collection?productId=<id>` | Product listing |
| `https://bizup.app/catalog/<id>` or `bizup://product/<id>` | Product page |
| `https://bizup.app/occasion/<slug>?title=<t>` | Occasion page |
| `https://bizup.app/navo-live?event=<e>` | Navo Live |
| `https://bizup.app/order-details?ids=<a,b>` | Order detail |
| `https://bizup.app/search?q=<term>` | Search (`q`, `tab`, `priceMin`, `priceMax`; the app reads `q`, not `query`) |
| `https://bizup.app/video/<24-char id>` | TV feed at that video |
| `https://bizup.app/home/suitableFor...`, `?category=` / `?city=` | Home with filters |

---

## 4. Flows

### Auth & navigation

## Flow: AUTH-01 Fresh login (English) → Home
Suite: smoke · Priority: P1 · Status: Automated (`LoginTest.freshLoginInEnglishLandsOnHome`); also `LoginTest.shortPhoneNumberKeepsSendDisabled` (phone-checked 2026-12-14/15); also `LoginTest.fifthDigitAddsSpaceAndBackspaceRemovesIt` and `LoginTest.languageDefaultsToHindiAndLastTapWins` (no language chosen → Hindi; Hindi then English → English) (phone-checked 2026-12-15)
Start from: fresh install (app data cleared)
Preconditions: debug build; `test.phone` configured; india-zone account

Steps:
1. Launch → splash (`splashcontainer`) → language picker (`tvChooseLanguage`)
2. Tap English (`ivEnglishBg`) → `mbContinue` label switches to English ("CONTINUE")
3. Tap `mbContinue` → login landing (`rvVideos`, `tvPhone`)
4. Tap `tvPhone` → phone sheet (`etMobileNo`); sheet also auto-opens after ~25 s or at end of the intro video
5. Type 10 digits → auto-submits on the 10th digit (debug: no OTP)
6. Accept notification prompt if shown → Home (`rvHome`, `bottom_navigation`)

Must check:
- Home feed and bottom navigation are visible

Variations: AUTH-02 (Hindi)
Do NOT do: tap `btnSendOtp` after auto-submit (double login)
Notes: implemented by `LoginFlow.freshLogin`. Source: `newdesign/LanguageActivity.kt`, `newdesign/LoginV2Activity.kt`, `newdesign/PhoneNumberBottomSheetFragment.kt:183-188`

## Flow: AUTH-02 Fresh login (Hindi) → Home
Suite: regression · Priority: P1 · Status: Automated (`LoginTest.freshLoginInHindiLandsOnHome`); also `LoginTest.languageDefaultsToHindiAndLastTapWins` (phone-checked 2026-12-15)
Start from: fresh install
Preconditions: as AUTH-01

Steps:
1. As AUTH-01 but tap Hindi (`ivHindiBg`) → `mbContinue` shows Devanagari text
2. Continue → phone → Home

Must check:
- `mbContinue` text is Devanagari; Home loads

## Flow: AUTH-03 Logout and stay logged out
Suite: regression · Priority: P1 · Status: Automated (`LogoutTest`); also `LogoutTest.logoutNoKeepsUserLoggedIn`, `LogoutTest.loginAgainAfterLogoutLandsOnHome` (phone-checked 2026-12-14/15)
Start from: logged in, Home

Steps:
1. Tap `ivProfile` → Profile (`tvYourProfile`)
2. Tap `ivSetting` → Settings (`btnLogout`)
3. Tap `btnLogout` → "Logout / Are you sure?" → tap Yes (`android:id/button1`) → language picker
4. Relaunch app → language picker again

Must check:
- Language picker after logout and after relaunch (not Home)

Source: `ui/settings/SettingFragment.kt:79`, `MainActivity.kt:1689-1695`

## Flow: NAV-01 Bottom tabs open their screens
Suite: smoke · Priority: P1 · Status: Automated (`HomeTest.everyVisibleBottomTabOpensItsScreen`); also `HomeTest.retappingSelectedTabStaysOnIt`, `HomeTest.backFromOtherTabsReturnsHome`, `HomeTest.oneBackAfterRetappingTabReturnsHome` (the last ends KNOWN BUG #17) (phone-checked 2026-12-15)
Start from: logged in, Home
Preconditions: india zone for all four tabs

Steps:
1. Tap each visible tab: Home (`homePageFragment`) → `rvHome`; Collection (`myCollectionFragment`) → `rvCollections`;
   Orders (`dealsFragment`) → MyPaymentFragment (`postOrderRecyclerView` / `clEmptystate` / `layoutHelp`);
   TV (`videoPageFragment`) → `view_pager_stories`
2. After TV press Back (TV hides the bottom bar)
3. Tap Home

Must check:
- Each tab's landmark appears; Home reachable again

Notes: the Orders tab id is `dealsFragment` but it opens `MyPaymentFragment` (`MainActivity.kt:1581`); TV hides the bar (`VideoPageFragment.kt:461`).

### Home

## Flow: HOME-01 Home loads and shows the feed
Suite: smoke · Priority: P1 · Status: Automated (`HomeTest.homeShowsProfileAndBottomNav`)
Start from: logged in

Steps:
1. Open Home → shimmer (`profileShimmerLayout`) → feed (`rvHome`)

Must check:
- `rvHome` has items; user name in `tvName`; default category toggle selected (Saree)

Notes: no offline/error UI — with no network the shimmer stays. Interruptions: notification prompt, location prompt,
`HomePopupBottomSheet`, `OrderConfirmationBFragment`. Source: `homepage/presentation/view/HomePageFragment.kt:190,364`

## Flow: HOME-02 Switch category Saree / Kurti / ReadyMade
Suite: smoke · Priority: P1 · Status: Automated (`HomeTest.categoryChoicePersistsAcrossRestart`); also `HomeTest.categoryChoiceCarriesToCollectionsAndTv` (phone-checked 2026-12-14/15); also `HomeTest.tappingSelectedCategoryDoesNotReload` (phone-checked 2026-12-15)
Start from: logged in, Home

Steps:
1. Tap `btnKurti` → toggle selected, feed reloads
2. Tap `btnReadyMade` → selected, feed reloads
3. Restart app → last choice still selected
4. Tap `btnSaree` to restore

Must check:
- Selected toggle changes; feed reloads; choice persists across restart (`userPreferences.suitableFor`)

Variations: same toggles on Collections and TV share the saved choice
Notes: tapping the already-selected toggle does nothing. Source: `HomePageFragmentListeners.kt:308-409`

## Flow: HOME-03 Open a product from the feed
Suite: smoke · Priority: P1 · Status: Automated (`HomeTest.feedProductOpensProductPage`); also `HomeTest.backFromProductKeepsDeepScroll` (phone-checked 2026-12-15)
Start from: logged in, Home

Steps:
1. Scroll `rvHome` to a product card and tap it → product page (`mbApply` visible)
2. Back → Home

Must check:
- Product page opens; Back returns to Home with feed intact

Source: `HomePageFragmentObservers.kt:443-521`

## Flow: HOME-04 Open a collection from Home rails
Suite: regression · Priority: P1 · Status: Automated (`HomeTest.railItemOpensListing`); also `HomeTest.featuredCoverOpensCollection`, `HomeTest.topStripItemOpensProductListing` (phone-checked 2026-12-15)
Start from: logged in, Home

Steps:
1. Tap an item in the top strip (`rvItems` > `ivImage`, `top_sample_products`) or a featured collection cover
   (`ivFullImage`, `collection_group_items`) / brand / new collection card → listing

Must check:
- Listing grid loads (NewCollectionFragment or NewProductFragment by item type)

Source: `HomePageFragmentObservers.kt:350-475,522-539`

## Flow: HOME-05 Tap a banner
Suite: regression · Priority: P2 · Status: Needs fixture
Start from: logged in, Home
Preconditions: banners configured for each `clickType`

Steps:
1. Tap a banner → destination by server `clickType`: web (Custom Tab), video (TV), seller page, Suraksha sheet,
   video sheet, category (listing), collection, refer, occasion/`mlp` (occasion page), Navo Live

Must check:
- The destination screen for that banner's `clickType`

Notes: an occasion banner without a slug is silently ignored. Web banners put user id and phone in the URL.
Source: `HomePageFragmentObservers.kt:564-693`

## Flow: HOME-06 Open stories (REMOVED: stories were removed from the app; no test)
Suite: regression · Priority: P2 · Status: Removed from app (stories no longer exist)
Start from: logged in, Home

Steps:
1. Tap a story in the feed → story viewer at that position
2. Back → Home

Must check:
- Story plays; Back returns to Home

Source: `HomePageFragmentObservers.kt:540-552`

## Flow: HOME-07 Header actions
Suite: regression · Priority: P2 (search P1) · Status: Automated (`HomeTest.headerActionsOpenTheirScreens`); also `HomeTest.headerNameOpensAddressForm` (phone-checked 2026-12-14/15)
Start from: logged in, Home

Steps:
1. `ivSearch` → search screen (`searchView`)
2. `ivProfile` → Profile (`clProfile`)
3. `ivWhatsapp` → in-app Neha chat (`chatRecyclerView`), not WhatsApp
4. `llWallet` → Wallet
5. `tvName` → address form dialog → close with `ivClose`

Must check:
- Each action opens its screen

Do NOT do: save the address form
Notes: `ivSearch` hidden when `onedaydelivery` or non-india; `ivWhatsapp` only when RC `bot_allowed`.
Source: `HomePageFragmentListeners.kt:88,95,410-424`, `HomePageFragment.kt:330,348`

## Flow: HOME-08 Cart bar → cart
Suite: regression · Priority: P1 · Status: Covered by CART-01
Start from: logged in, Home
Preconditions: account with a pending cart (bar shows only when the server returns one)

Steps:
1. Tap `cartBar` / `cvCartPill` → maybe pre-enquiry dialog → maybe ad sheet (cart session 0/4/9) → cart (`mbPay`)

Must check:
- Cart screen shows `mbPay`

Notes: `notSeller` and RC `payment_allowed` off → WhatsApp enquiry dialog instead. Coupon strip needs RC `coupon_offer`.
Source: `HomePageFragmentListeners.kt:33-80`, `cart/CartBarController.kt:98`

## Flow: HOME-09 Live video-call button
Suite: regression · Priority: P3 · Status: Implemented (`HomeTest.liveButtonOutsideHoursShowsAlert`); skips: live button hidden for this account (RC `home_live_option`, repeat buyer, or VC popup not seen)
Start from: logged in, Home
Preconditions: RC `home_live_option`; not a repeat buyer; device clock controlled

Steps:
1. Tap `btnChat` outside Mon–Sat 10:00–18:59 → `tvLiveAlert` shows ~1.5 s
2. (Inside hours it opens a live call Custom Tab ⛔)

Must check:
- Outside hours: alert shown, nothing opened

Do NOT do: tap inside expert hours (joins a real live call)
Source: `homepage/presentation/view/HomePageFragmentLive.kt:32-59,181-224`

### Search

## Flow: SRCH-01 Text search → product page
Suite: smoke · Priority: P1 · Status: Automated (`SearchTest.textSearchOpensProductPage`); regression adds `SearchTest.shortQueryFetchesNothing`: a 2-character query shows no card, "saree" then shows results (`SearchResultFragment.kt:372-374` fetches only above 2 characters); also `SearchTest.nonsenseQueryShowsNoResults` (phone-checked 2026-12-14/15); also `SearchTest.blankQueryIsNotSearchedOrSaved` (phone-checked 2026-12-15)
Start from: logged in, Home
Preconditions: india zone, not one-day-delivery (search icon visible)

Steps:
1. Tap `ivSearch` → search screen with `searchView`
2. Type "saree" (more than 2 characters) → results (`rvResult`)
3. Tap first result → product page (`mbApply`)

Must check:
- `rvResult` has items; product page opens

Variations: query of 2 characters or fewer → no fetch
Notes: no "no results" view; on failure `pbProgress` just hides. Source: `search/.../SearchResultFragment.kt:373,513-517,813`

## Flow: SRCH-02 Recent searches and trending
Suite: regression · Priority: P2 · Status: Automated (`SearchTest.recentSearchChipRefillsQuery`); also `SearchTest.recentSearchesRemoveAndClear` (phone-checked 2026-12-14/15); also `SearchTest.recentSearchesKeepTenNewestFirst` (ends with Clear all: wipes the device's recent searches) and `SearchTest.recentSearchesIgnoreCase` (phone-checked 2026-12-15)
Start from: search screen

Steps:
1. Search a term, go back, clear text → suggestions (`nsvSuggestions`) with the term in `cgRecentSearches`
2. Tap the chip → query refilled, results load
3. `ivRecentRemove` removes one chip; `tvClearRecent` clears all
4. Tap a trending product (`rvTrendingSearches`) → product page

Must check:
- Chip appears, refills query, can be removed / cleared; trending opens product page

Source: `search/.../SearchParentFragment.kt:221,369-374`

## Flow: SRCH-03 Filter results with bucket chips
Suite: regression · Priority: P2 · Status: Automated (`SearchTest.bucketChipFiltersResults`); also `SearchTest.uncheckingBucketChipRestoresResults` (phone-checked 2026-12-14/15)
Start from: search results

Steps:
1. Tap a chip in `chipGroup` → results refresh

Must check:
- One chip selected; result list changes

Source: `SearchResultFragment.kt:1167-1186`

## Flow: SRCH-04 Search deep link with query
Suite: regression · Priority: P2 · Status: Automated (`SearchTest.searchDeepLinkShowsResults`); also `SearchTest.emptyQueryDeepLinkShowsNoResults`, `SearchTest.shortQueryDeepLinkShowsNoResults` (phone-checked 2026-12-15)
Start from: logged in

Steps:
1. Open `https://bizup.app/search?query=saree` → results directly

Must check:
- `rvResult` shows results for the query

Source: `SearchParentFragment.kt:245-257`

## Flow: SRCH-05 Visual search (photo)
Suite: regression · Priority: P2 · Status: Needs fixture
Start from: search screen
Preconditions: RC `visual_search_enabled` (unset = on); RC `visual_search_stub=true` for canned results; a test image on device

Steps:
1. Tap `btnVisualSearch` (or `cardVisualSearch`) → sheet with `rowVisualSearchCamera` / `rowVisualSearchGallery`
2. Gallery → system picker → pick image → results (`rvVisualSearchResults`)
3. Tap a result → product page

Must check:
- Results list or the state view (`llVisualSearchState`) with `btnVisualSearchStateAction`

Notes: picker and camera are system UI. Source: `visualsearch/.../VisualSearchResultFragment.kt:235-262`, `RemoteConfig.kt:401-417`

### Collections & listings

## Flow: COLL-01 Collections tab → open collection
Suite: smoke · Priority: P1 · Status: Automated (`CollectionsTest.collectionTileOpensListing`); also `CollectionsTest.backFromListingKeepsToggleAndScroll` (phone-checked 2026-12-15)
Start from: logged in, Home
Preconditions: india zone

Steps:
1. Tap Collection tab → grid (`rvCollections`)
2. Toggle `btnKurti` → grid reloads
3. Tap a tile → collection listing

Must check:
- Grid loads, toggles reload it, listing opens

Notes: no empty/error UI (shimmer stays on failure). Source: `collection/presentation/MyCollectionFragment.kt:76,117,282-307`

## Flow: COLL-02 Listing: sort, filter, open product
Suite: regression · Priority: P1 · Status: Automated (`CollectionsTest.listingSortFilterAndOpenProduct`)
Start from: a collection listing

Steps:
1. Tap `mbSort` → sort sheet (`tvSort`) → pick option (e.g. `tvlowToHigh`) → `mbApply` → list reloads page 1, `ivAppliedSort` shown
2. Tap `mbFilters` → filter sheet (`tvFilters`) → pick a chip (`chipgroupPrice` / `chipgroup`, chips have no id) → `mbApply` → list reloads, `ivAppliedFilters` shown
3. Tap a product → product page

Must check:
- Sort and filter change the list; empty filter shows `emptyStateContainer`; product page opens
- The sheets change nothing until `mbApply` (picking an option only re-colours it)

Source: `NewCollectionFragment.kt:694,900-1030,1213-1243`, `sellerprofile/presentation/view/SortBottomSheetFragment.kt`, `FilterBottomDialogSheetFragment.kt`, `homepage/.../NewProductFragment.kt:664`

## Flow: COLL-03 Occasion page
Suite: regression · Priority: P3 · Status: Quarantined (`CollectionsTest.occasionPageLoads`): needs `test.occasion.slug`
Start from: logged in
Preconditions: a valid occasion slug

Steps:
1. Open `https://bizup.app/occasion/<slug>?title=Test` (or an occasion banner) → occasion page

Must check:
- Page content loads (failure shows an empty page, no dialog)

Source: `occasion/presentation/view/OccasionPageFragment.kt:161`

## Flow: LIST-01 Sort options on collection and product listing pages
Suite: regression · Priority: P1 · Status: Automated (`SortTest.sortOptionOrdersListingAndPersists`, 2 pages × 5 options); price cases FAILING on app bug #13 (price sort uses MRP) whenever a discounted card breaks the order; also `SortTest.priceSortHoldsOnCollectionPageTwo` (price case ends KNOWN BUG #13) (phone-checked 2026-12-14/15)
Start from: a collection listing (Collections tab → first tile, `fragment_new_catalog`) and a product listing
(Home → first top-strip item, e.g. "Fancy" → "Fancy Saree", `fragment_new_product`)

Options the sheet shows on device (top to bottom): New and Popular (`tvPopularNew`, the listing's default order),
Popular (`tvPopular`), New Arrivals (`tvNewArrivals`), Price (Low to High) (`tvlowToHigh`), Price (High to Low)
(`tvHightTolow`). No discount option. Same sheet on both pages.

Steps (once per page × option):
1. Read the first screen of cards (default order)
2. Tap `mbSort` → pick the option → `mbApply` → list reloads page 1, `ivAppliedSort` shown
3. Read cards down the list (~30 distinct by name + price, or to the list's end)
4. Reopen the sheet: the option's radio (`ivPopularNew` / `ivPopular` / `ivnewArrivals` / `ivlth` / `ivhtl`) is drawn
   selected (orange disc; no `selected` attribute, so read from the screenshot) → close (`ivClose`)
5. Open a product → Back

Must check:
- **Strong** (price options): shown price `mtPrice` non-decreasing (Low to High) / non-increasing (High to Low)
- **Weak** (order not visible on cards): Popular and New Arrivals: first screen differs from the default order;
  New and Popular: first screen equals the default order; plus `ivAppliedSort` and the selected radio
- After product and Back: same cards in the same order, `ivAppliedSort` shown, option still selected

Source: `sellerprofile/presentation/view/SortBottomSheetFragment.kt`, `NewCollectionFragment.kt:183-185,997-1022`,
`homepage/presentation/view/NewProductFragment.kt:197-199,1054-1075`

## Flow: LIST-02 Each filter type on collection and product listing pages
Suite: regression · Priority: P1 · Status: Automated (`FilterTest.filterNarrowsListingToMatches`, 2 pages × Style, Price); collection Style skipped when the collection has no Style group; Price cases FAIL on app bug #14 (price filter matches the MRP) whenever a discounted card's MRP alone is in range; also `FilterTest.closingFilterSheetDiscardsChoice` (phone-checked 2026-12-14/15)
Start from: a collection listing (Collections tab → first tile) and a product listing (Home → first top-strip item)

Filter groups found on device (`mbFilters` → `FilterBottomDialogSheetFragment`, title `tvFilters`). Some collections
have no Style group (hidden when the listing has no style buckets; e.g. " Winter Budget Bazaar"): their Style case is
skipped:
- **Style** (`chipgroup`, multi-select chips with the number of products carrying the style, e.g. "v-neck (498)",
  "round neck (2243)", "embroidery (2049)", "polythene packing (2986)")
- **Price** (`chipgroupPrice`, single-select ranges such as 1-250 … 1250-1500, or 300-400 on "Windcheaters"; the
  last may be open-ended, "N+")
- "Clear All" (`tvClear`, resets every filter and closes the sheet), close `ivClose`, `mbApply`. No Category, Fabric,
  Colour, Size or Discount groups. Chip counts do not change after a filter is applied. The listing shows no result
  total.

Steps (once per page × type):
1. Read ~30 distinct cards from the top (unfiltered)
2. Open the sheet → pick a chip (Style: smallest count; Price: the range holding the first card's price) → `mbApply`
   → list reloads page 1, `ivAppliedFilters` shown
3. Reopen the sheet: exactly the chosen chip is `checked` → close
4. Read ~30 cards from the top (or to the list's end); Style: open the first 3 in-stock products (up to 8 opened) and
   read "Product Details". The listing marks no card out of stock, and an out-of-stock product's page shows the
   "Out of Stock" tag (`ivOutOfStock`) where the title, price and "Product Details" go, so those are passed over

Must check:
- **Strong** (Price): every card's shown price `mtPrice` is inside the range, ends included. The check uses the
  displayed price, not the MRP; a card in the result only by its MRP is reported as bug #14
- **Strong** (Style): each opened in-stock product's "Product Details" (`tvSpecLabel` / `tvSpecValue`) carries the
  style as a value (e.g. Neckline: V-neck), ignoring case; at least one opened product must be in stock
- **Strong** (scope): when the unfiltered list was read to its end, every filtered card is one of its cards
- **Weak** (changed / count): the filtered list differs from the unfiltered one unless every unfiltered card already
  matches; cards read ≤ the Style chip's count
- `ivAppliedFilters` shown; no products → `emptyStateContainer` shown (accepted, not a failure)

Source: `sellerprofile/presentation/view/FilterBottomDialogSheetFragment.kt`, `res/layout/filter_bottomsheet_fragment.xml`

## Flow: LIST-03 Combined filters and Clear All on collection and product listing pages
Suite: regression · Priority: P1 · Status: Automated (`FilterTest.combinedFiltersNarrowAndClearRestores`, 2 pages); `FilterTest.clearAllKeepsSort` (collection): sort, filter, Clear All keeps the sort — the sheet sends `sort = null` but both listings ignore it (`NewCollectionFragment.kt:900-944`, `NewProductFragment.kt:975-1010`), so not an app bug; a collection with no Style group runs Price alone and Clear All, then skips the combination as N/A; device run 2026-12-04 (after the review fixes): PRODUCT passed; COLLECTION ran Price alone and Clear All (passed), then skipped the combination because the collection has no Style group
Start from: as LIST-02

Steps (once per page):
1. Read ~30 cards from the top (unfiltered)
2. Apply the smallest-count Style chip alone → read cards; then the Price chip holding the first of those cards' price
   alone → read cards; then both together → read cards
3. Reopen the sheet: both chips `checked` → close
4. Clear All → read the first 20 cards

Must check:
- Combined: every card's price inside the range (strong) and the first 3 products carry the style (strong); cards
  read ≤ each single filter's cards read (weak, capped at 30)
- After Clear All: `ivAppliedFilters` gone, no chip checked, first 20 cards equal the unfiltered list

Source: as LIST-02 (`tvClear` sends a request with no tag and no price)

### TV & video

## Flow: TV-01 TV feed: swipe and open product
Suite: smoke · Priority: P1 · Status: Automated (`TvTest.swipeAndOpenVideoProduct`); also `TvTest.filterIconOpensFilterSheet` (skips: no filter icon in this build) (phone-checked 2026-12-14/15)
Start from: logged in, Home
Preconditions: india zone

Steps:
1. Tap TV tab → `view_pager_stories` (bottom bar hidden)
2. Swipe up → next video
3. Tap the product on the video → product listing / product page
4. Back (`mbBack`) → previous screen with bottom bar

Must check:
- Video page changes on swipe; product opens

Variations: category toggles; `mbProductTag` / `mbProduct` filter; `mbPriceRangeText` price sheet
Source: `homepage/presentation/view/VideoPageFragment.kt:461`, `ui/reel/VideoViewFragment.kt:367-372`

## Flow: TV-02 Contact seller from a video
Suite: regression · Priority: P2 · Status: Manual only
Start from: TV feed

Steps:
1. Tap the seller contact control → maybe pre-enquiry dialog → enquiry video sheet → ⛔ WhatsApp / seller chat

Must check:
- (manual) enquiry dialog appears

Do NOT do: proceed past the enquiry dialog — creates a real enquiry and contacts a seller
Source: `ui/reel/VideoViewFragment.kt:457-575`

## Flow: TV-03 Navo Live events page
Suite: regression · Priority: P2 · Status: Automated (`TvTest.navoLivePageLoads`); also `TvTest.navoLivePullToRefreshKeepsList` (spinner seen on device; phone-checked 2026-12-15). Retry from the error state is not automated (device control)
Start from: logged in

Steps:
1. Open `https://bizup.app/navo-live` → list (`rvNavoLive`)
2. Pull to refresh (`srlNavoLive`)
3. Tap a past recording → YouTube sheet; tap a collection/product → listing / product page

Must check:
- List loads; on error `llNavoLiveError` with `btnNavoLiveRetry`

Do NOT do: Join (opens external live link); Register (asks notification permission)
Source: `navolive/presentation/view/NavoLiveFragment.kt:228-257,313`

## Flow: TV-04 Visited videos
Suite: regression · Priority: P3 · Status: Automated (`ProfileTest.visitedVideosOpenTv`). "Newly watched first" is a product decision, not tested: the backend `getUserViewedVideos` sorts by upload date (newest first), not by watch time (`backend-api/src/routines/user/feed/index.ts` ~1752-1768)
Start from: Profile
Preconditions: not one-day-delivery; some watched videos

Steps:
1. Tap `mbViewAll` → visited videos → tap a video → TV

Must check:
- List shows watched videos; tapping opens TV

Source: `ui/profile/ProfileFragment.kt:416-428`

## Flow: TV-05 Story share studio
Suite: regression · Priority: P3 · Status: Not applicable (story studio disabled: `STATUS_BANAO_ENABLED = false`; stories removed)
Start from: Profile

Steps:
1. Open story studio from the Profile card → studio screen

Must check:
- Studio opens

Do NOT do: share to an external app
Source: `ui/profile/ProfileFragment.kt:195-200`

### Product page

## Flow: PDP-01 Add product to cart
Suite: smoke · Priority: P1 · Status: Automated (`CartTest.addToCartShowsCartPill`); also `CartTest.emptyCartShowsEmptyState` (extended: Home cart bar and product-page pill hidden when empty, first add shows the pill with 1 item) (phone-checked 2026-12-14/15)
Start from: product page (HOME-03 / SRCH-01)
Preconditions: test account (first add writes a buy-intent on the server)

Steps:
1. Tap Add (`mbApply`) → "Add" hides, cart pill (`clCart`) fills the row; its `mtShortlistNumber` reads "0N items" (N = badge `tvParcelCount` before + 1; badge hidden on an empty cart)

Must check:
- `clCart` visible, `mtShortlistNumber` count = before + 1

Notes: no size/set selector; quantity is changed later in the cart. Source: `productpage/presentation/ProductDescriptionPage.kt:345-375`

## Flow: PDP-02 Product page → cart
Suite: smoke · Priority: P1 · Status: Automated (`CartTest.productPageOpensCart`); also `CartTest.productPagePlaceOrderIconOpensCart` (phone-checked 2026-12-15)
Start from: product page with an item in cart

Steps:
1. Tap `clCart` or `mbPlaceOrder` → maybe pre-enquiry dialog → maybe ad sheet → cart (`mbPay`)

Must check:
- Cart opens with `mbPay`

Notes: nothing happens if the cart is empty. Gate: RC `payment_allowed` false **and** `notSeller` → WhatsApp KYC dialog. Pre-enquiry: `ivCross` only dismisses (cart never opens); the test answers with a shop name (`etCity` + `mbSubmit`), never `mbPositive` (sets `notSeller`). Ad sheet: `btnSkip` once enabled.
Source: `ProductDescriptionPage.kt:388-393,1205-1221`

## Flow: PDP-03 Full-screen images
Suite: regression · Priority: P2 · Status: Automated (`ProductTest.imageOpensFullScreen`)
Start from: product page

Steps:
1. Tap a carousel image → full-screen viewer → Back

Must check:
- Viewer opens and closes

Notes: product videos only when RC `pdp_video_enabled` is not false. Source: `ProductDescriptionPage.kt:806-817`

## Flow: PDP-04 View similar products
Suite: regression · Priority: P2 · Status: Automated (`ProductTest.similarProductsOpenAnotherProduct`); watch: failed once, passed on rerun
Start from: product page

Steps:
1. Tap `mbViewSimilar` → similar sheet → tap an item → product page for that item

Must check:
- Sheet lists items; new product page opens

Source: `ProductDescriptionPage.kt:821-829`

## Flow: PDP-05 Share a product
Suite: regression · Priority: P3 · Status: Automated (`ProductTest.shareOpensChooserAndCloses`; never picks an app)
Start from: product page

Steps:
1. Tap `ivShare` → Android share chooser

Must check:
- Chooser appears; dismiss with Back

Do NOT do: pick an app in the chooser
Source: `ProductDescriptionPage.kt:394-414`

## Flow: PDP-06 Product coupon strip → coupon page
Suite: regression · Priority: P3 · Status: Implemented (`ProductTest.couponStripOpensCouponPage`); skips: strip hidden (RC `pdp_coupons`)
Start from: product page
Preconditions: RC `pdp_coupons` = true

Steps:
1. Tap "view all" on the coupon strip → coupon page

Must check:
- Coupon page lists coupons

Source: `ProductDescriptionPage.kt:795,1119`

### Seller

## Flow: SELL-01 Browse a seller's catalogue
Suite: regression · Priority: P2 · Status: Automated (`SellerTest.sellerTabsLoad`): in regression via the `/seller/<id>` deep link; skips until `test.seller.id` is set (KNOWN BUG #3)
Start from: a seller entry (saved sellers, banner with seller `clickType`)

Steps:
1. Open seller profile → tap `mtSellerVideos`, `mtSellerCatalog`, `mtSellerAbout`

Must check:
- Each tab's content loads

Source: `sellerprofile/presentation/view/SellerNewProfileFragment.kt:349-368`

## Flow: SELL-02 Follow / unfollow a seller
Suite: regression · Priority: P2 · Status: Automated (`SellerTest.followThenUnfollowRestoresState`): in regression via the `/seller/<id>` deep link; skips until `test.seller.id` is set (KNOWN BUG #3)
Start from: seller profile

Steps:
1. Tap `tvsavePrompt` / `mbSaveTitle` → saved alert
2. Tap again → unfollowed (cleanup)

Must check:
- Save state toggles

Source: `SellerNewProfileFragment.kt:370-395,460`

## Flow: SELL-03 Order from a seller page → cart
Suite: regression · Priority: P2 · Status: Automated (`SellerTest.sellerOrderOpensCart`): in regression via the `/seller/<id>` deep link; skips until `test.seller.id` is set (KNOWN BUG #3)
Start from: seller profile with items selected

Steps:
1. Tap `mbPlaceOrder` (or `ivcartIcon`) → enquiry / ad / pre-enquiry checks → cart (`mbPay`)

Must check:
- Cart opens

Source: `SellerNewProfileFragment.kt:584-600,654`

### Cart & checkout

## Flow: CART-01 Open the cart
Suite: smoke · Priority: P1 · Status: Automated (`CartTest.homeCartPillOpensCart`); also `DeepLinkTest.cartLinkOpensCart` and `DeepLinkTest.cartLinkDuringAppStartOpensCart` (KNOWN BUG #16 when the cart never loads), and `CartTest.cartBackSheetShowsEverySixthBack`: the Back sheet shows on Backs 2 and 8 (count % 6 == 2, `PaymentWebviewFragment.kt:173-174,353-378`), the counter is saved across restarts and stops at 60; the test clears app data (phone-checked 2026-12-15)
Start from: logged in, Home
Preconditions: seeded cart (or PDP-01 first)

Steps:
1. Tap `cvCartPill` (Home) or `clCart` (product page) → cart (`PaymentWebviewFragment`, native list)

Must check:
- `mbPay` visible; items listed (`rvHome` rows `clCartItem`)

Notes: interruptions as PDP-02. Cart back `tvBack` shows `CartNegativeBottomDialogFragment` / `BizupOrderBookBottomSheetFragment` every 6th time: close with `ivClose`. Source: `homepage/.../HomePageFragmentListeners.kt:42-80`

## Flow: CART-02 Cart offers sheet
Suite: regression · Priority: P2 · Status: Needs fixture
Start from: Home with cart bar
Preconditions: RC `coupon_offer` = true

Steps:
1. Tap the offers chip / offer card → coupon-offer sheet

Must check:
- Sheet lists offers

Source: `cart/CartBarController.kt:107-109`, `HomePageFragment.kt:405`

## Flow: CART-03 Empty cart
Suite: regression · Priority: P2 · Status: Automated (`CartTest.emptyCartShowsEmptyState`; empties the test cart)
Start from: cart with no items (e.g. `https://bizup.app/cart`)

Steps:
1. Open cart → empty state (`llEmptyState`) → tap `mbExplore` → Home

Must check:
- Empty state shown; Explore returns Home

Source: `sellerprofile/presentation/view/PaymentWebviewFragment.kt:368-380`

## Flow: CART-04 Delivery address form (no save)
Suite: regression · Priority: P1 · Status: Needs fixture (account without address)
Start from: cart with items, account without address

Steps:
1. Tap `mbPay` → address form dialog
2. Leave required fields empty → "Please fill all required fields"
3. Fill fields → close with `ivClose`

Must check:
- Dialog opens; validation message appears

Do NOT do: tap `btnSaveContinue` ⛔ (saves personal data on the server)
Source: `PaymentWebviewFragment.kt:384-425`, `sellerprofile/presentation/view/AddressFormDialogFragment.kt:161-165`

## Flow: CART-05 Apply / remove a coupon
Suite: regression · Priority: P1 · Status: Implemented (`CartTest.couponApplyAndRemoveChangesTotal`); when no coupon applies, `CartFlow.cartWithCoupon` grants a ₹50, 1-day SERVICE coupon on staging (`seed/StagingApi`, `POST /v1/internal-ops/series-coupons/grant`). Skips until `NAVO_SEED_INTERNAL_KEY` is set and the APK is built with `-PapiEnv=sapi`
Start from: cart with items
Preconditions: an applicable coupon

Steps:
1. Tap the coupon row in the cart → coupon page → apply → success dialog → cart reloads
2. Remove the coupon → total restored

Must check:
- Cart total drops after apply and returns after remove

Source: `PaymentWebviewFragment.kt:2059,2112`

## Flow: CART-06 Cart → payment details (last safe screen)
Suite: smoke · Priority: P1 · Status: Automated (`CartTest.cartReachesPaymentDetailsAndBack`); also `CartTest.lowOrderSheetPaysTheBookingAmount`, `CartTest.secondPlaceOrderSkipsLowOrderSheet` (both skip: sheet not shown for this account) (phone-checked 2026-12-14/15)
Start from: cart with items and a saved address

Steps:
1. Tap `mbPay` ("Place Order"; reads "Add Address" with no saved address → address form, test fails) → maybe low-order sheet (continue = its own `mbPay` inside `clBottomSheetRoot`, calls `doPayment()` = navigate to payment details) → payment details

Must check:
- Payment details shows `mbPay`, `tvChangeAddress`, `tvEditItems`, `billHeaderRow`; wallet line `tvWalletAmount` if applicable
- `tvEditItems` returns to the cart

Do NOT do: tap `mbPay` on payment details ⛔ ("Pay now" / "Confirm Order" — places the order or opens the gateway). Also never tap the "try again" of `OrderConfirmationBottomSheetFragment` (→ `bookAmountClickedAgain()` = payment link / gateway), address `btnSaveContinue`.
Notes: low-order sheet when total < minimum order, india zone, RC `low_order_value`, not repeat buyer.
Source: `PaymentWebviewFragment.kt:427-500,2191-2207`, `sellerprofile/presentation/view/PaymentDetailsFragment.kt:388-391,737-742`

## Flow: CART-07 Order confirmation after payment
Suite: regression · Priority: P1 · Status: Needs fixture
Start from: payment success (needs payment test mode or backend stub)

Steps:
1. Payment status success → Home → in-app review sheet + video confirmation sheet (or order-success sheet from PaymentFragment)

Must check:
- Confirmation sheet shown

Do NOT do: run against a live gateway
Source: `PaymentDetailsFragment.kt:494-510`, `HomePageFragment.kt:276-301`

## Flow: CART-08 Cart help and back sheets
Suite: regression · Priority: P3 · Status: Automated (`CartTest.cartHelpOpensChat`; never sends, never WhatsApp)
Start from: cart

Steps:
1. Tap `btnTalkToAgent` → Neha chat
2. Tap `tvBack` → maybe cart-negative sheet / order-book sheet

Must check:
- Chat opens; Back sheet handled when shown

Do NOT do: send a chat message to an agent; open WhatsApp; tap `layoutHelp` (repeat buyers → WhatsApp)
Source: `PaymentWebviewFragment.kt:305-357`

## Flow: CART-09 Cart bill adds up
Suite: regression · Priority: P1 · Status: Automated (`CartMathTest.cartBillAddsUp`); also `CartMathTest.freeDeliveryHintFollowsTheRule`, `CartMathTest.quantityChangeRecomputesLineAndBill` (phone-checked 2026-12-14/15)
Start from: cart with at least 2 items (added from Home when short)
Preconditions: logged in (`LoginFlow.ensureLoggedIn()`); cart writes allowed

Steps:
1. From the list top (`tvChnageAddress`), read every item row (`clCartItem`: `tvProductName`, `tvRateText` price per piece, `tvSetText` "N Pcs", `tvQtyText` sets, `tvEstimateText` line amount), dragging the list half a screen at a time
2. Scroll to the bill (`layoutPriceDetails`, "Price Details") and read its rows: `tvMrpText` Total Price (items total), `tvDeliveryText` Delivery ("FREE" = 0; struck `tvDeliveryStrikeText` ignored), `tvDiscountedAmountText` "CODE Coupon Applied" (-), `tvSaleDiscountedAmountText` / `tvSeriesCouponDiscountText` (-), `tvGrossAmountText` Gross Amount, `tvGstText` GST, `tvTotalAmountText` Final Amount

Must check:
- Each line amount = price × pieces × sets; line amounts sum to Total Price; item rows read = bill item count `(N items)`
- Total Price + delivery − discounts/coupons = Gross Amount; Gross + GST = Final Amount (±₹1; GST rate never assumed)
- Note: "items + adjustments = Gross" checks the app's own on-device arithmetic; only Final Amount (server `totalPayable`) is independent
- Any other ₹ value in the bill block fails the test as an unmapped row

Do NOT do: tap Place Order, change quantities, apply coupons. Never tap Pay; never save an address.
Source: `res/layout/payment_billing_layout.xml`, `sellerprofile/presentation/adapter/PaymentAdapter.kt:655-720,1242-1390`

## Flow: CART-10 Cart item opens its product page
Suite: regression · Priority: P1 · Status: Automated (`CartMathTest.cartItemOpensMatchingPdp`); also `CartMathTest.quantitySheetOffersOneToMaxAndLowersToOne` (phone-checked 2026-12-14/15)
Start from: cart with at least 2 items
Preconditions: logged in; cart writes allowed

Steps:
1. Read the first item row (name, price per piece, set size)
2. Tap its image `ivItem` (the row's only product link, `paymentItemClicked`) → product page
3. Back → cart

Must check:
- Product page `tvTitle` = row name; `llPriceDeal/tvPrice` = row price; `llSetLedger/tvSetText` = row set size
- Back shows the cart again; the test fails with a clear message if the tap does not open a product page

Do NOT do: tap Add / the cart pill on the product page. Never tap Pay; never save an address.
Source: `PaymentAdapter.kt:717-735`

## Flow: CART-11 Payment page bill adds up
Suite: regression · Priority: P1 · Status: Automated (`CartMathTest.paymentPageBillAddsUp`; never taps Pay); also `CartMathTest.paymentPageShowsCartsFreeDeliveryHint` (phone-checked 2026-12-14/15)
Start from: cart with at least 2 items and a saved address
Preconditions: logged in; cart writes allowed

Steps:
1. Read the cart's Final Amount (`tvTotalAmountText`)
2. Place Order (`mbPay` on the cart, see CART-06) → payment details
3. Tap `billHeaderRow` to expand "Bill Details" (it only toggles); read each row of `billExpandableSection` (`rowTotalPrice`, `rowDelivery`, `rowDiscount`, `rowSaleDiscount`, `rowSeriesCouponDiscount`, `rowGrossAmount`, `rowGst`; value = the row's last text) and the header total `tvBillAmount`
4. Read the split: `rowWallet/tvWalletAmount` "NCash Applied" (-), `rowAdvance/tvAdvanceAmount`, `rowCod/tvCodAmount`, and "To Pay" `llPriceInfo/tvFinalPrice` when shown
5. `tvEditItems` → cart

Must check:
- Bill rows add up as in CART-09 (±₹1); header total = cart Final Amount
- Note: "items + adjustments = Gross" checks the app's own on-device arithmetic; only Final (server `totalPayable`) is independent
- Advance (0 when hidden) + Pay on Delivery = total − NCash; "To Pay" = advance when both show

Do NOT do: tap `mbPay` on payment details ⛔ ("Pay now" / "Confirm Order"; with NCash covering the bill it confirms the order at once). Never save an address.
Source: `sellerprofile/presentation/view/PaymentDetailsFragment.kt:563-700,712-770`

## Flow: CART-12 Milestone coupons apply and drop with cart value
Suite: regression · Priority: P1 · Status: Automated (`MilestoneTest.milestoneCouponsApplyAndRemoveWithCartValue`; tiers none/₹250/₹400/₹600 verified up and down)
Start from: Home with a cart item; the test empties the cart first
Preconditions: logged in; cart writes allowed (add, quantity, remove)

Milestone tiers (cart value = the cart's Total Price `tvMrpText`, the same figure as the View Parcel amount; `core/Milestones.TIERS`):

| Tier | Cart value | Coupon on the bill |
|---|---|---|
| Free Delivery | ₹7,000 | none |
| ₹250 OFF | ₹15,000 | `MILESTONE250` − ₹250 (seen) |
| ₹400 OFF | ₹25,000 | `MILESTONE400` − ₹400 (seen) |
| ₹600 OFF | ₹50,000 | − ₹600 |
| ₹1,200 OFF | ₹1,00,000 | − ₹1,200 |
| ₹3,200 OFF | ₹2,00,000 | − ₹3,200 |
| ₹8,000 OFF | ₹5,00,000 | − ₹8,000 |

Thresholds come from the Offers sheet's "Shop for ₹X more" lines; only the codes marked "seen" have been read off a bill, so the test asserts the coupon amount, not the code.

Steps:
1. Empty the cart (item row cross, no confirmation)
2. Build up, at most 20 steps, until the Total Price reaches ₹50,000: on even steps raise the first raisable item row on the list's first screen to its next quantity option (`mbQty` → the radio after the checked one in `chipgroupQty` → `mbApply`; jumping to the highest option skipped the ₹250/₹400 tiers on 2026-12-15), otherwise relaunch, add an addable product from its page and open the cart from the page's pill
3. After each step read the bill (`tvDiscountedAmount` "CODE Coupon Applied", `tvDiscountedAmountText` "- ₹N")
4. Remove the first item row until the Total Price is below ₹15,000 (or the cart is empty), reading the bill after each removal

Must check:
- After every change the bill adds up (CART-09 rules) and shows exactly the coupon amount of the highest tier the Total Price has reached; no coupon row below ₹15,000
- The build-up applied at least the ₹250 and ₹400 coupons (on device 2026-12-02: none at ₹990–₹9,855, ₹250 at ₹15,540–₹22,470, ₹400 at ₹27,700–₹40,440; the ₹600 tier and above were not reached)
- Removals drop the coupon to a lower tier and finally to none

Do NOT do: tap Place Order or Pay; tap anything in the Offers sheet; apply other coupons. Never tap Pay; never save an address.

## Flow: CART-13 View Parcel amount matches the cart on every page
Suite: regression · Priority: P1 · Status: Automated (`MilestoneTest.viewParcelAmountMatchesCartOnAllPages`); FAILING on app bug #11 (discounted cart); also `MilestoneTest.viewParcelUpdatesAfterCartQuantityChange` (bar vs cart via the KNOWN BUG #11 check) (phone-checked 2026-12-14/15)
Start from: cart with at least 1 item (added from Home when empty)
Preconditions: logged in; cart writes allowed

Steps:
1. Open the cart; read its item count and Total Price (`tvMrpText`)
2. Open the first item's product page (`ivItem`) and read its cart pill
3. Relaunch to Home; read the bottom cart bar (`view_cart_bar`: `tvCartLabel` "View Parcel", amount `tvCartItemCount`)
4. Search "saree"; read the bar on the results
5. Relaunch; Collections tab → first tile → read the bar on the listing

Must check:
- Home, search results and collection listing: View Parcel amount = cart Total Price
- Product page: the pill shows the cart's item count. By design the product page pill shows only "View Parcel / NN item" (no amount and no milestone pill), so its amount is not checked

Do NOT do: tap Add on the product page, tap Place Order. Never tap Pay; never save an address.
Source: `CartBarController`, `res/layout/view_cart_bar.xml`

## Flow: CART-14 Milestone pill and Offers sheet beside View Parcel
Suite: regression · Priority: P1 · Status: Automated (`MilestoneTest.milestoneDetailsShownBesideViewParcel`); FAILING on app bug #12 (discounted cart); also `CartTest.emptyCartShowsEmptyState` (extended: milestone pill and Offers chip hidden on an empty cart, `HomePageFragmentObservers.kt:173-174`) (phone-checked 2026-12-15)
Start from: cart with at least 1 item
Preconditions: logged in; cart writes allowed

Steps:
1. Read the cart's Total Price as in CART-13
2. On Home, search results and a collection listing read the milestone pill left of View Parcel (`cvOfferCard`: `tvOfferTitle`, `tvOfferSubtitle`)
3. Relaunch to Home; tap the "Offers" chip (`tvOffersChip`) → Offers sheet (`tvSheetTitle`); read each tier row (`tvTierTitle`, `tvTierSubtitle`); close with Back

Must check:
- Pill title = next tier not yet reached ("Unlock Free Delivery", "Unlock ₹250 OFF", …; "All rewards unlocked" past ₹5,00,000); subtitle "Shop for ₹X more" with X = that tier's threshold − cart Total Price (Indian digit grouping); identical on all three pages
- Offers sheet: at least 3 rows in tier order; tiers from the next one up read "<headline>" / "Shop for ₹X more", reached tiers read "<gift> unlocked…"
- Not on the product page (see CART-13: no milestone pill there by design)

Do NOT do: tap anything in the Offers sheet. Never tap Pay; never save an address.
Source: `CartBarController`, `CouponOfferBottomSheetFragment`

### Special Price Store (app 4.1.6)

One product at a special price once the cart's regular Total Price reaches the threshold (Remote Config
`special_store_threshold`, default ₹10,000). Debug builds always have it on; the Home row shows only when the backend
sends a `special_store` slot with deals. Row title, tab labels and tags are Remote Config text, so tests never assert
the wording. The store page's scrolling strip never goes idle: `uiautomator dump` fails there, Appium reads it.

## Flow: STORE-01 Home row price tabs and store page
Suite: regression · Priority: P2 · Status: Automated (`SpecialStoreTest.tabsAndStorePageShowDealPrices`)
Start from: Home. Steps: scroll to the row (`rvSectionCards`) → tap each tab (`flPriceTab`) → "See all" (`tvSectionSeeAll`) → `rvStore` → back
Must check: every card's price and tag = the tab's price, below the struck price; same title on the page; "% Off" = saving rounded half-up

## Flow: STORE-02 Deal product page
Suite: regression · Priority: P2 · Status: Automated (`SpecialStoreTest.cardOpensProductAtDealPrice`)
Steps: store page → tap a card image → `SpecialProductFragment` (`rvProduct`) → back
Must check: name and price per piece match the card; Add (`mbApply`) shows

## Flow: STORE-03 Locked below the threshold
Suite: regression · Priority: P2 · Status: Automated (`SpecialStoreTest.lockedBelowThreshold`)
Steps: empty the cart → Add on a card → locked sheet (`tvSheetTitle`, `tvCartAmount`, `tvThreshold`) → "Continue shopping"; repeat with one product in the cart
Must check: sheet's cart value = cart Total Price; amount to go = threshold − cart value; no deal line in the cart

## Flow: STORE-04 Add, keep, replace and remove a deal
Suite: regression · Priority: P1 · Status: Automated (`SpecialStoreTest.pickKeepReplaceAndRemoveDeal`)
Start from: emptied cart, one product raised to the threshold
Steps: Add a deal ("Added") → Add another → "only 1 item" sheet → Keep → Add again → Replace → cart → Home → tap "Added" to remove
Must check: Keep leaves the first pick, Replace swaps it; the cart holds one deal line (`tvDealBadge`), one set, charged the deal price; none after removal
Do NOT do: tap Place Order or Pay

## Flow: STORE-05 Deal leaves the cart with the regular items
Suite: regression · Priority: P2 · Status: Automated (`SpecialStoreTest.dealLeavesCartBelowThreshold`)
Steps: as STORE-04 up to the first deal → cart → remove the only regular line
Must check: the backend takes the deal out too: empty state, no cart bar on Home
Source: `specialstore/` (`SpecialStoreActions`, `SpecialStoreCartState`), `CartItemViewHolder.kt`

### Orders

## Flow: ORD-01 Orders list / empty state
Suite: smoke · Priority: P1 · Status: Automated (`OrdersTest.ordersShowRowsOrEmptyState`); also `OrdersTest.ordersPageOnWithoutRepeats` (phone-checked 2026-12-14/15)
Start from: logged in, Home

Steps:
1. Tap Orders tab (`dealsFragment`) → `postOrderRecyclerView` rows, or `clEmptystate`
2. Scroll → more rows load

Must check:
- Rows or empty state; title "My Orders"

Notes: empty-state copy differs for `experimentalSegment == "b"`; optional top banner (RC `my_orders_top_banner`).
Source: `deals/presentation/view/MyPaymentFragment.kt:343-379`

## Flow: ORD-02 Order detail
Suite: regression · Priority: P1 · Status: Automated (`OrdersTest.orderDetailShowsStatus`); po_journey: detail section equals the first row's (when on screen), summary "Delivered on …" / "Your Order is Cancelled" / "Delivery Failed!"; skips with no orders (strengthened 2026-12-14, not yet run on a device); also `OrdersTest.orderInvoiceOpensCustomTab` (SKIPS while the first order has no invoice yet; each run downloads the invoice PDF into the app's folder) (phone-checked 2026-12-15)
Start from: Orders list with at least one order

Steps:
1. Tap an order → order detail
2. Tap `btn_track_order` / `tvInvoice` → Custom Tab → Back

Must check:
- Status section matches the order (delivered / cancelled / arriving)

Do NOT do: `btn_pay` ⛔ (confirms order or starts gateway), rating stars ⛔, `mbCall`, `mbWhatsapp`
Source: `deals/presentation/view/OrderDetailFragment.kt:709-760`

## Flow: ORD-03 Exchange request up to Submit
Suite: regression · Priority: P2 · Status: Needs fixture
Start from: delivered order detail
Preconditions: RC `exchange_allowed_b`; a delivered test order

Steps:
1. Tap `btn_exchange_item` → exchange form; `btnPolicyInfo` → return-policy sheet
2. Configure items (video mandatory for defective if RC `exchange_media_mandatory_defective`)

Must check:
- `btnSubmit` becomes enabled when the form is valid

Do NOT do: tap `btnSubmit` ⛔
Source: `OrderDetailFragment.kt:472`, `deals/presentation/view/ExchangeFragment.kt:142`

## Flow: ORD-04 Wallet (read-only)
Suite: regression · Priority: P2 · Status: Automated (`WalletTest.walletShowsBalance`); also `WalletTest.showMoreAddsFourTransactionsAtATime` (phone-checked 2026-12-14/15)
Start from: Home `llWallet`, Settings `tvWallet`, or `https://bizup.app/wallet`

Steps:
1. Open wallet → balance, FAQ, load more

Must check:
- Wallet screen loads

### Profile

## Flow: PROF-01 Open Profile
Suite: smoke · Priority: P1 · Status: Automated (`ProfileTest.profileShowsUserDetails`)
Start from: logged in, Home

Steps:
1. Tap `ivProfile` → shimmer → `clProfile`

Must check:
- `tvYourName`, `tvCity` ("India" if empty), `tvMobNo` shown (`tvBusiness` is not checked: it sits inside `llCard`, hidden)

Notes: `onedaydelivery` hides `rvVideos`, `tvSectionText`, `tvVisitedVideo`, `mbViewAll`; `ivJoinCommunity` needs RC
`wa_community_banner` and a seller. Source: `ui/profile/ProfileFragment.kt:229-306,353-360`

## Flow: PROF-02 Switch language from Profile
Suite: regression · Priority: P1 · Status: Implemented (`ProfileTest.languageSwitchChangesStrings`); blocked by app bug #10 (language switch after cold start in English)
Start from: Profile

Steps:
1. Tap `mbHindi` → UI re-renders in Hindi
2. Tap `mbEnglish` → back to English (teardown)

Must check:
- Selected button highlighted; strings change language

Source: `ProfileFragment.kt:430-484`

## Flow: PROF-03 Edit details dialog (no save)
Suite: regression · Priority: P1 · Status: Automated (`ProfileTest.editDetailsDialogValidates`); also `ProfileTest.shortPincodeClearsCityAndState` (phone-checked 2026-12-14/15)
Start from: Profile

Steps:
1. Tap `tvEditProfile` → address form dialog (source "profile")
2. Clear a required field → validation message
3. Close with `ivClose`

Must check:
- Dialog opens; validation works

Do NOT do: `btnSaveContinue` ⛔
Source: `ProfileFragment.kt:531-539`, `AddressFormDialogFragment.kt:161-165`

## Flow: PROF-04 Sell on Navo up to Finish
Suite: regression · Priority: P2 · Status: Automated (`ProfileTest.sellOnNavoValidatesWithoutRegistering`); also `ProfileTest.sellOnNavoRejectsBlankFields` (phone-checked 2026-12-14/15). "Name empty / city empty alone" is covered by `ProfileTest.sellOnNavoRejectsBlankFields` (one generic toast; no field is named)
Start from: Profile

Steps:
1. Tap `mbSell` → registration (`etName`, `etBizName`, `etCity`, `etAddress`, `etNote`)
2. Tap `btnNext` with empty fields → "enter info" toast
3. Fill and Next → interests → Finish with none selected → "Select at least 1 interest"

Must check:
- Validation messages; interests screen reached

Do NOT do: `btnFinish` with an interest selected ⛔ (registers as seller)
Notes: crash risk for users without location / categories. Source: `ui/editprofile/UpdateProfileFragment.kt:92,121-132`, `UpdateInterestsFragment.kt:97,135-140`

## Flow: PROF-05 KYC via WhatsApp (intent only)
Suite: regression · Priority: P2 · Status: Implemented (`ProfileTest.kycButtonShown`); skips: button hidden in this build
Start from: Profile

Steps:
1. Tap `mbKyc` → WhatsApp opens with prefilled text

Must check:
- WhatsApp comes to foreground (or intent fired); return with Back

Do NOT do: press send in WhatsApp
Source: `ProfileFragment.kt:638-660`

## Flow: PROF-06 Join community (intent only)
Suite: regression · Priority: P3 · Status: Automated (`ProfileTest.communityBannerShown`; shown-check, never tapped)
Start from: Profile (seller with RC `wa_community_banner`)

Steps:
1. Scroll to `ivJoinCommunity` (shown-check only, never tapped)

Must check:
- Banner displayed with a non-empty box on screen

Do NOT do: tap the banner (opens an external link) or join the community
Source: `ProfileFragment.kt:627-636`

## Flow: PROF-07 Parcel / cart shortcut
Suite: regression · Priority: P2 · Status: Implemented (`ProfileTest.parcelShortcutOpensCart`); skips: button hidden in this build
Start from: Profile

Steps:
1. Tap `mbParcel` with empty cart → nothing happens
2. With a cart → cart opens

Must check:
- No-op on empty cart; cart opens when seeded

Source: `ProfileFragment.kt:396-413`

## Flow: PROF-08 Watched videos
Suite: regression · Priority: P3 · Status: Automated (`ProfileTest.continueWatchingOpensListing`)
Start from: Profile (not one-day-delivery)

Steps:
1. Tap a continue-watching item (`rvVideos`) → product / collection listing
2. Tap `mbViewAll` → visited videos (see TV-04)

Must check:
- Destination opens

Source: `ProfileFragment.kt:316-330`

## Flow: PROF-09 Refer & earn from Profile
Suite: regression · Priority: P2 · Status: Automated (`ProfileTest.referBannerOpensReferEarn`); also `ProfileTest.backFromReferReturnsToProfile` (phone-checked 2026-12-15)
Start from: Profile

Steps:
1. Tap `ivRefferBanner` or `ivRefer` → Refer & earn (`refer_count_pill`)

Must check:
- Refer screen opens

Source: `ProfileFragment.kt:558-564`

### Settings & help

## Flow: SET-01 Settings static pages
Suite: regression · Priority: P2 · Status: Automated (`SettingsTest.staticPagesOpen`); also `DeepLinkTest.settingsLinkOpensSettings` (the `/my-profile/settings` link)
Start from: Profile → `ivSetting` (or `https://bizup.app/my-profile/settings`)

Steps:
1. Tap each `lvSetting` row by text: FAQs, About Us, Support, Terms & Conditions, Privacy, Shipping, Return, Refund → web page
2. Back each time (`ibBack` on Settings)

Must check:
- Web view loads for each row; `ivVersion` shows the version name

Notes: rows have no ids — select by text. Source: `ui/settings/SettingFragment.kt:63-156`

## Flow: SET-02 Wallet from Settings
Suite: regression · Priority: P2 · Status: Automated (`SettingsTest.walletFromSettings`); also `SettingsTest.backFromWalletReturnsToSettings` (phone-checked 2026-12-15)
Start from: Settings

Steps:
1. Tap `tvWallet` → Wallet (ORD-04)

Must check:
- Wallet opens

Source: `SettingFragment.kt:87-89`

## Flow: SET-03 Help screen via chat link
Suite: regression · Priority: P3 · Status: Needs fixture (no chat card links to the help screen)
Start from: Neha chat card linking to `bizup.app/help`

Steps:
1. Tap the help link → help carousel

Must check:
- Carousel shows (RC `help_image`, `help_titles`, `help_sub_titles`)

Do NOT do: `btnHelp` (WhatsApp to a hardcoded number)
Source: `chat/presentation/ChatLinkRouter.kt:51`, `ui/HelpFragment.kt:77`

### Chat (Neha)

## Flow: CHAT-01 Open chat, greeting per source
Suite: smoke · Priority: P1 · Status: Automated (`ChatTest.homeChatShowsGreetingAndCloses`; regression, per source: `ChatTest.chatSourceShowsItsOpenerAndChips`); also `ChatTest.closeDialogNoKeepsChat` (phone-checked 2026-12-14/15)
Start from: logged in, Home
Preconditions: none (the test starts a fresh chat itself; the header entry needs RC `bot_allowed`)

Steps:
1. Open chat through the deep link `https://bizup.app/chat?source=home` (the header icon `ivWhatsapp` needs RC `bot_allowed`, off for the test account) → chat (`chatRecyclerView`)
2. If the debug new-chat button `newChatButton` is shown, tap it and confirm (`btnDialogPositive`): starts a fresh session so old history does not hide the greeting
3. Back → close-chat confirm dialog → confirm

Must check:
- Greeting text for source `home`
- Per source (orders, cart, product, payment, collections, cart_reminder, none = `notification`): after a new chat, the opener bubble equals `openerFor(source).message` and the chips in view (`suggestionsBar`, id-less TextViews) are that source's chip list from its first chip on

Variations: floating `flChatEntry` on Home / Collections / Orders / product page; `https://bizup.app/chat?source=orders`; cart help (CART-08)
Notes: floating entry hidden for repeat buyers. Source: `chat/presentation/ChatSource.kt:36-77`, `MainActivityChatEntry.kt:92-157`

## Flow: CHAT-02 Send message / canned keyword reply
Suite: regression · Priority: P1 · Status: Automated (`ChatTest.cannedKeywordGetsBotReply`, `ChatTest.blankInputSendsNothing`); also `ChatTest.offerSynonymsGetOffersReply` (phone-checked 2026-12-14/15)
Start from: chat

Steps:
1. Type "offer" in `messageInput`, tap `sendButton` → input clears → canned bot reply (debug, no backend)

Must check:
- Bot reply bubble/card appears
- Negative: Send with empty or whitespace-only input adds no user bubble (`textMessage` as a direct child of `bubble` = user bubble); "offer" afterwards adds one (control). Source: `ChatFragment.kt:311-314`, `ChatViewModel.kt:117-119`

Variations: tap a chip in `suggestionsBar` (debug only); a free-text message goes to the chatbot backend (logged server-side)
Source: `ChatFragment.kt:311-315`, `chat/presentation/ChatViewModel.kt:198-208`

## Flow: CHAT-03 Card links from chat
Suite: regression · Priority: P2 · Status: Automated (`ChatTest.referCardLinkOpensReferEarn`); also `ChatTest.settingCardLinkOpensSettings`, `ChatTest.profileCardLinkOpensProfile` (phone-checked 2026-12-14/15)
Start from: chat

Steps:
1. Send "refer" → canned card → tap its link → Refer & earn

Must check:
- Destination screen opens

Notes: router maps wallet, refer-earn, my-profile, settings, help, orders, claims, cart, collection, catalog, occasion,
order-details, home. Source: `ChatLinkRouter.kt:47-77`, `chat/sample/ChatSampleResponder.kt:58`

## Flow: CHAT-04 Expert hand-off card
Suite: regression · Priority: P2 · Status: Automated (`ChatTest.expertCardShowsCallMeReply`; never opens WhatsApp or a call); also `ChatTest.expertCardFollowsExpertHours` (online badge in hours; hours note and no video-call action outside; the debug sample expert has no `videoCallLink`, so the in-hours video action is never shown) (phone-checked 2026-12-15)
Start from: chat (debug)

Steps:
1. Send "expert" → card with video call / WhatsApp / "Call me"
2. Tap "Call me" → local canned reply

Must check:
- Card rendered; "Call me" reply appears

Do NOT do: video call or WhatsApp actions ⛔
Notes: expert hours Mon–Sat 10:00–18:59. Source: `ChatViewModel.kt:180-186`, `ChatSource.kt:84-88`

## Flow: CHAT-05 New chat / close chat dialogs
Suite: regression · Priority: P3 · Status: Automated (`ChatTest.newChatAndCloseDialogs`); also `ChatTest.newChatCancelKeepsHistory` (phone-checked 2026-12-14/15)
Start from: chat with history

Steps:
1. Tap `newChatButton` → confirm (`btnDialogPositive`) → history cleared, greeting shown
2. Tap `backButton` → close-chat confirm → confirm → previous screen

Must check:
- History cleared; chat closes

Source: `ChatFragment.kt:286-307`

## Flow: CHAT-06 Photo / mic in chat
Suite: regression · Priority: P3 · Status: Manual only
Start from: chat

Steps:
1. `attachButton` → picker → photo uploads ⛔; `micButton` → RECORD_AUDIO permission

Must check:
- (manual) picker / permission appear

Do NOT do: upload real photos from automation

### Refer & earn

## Flow: REF-01 View and filter referrals
Suite: regression · Priority: P2 · Status: Implemented (`ReferTest.referralChipsFilter`); skips: filter chips hidden in this build
Start from: `https://bizup.app/refer-earn` or Profile → `ivRefer`

Steps:
1. Wait for `refer_count_pill`
2. Tap `chip_pending`, `chip_joined`, `chip_purchased`, `chip_all`

Must check:
- Count shown; list filters; `refer_empty_state` when none

Source: `refer/presentation/view/ReferEarnFragment.kt:296-300`

## Flow: REF-02 Invite a friend up to Send
Suite: regression · Priority: P1 · Status: Automated (`ReferTest.sendEnabledOnlyForValidNumber`, `ReferTest.sendDisabledForLeadingZeroAndCleared`); also `ReferTest.eleventhDigitNotAccepted` (phone-checked 2026-12-14/15)
Start from: Refer & earn

Steps:
1. Enter 9 digits → `refer_btn_send` disabled
2. Enter a valid 10-digit number → `refer_btn_send` enabled

Must check:
- Send enabled only for a valid 10-digit number
- Negative: "0123456789" (leading 0) keeps it disabled; clearing a valid number disables it again (`ReferEarnFragment.kt:231-234`)

Do NOT do: tap `refer_btn_send` ⛔ (calls `sendReferral` and opens WhatsApp); `refer_btn_contact` reads contacts
Notes: code accepts first digit 1–9 (comment says 6–9). Source: `ReferEarnFragment.kt:227-283,400-412`, `refer/presentation/viewmodel/ReferEarnViewModel.kt:34-40`

### Engagement

## Flow: ENG-01 In-app rating sheet
Suite: regression · Priority: P2 · Status: Needs fixture
Start from: Home, ~20 s after launch
Preconditions: session/impression counts above RC `in_app_review_session_count` / `in_app_review_impression_count`; seller; `reviewCount % 5 == 0`

Steps:
1. Sheet appears → tap `btnCancel`

Must check:
- Sheet dismisses; Home usable

Do NOT do: submit a rating (rating > 4 opens Play Store)
Source: `MainActivity.kt:362-374`, `CustomInAppReviewBottomSheet.kt:75-122`

## Flow: ENG-02 Video-call rating after order
Suite: regression · Priority: P3 · Status: Needs fixture
Start from: order-success sheet after a PaymentFragment payment (stub)

Steps:
1. Order-success sheet shows rating

Must check:
- Sheet shown

Do NOT do: Submit ⛔ (`submitVideoCallRating`)
Source: `homepage/presentation/view/OrderSuccessBottomSheet.kt:144-151`

## Flow: ENG-03 Push notification → deep link
Suite: regression · Priority: P2 · Status: Automated (`DeepLinkTest.pushLinksOpenTargetScreens`); also `DeepLinkTest.unknownPathKeepsAppRunningAndBackReturnsHome`, `DeepLinkTest.profileLinkOpensProfile`, `DeepLinkTest.orderDetailsLinkWithoutIdDoesNotCrash` (the last ends KNOWN BUG #15) (phone-checked 2026-12-14/15); also `DeepLinkTest.navofashionLinkOpensSameScreen` (navofashion.in/wallet opens Wallet), `DeepLinkTest.settingsLinkOpensSettings`, `DeepLinkTest.cartLinkOpensCart` (app closed) and `DeepLinkTest.cartLinkDuringAppStartOpensCart` (KNOWN BUG #16 when the cart never loads; timing-dependent, passed on its device run) (phone-checked 2026-12-15)
Start from: logged in

Steps:
1. Fire the deep-link equivalent of the push's `metaData.link` (e.g. `https://bizup.app/refer-earn`) → target screen

Must check:
- Target screen opens
- Negative: an unknown path (`https://bizup.app/nope-unknown-path`) maps to `NavigationState.HOME` (`DeepLinkParser.kt:103-106`) but `MainActivity` then opens it on the website in a Chrome Custom Tab; the app keeps running and Back returns to Home
- Negative: `https://bizup.app/order-details` with no ids crashes the app (app bug #15)

Notes: real FCM pushes go to `MainActivity` (not exported) and cannot be injected via adb; test the link instead.
Unknown bizup.app paths open the website in a Chrome Custom Tab (`MainActivity.kt` ~963), which stays on top of the app's task across a relaunch; `AppControl.launch` now presses Back past it.
Source: `notification/.../BizupMessagingService.kt:186-205`, `MainActivity.kt:418-422`

---

## 5. Proposed build order

1. **P1 smoke:** HOME-02, HOME-03, SRCH-01, COLL-01, TV-01, PDP-01, PDP-02, CART-01, CART-06, ORD-01, PROF-01, CHAT-01
   (extend HOME-01 to full checks)
2. **P1 regression:** HOME-04, HOME-08, COLL-02, CART-04, CART-05, ORD-02, PROF-02, PROF-03, CHAT-02, REF-02
3. **P2**, then **P3**.

Interruption handlers to add first (they affect most flows): location prompt, `HomePopupBottomSheet`, in-app review
sheet, `AdBottomSheetFragment`, `PreEnquiryDialogFragment`.

Fixtures to arrange with backend / product:
- Account with a pending cart (CART-*, HOME-08), with at least one order (ORD-02) and a delivered order (ORD-03)
- An applicable coupon (CART-05) — seeded on staging by `StagingApi` when `NAVO_SEED_INTERNAL_KEY` is set
- Remote Config test values: `visual_search_stub`, `coupon_offer`, `pdp_coupons`, `exchange_allowed_b`, review thresholds
- Banner fixtures per `clickType` (HOME-05); a valid occasion slug (COLL-03)
- Payment gateway test mode or stub (CART-07, ENG-02)

---

## 6. Appendix

### Not reachable from the UI (left out)
| Screen | Why |
|---|---|
| Categories (`category/`, `CategoryActivity`) | Nothing starts it (only `adb am start`) |
| `ui/filter/FilterFragment` | Only entry is `CatalogFragment`, which is not a Fragment |
| `SearchSellerFragment`, `SearchVideoFragment` | Search adapter always creates `SearchResultFragment`; tabs hidden |
| Saved items (`SavedCategoryFragment`) | No navigation into it |
| `EnquiryDetailsFragment`, `ExchangeStatusFragment`, `SellerInfoFragment`, `DealsFragment` | Declared in nav graph, never navigated to |
| Biz card, profile-pic edit, My Videos, video upload | Entry views hidden / adapters unused |
| User profile v2 | Only via Neha `/enquiries` for sellers |
| Old auth (`LoginActivity`, Register/Interest, Splash fragments, capture-intent survey) | Replaced by Language → LoginV2 |

### App bugs and risks (for the Android devs)
1. **Clean debug build fails:** `ChatFragment` in `res/navigation/search_parent_nav.xml` lacks the `source` / `refId`
   arguments that `nav_graph.xml` declares, so Safe Args may generate Directions without `setSource`
   (`Unresolved reference 'setSource'` in `MyCollectionFragment.kt:170`, `PaymentDetailsFragment.kt:270`,
   `PaymentWebviewFragment.kt`).
2. `/cart/<id>` deep link matches two routes and opens the cart twice (`MainActivity.kt:490,620`).
3. Deep links `/seller/<id>`, `/my-seller`, `/my-claims`, `/settings` are declared but not routed (fall back to Home).
4. `DeepLinkManagerImpl` is all `TODO()` — crashes if ever used (`data/DeepLinkManager.kt:14-28`).
5. `!!` crash risks in seller registration for users without location or categories (`UpdateProfileFragment.kt:92,132`).
6. No offline / error UI on Home, Collections or search results (shimmer stays forever).
7. Refer validation accepts numbers starting 1–5 (comment says 6–9).
8. Help screen WhatsApp uses a hardcoded number instead of RC `whatsapp_number` (`HelpFragment.kt:77`).
9. RC key `oms_exchange_allowed` declared but unused.
10. **Language switch does not apply after a cold start in English** (seen on device, 4.1.4 debug on Galaxy A20):
    Profile → Hindi saves the choice and reloads to Home, but text stays English (even on reopening Profile) until
    the app is fully restarted. Switching after a cold start in Hindi works. Blocks PROF-02.
11. **"View Parcel" amount differs between pages when an item is discounted** (seen on device 2026-12-03, 4.1.4 debug):
    with a 10%-off item in the cart, the cart Total Price (MRP) is ₹18,630 and Home's "View Parcel" shows ₹18,630, but
    Search's "View Parcel" shows ₹17,466 (sum of discounted item lines). Product decision: the MRP Total is correct.
    Caught by CART-13.
12. **Milestone pill counts from the discounted total, not the MRP Total**: Home showed "Unlock extra ₹400 OFF / Shop
    for ₹7,534 more" (₹25,000 − ₹17,466) beside a "View Parcel ₹18,630" pill. Expected ₹6,370 more. Caught by CART-14.
13. **Price sort orders by MRP, not the price shown** (seen on device 2026-12-04, 4.1.4 debug): "Price (Low to High)" /
    "Price (High to Low)" order cards by the struck-out MRP, so discounted cards land out of order by the price the
    buyer pays (`mtPrice`). Product listing "Kurti Set", Low to High: ₹223 (MRP ₹235) then ₹221 (MRP ₹245); High to
    Low: ₹1265 (MRP ₹1405) then ₹1316 (MRP ₹1385). Collection " Winter Budget Bazaar", High to Low: ₹656 (MRP ₹690)
    then ₹670. "Fancy Saree", Low to High: ₹167 (MRP ₹185), ₹200 (MRP ₹210), ₹194 (MRP ₹215). Which price the sort
    should use is for the product owner; the test checks the price shown. Data-dependent: it shows only when the
    listing's MRP order differs from its shown-price order (a discount big enough to swap two neighbours), so a run
    can pass on a day the data lines up. Caught by LIST-01.
14. **Price filter matches the MRP, not the price shown** (seen on device 2026-12-04, 4.1.4 debug): product listing
    "Windcheaters", Price "300-400" listed 'Tpu - Long - Blue, Black, Grey, Olive, Teal' at ₹275 (MRP ₹305): only its
    MRP is in range. Same cause as #13 and data-dependent the same way: it shows only when a discounted card's MRP is
    in the range and its shown price is not. The test checks the price shown. Caught by LIST-02.
15. **Order-details deep link without an order id crashes the app** (seen on device 2026-12-14, 4.1.x debug):
    `https://bizup.app/order-details` with no ids: `MainActivity.kt` (~734-752) opens order detail with an empty list and
    `OrderDetailFragment.onViewCreated` reads element 0 (`OrderDetailFragment.kt:146`) → `ArrayIndexOutOfBoundsException`,
    the app closes (`RemoteConfig.kt:377` turns off the path that would skip the read). Risk: a push notification with a
    malformed link crashes the app for every buyer who taps it. `DeepLinkTest.orderDetailsLinkWithoutIdDoesNotCrash`
    reports KNOWN BUG #15.
16. **Cart link during app start never loads** (seen on device 2026-12-15, 4.1.x debug): `https://bizup.app/cart` opened
    while the app is still starting (~6 s after launch) leaves the cart on its loading placeholder
    (`profileShimmerLayout`) for ever, with no error. With the app closed (5/5) or settled for 25 s (2/2) the link opens
    the cart. Cause in the app unknown (the cart fetch `GET /v1/transaction/intent/fetch/bi/:id` ignores the id and
    returns the caller's cart). Risk: a buyer who taps a cart push while the app opens sees an endless loader.
    `DeepLinkTest.cartLinkDuringAppStartOpensCart` reports KNOWN BUG #16 when it hangs (timing-dependent: it passed on
    its device run).
17. **Re-tapping a tab needs two Backs** (seen on device 2026-12-15, 4.1.x debug, with Orders): re-tapping Orders (or
    Collection) navigates to it again without single-top (`MainActivity.kt` ~1549-1640, no reselect listener), so the
    first Back shows the same tab. `HomeTest.oneBackAfterRetappingTabReturnsHome` reports KNOWN BUG #17.

Minor (not numbered): search leaves the previous query's result cards on screen under a blank query (seen on device).
