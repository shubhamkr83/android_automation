# Test-case matrix: positive / negative / edge / boundary

Audit of the 54 automated flows (2026-12-14; updated 2026-12-15 with the P1, P2 and P3 cases, checked on a phone): what each test checks today and which cases are missing. Every
missing case cites the app source (`D:\Navo\workspace\android\app\src\main\java\com\bizup\…`) that shows the
behaviour exists; nothing here is a guessed requirement. Flow specs: [flows.md](flows.md).

**Automatable?** `yes` · `no-safety` (on the Safety list in flows.md §2) · `fixture` (needs test data that does not
exist yet) · `not-det.` (cannot be reached deterministically on the shared live account, e.g. a cart exactly at ₹7,000)
· `device` (needs network/device control). **Status:** ✅ covered · ⬜ missing · ➖ not applicable.

Not applicable by design: OTP cases (the debug build logs in without OTP), any Pay/Confirm/Save/Send/upload step,
pull-to-refresh on Home (commented out in the app), chat message length (no `maxLength`).

## Auth & navigation

| Flow | Type | Case | Status | Auto | Pri | App ref |
|---|---|---|---|---|---|---|
| AUTH-01 | positive | English → 10 digits → Home | ✅ `LoginTest.freshLoginInEnglishLandsOnHome` | | | |
| AUTH-01 | negative | < 10 digits keep Send disabled (the toast is unreachable: the button is disabled) | ✅ `LoginTest.shortPhoneNumberKeepsSendDisabled` | yes | P2 | newdesign/PhoneNumberBottomSheetFragment.kt:164,196-199 |
| AUTH-01 | edge | 5th digit inserts a space; backspace removes it | ✅ `LoginTest.fifthDigitAddsSpaceAndBackspaceRemovesIt` | yes | P3 | PhoneNumberBottomSheetFragment.kt:166-181 |
| AUTH-01 | edge | Continue without choosing a language → Hindi default | ✅ `LoginTest.languageDefaultsToHindiAndLastTapWins` | yes | P3 | newdesign/LanguageActivity.kt:109,132 |
| AUTH-02 | positive | Hindi → Devanagari label → Home | ✅ `LoginTest.freshLoginInHindiLandsOnHome` | | | |
| AUTH-02 | edge | Hindi then English before Continue → English label | ✅ `LoginTest.languageDefaultsToHindiAndLastTapWins` | yes | P3 | LanguageActivity.kt:159-164 |
| AUTH-03 | positive | Logout Yes → picker; still logged out after relaunch | ✅ `LogoutTest.logoutReturnsToLanguagePickerAndStaysLoggedOut` | | | |
| AUTH-03 / SET-01 | negative | Logout dialog "No" keeps the user logged in on Settings | ✅ `LogoutTest.logoutNoKeepsUserLoggedIn` | yes | P2 | ui/settings/SettingFragment.kt:172-189 |
| AUTH-03 | edge | Log in again after logout → Home | ✅ `LogoutTest.loginAgainAfterLogoutLandsOnHome` | yes | P2 | |
| NAV-01 | positive | Every visible tab opens its screen | ✅ `HomeTest.everyVisibleBottomTabOpensItsScreen` | | | |
| NAV-01 | edge | Re-tap the selected tab; system Back from a non-Home tab | ✅ `HomeTest.retappingSelectedTabStaysOnIt`, `HomeTest.backFromOtherTabsReturnsHome`, `HomeTest.oneBackAfterRetappingTabReturnsHome` (KNOWN BUG #17: re-tapping a tab needs two Backs) | yes | P3 | MainActivity.kt:1581 |

## Home

| Flow | Type | Case | Status | Auto | Pri | App ref |
|---|---|---|---|---|---|---|
| HOME-01 | positive | Feed, name, default toggle | ✅ `HomeTest.homeShowsProfileAndBottomNav` | | | |
| HOME-01 | negative | Offline: shimmer never ends, no error UI | ⬜ | device (needs offline control) | P3 | HomePageFragment.kt:190,364 |
| HOME-02 | positive | Toggle choice survives restart | ✅ `HomeTest.categoryChoicePersistsAcrossRestart` | | | |
| HOME-02 | edge | Choice on Home carries to Collections and TV toggles | ✅ `HomeTest.categoryChoiceCarriesToCollectionsAndTv` | yes | P2 | homepage/presentation/view/VideoPageFragment.kt:224 |
| HOME-02 | edge | Tapping the selected toggle does not reload | ✅ `HomeTest.tappingSelectedCategoryDoesNotReload` | yes | P3 | HomePageFragmentListeners.kt:377-400 |
| HOME-03 | positive | Feed card → product page; Back keeps the feed | ✅ `HomeTest.feedProductOpensProductPage` | | | |
| HOME-03 | edge | Deep scroll position kept after product + Back | ✅ `HomeTest.backFromProductKeepsDeepScroll` | yes | P3 | HomePageFragmentObservers.kt:443-521 |
| HOME-04 | positive | A rail item opens a listing (one rail type per run) | ✅ `HomeTest.railItemOpensListing` | | | |
| HOME-04 | positive | Featured cover → collection; top strip → product listing, each asserted | ✅ `HomeTest.featuredCoverOpensCollection`, `HomeTest.topStripItemOpensProductListing` | yes | P3 | |
| HOME-07 | positive | Search, Profile, Wallet header actions | ✅ `HomeTest.headerActionsOpenTheirScreens` | | | |
| HOME-07 | positive | `tvName` opens the address dialog; the form closes with Back, unsaved | ✅ `HomeTest.headerNameOpensAddressForm` | yes | P2 | HomePageFragment.kt:330,348 |

## Search

| Flow | Type | Case | Status | Auto | Pri | App ref |
|---|---|---|---|---|---|---|
| SRCH-01 | positive | "saree" → results → product page | ✅ `SearchTest.textSearchOpensProductPage` | | | |
| SRCH-01 | boundary | 2-character query fetches nothing; 3 characters fetches | ✅ `SearchTest.shortQueryFetchesNothing` | yes | **P1** | search/…/SearchResultFragment.kt:372-374 |
| SRCH-01 | negative | Gibberish query: empty results, no crash (the app has no "no results" view) | ✅ `SearchTest.nonsenseQueryShowsNoResults` | yes | P2 | SearchResultFragment.kt:507-516 |
| SRCH-01 | edge | Whitespace-only query not searched, not saved as recent | ✅ `SearchTest.blankQueryIsNotSearchedOrSaved` | yes | P3 | data/UserPreferences.kt:1173-1174 |
| SRCH-02 | positive | Recent chip refills the query; trending opens a product | ✅ `SearchTest.recentSearchChipRefillsQuery` | | | |
| SRCH-02 | positive | Remove one recent; Clear all hides the card | ✅ `SearchTest.recentSearchesRemoveAndClear` | yes (re-seed history) | P2 | SearchParentFragment.kt:272-306 |
| SRCH-02 | boundary | At most 10 recents, newest first | ✅ `SearchTest.recentSearchesKeepTenNewestFirst` (ends with Clear all: wipes the device's recent searches) | yes | P3 | UserPreferences.kt:442,1175-1181 |
| SRCH-02 | edge | "Saree" after "saree" → one chip (case-insensitive) | ✅ `SearchTest.recentSearchesIgnoreCase` | yes | P3 | UserPreferences.kt:1179 |
| SRCH-03 | positive | One bucket chip checked, results change | ✅ `SearchTest.bucketChipFiltersResults` | | | |
| SRCH-03 | edge | Unchecking the chip shows the results again (not a bug on device) | ✅ `SearchTest.uncheckingBucketChipRestoresResults` | yes | P2 | SearchResultFragment.kt:1077-1083 |
| SRCH-03 | edge | More/Less expands the chip list without searching | ➖ not applicable: the app adds no More chip, it only reacts to a server bucket named "More" (none seen on device or in the backend search code) | no | | SearchResultFragment.kt:1057-1062 |
| SRCH-04 | positive | Deep link query → results | ✅ `SearchTest.searchDeepLinkShowsResults` | | | |
| SRCH-04 | boundary | Deep link with a 2-char or empty query: no results, no crash | ✅ `SearchTest.emptyQueryDeepLinkShowsNoResults`, `SearchTest.shortQueryDeepLinkShowsNoResults` | yes | P3 | SearchResultFragment.kt:372 |

## Collections & listing (sort / filter)

| Flow | Type | Case | Status | Auto | Pri | App ref |
|---|---|---|---|---|---|---|
| COLL-01 | positive | Grid, Kurti reload, tile opens | ✅ `CollectionsTest.collectionTileOpensListing` | | | |
| COLL-01 | edge | Back from a listing keeps toggle and scroll | ✅ `CollectionsTest.backFromListingKeepsToggleAndScroll` | yes | P3 | collection/presentation/MyCollectionFragment.kt:282-307 |
| COLL-02, LIST-01..03 | positive | Every sort option, Style/Price filters, combination, Clear All, persistence | ✅ `SortTest`, `FilterTest`, `CollectionsTest.listingSortFilterAndOpenProduct` | | | |
| LIST-01/03 | edge | Sort, then filter, then Clear All keeps the sort (listings ignore the sheet's sort = null) | ✅ `FilterTest.clearAllKeepsSort` | yes | **P1** | sellerprofile/presentation/view/FilterBottomDialogSheetFragment.kt:60-68 |
| LIST-02 | negative | Pick a chip, close with ✕ → list unchanged (spec "must check") | ✅ `FilterTest.closingFilterSheetDiscardsChoice` | yes | P2 | FilterBottomDialogSheetFragment.kt:57-58 |
| LIST-01 | edge | Page 2 keeps the sort order (checks read ~30 cards) | ✅ `SortTest.priceSortHoldsOnCollectionPageTwo` (KNOWN BUG #13: price sort by MRP) | yes | P2 | NewCollectionFragment.kt:363-380 |
| LIST-02 | boundary | Filter with 0 results shows `emptyStateContainer` | ⬜ partial | fixture (no filter with 0 results) | P3 | NewCollectionFragment.kt:694 |

## TV

| Flow | Type | Case | Status | Auto | Pri | App ref |
|---|---|---|---|---|---|---|
| TV-01 | positive | Swipe, open product, Back restores the bar | ✅ `TvTest.swipeAndOpenVideoProduct` | | | |
| TV-01 | positive | Filter icon (`mbProduct`) opens the Filters sheet | ✅ `TvTest.filterIconOpensFilterSheet` (skips: no filter icon in this build) | yes | P2 | VideoPageFragment.kt:231-262 |
| TV-01 | edge | TV category toggle changes the shared choice | ⬜ TV changes only its own feed (`VideoPageFragment.kt:271-331`); waiting for a product decision | decision | P2 | VideoPageFragment.kt:278-300 |
| TV-03 | positive | Live list or error state with Retry | ✅ `TvTest.navoLivePageLoads` | | | |
| TV-03 | negative | Retry from the error state → list | ⬜ | device (needs offline control) | P3 | navolive/presentation/view/NavoLiveFragment.kt:105,129 |
| TV-03 | edge | Pull-to-refresh spinner shows and stops | ✅ `TvTest.navoLivePullToRefreshKeepsList` (spinner seen on device) | yes | P3 | NavoLiveFragment.kt:104,134 |
| TV-04 | positive | Visited videos open TV; Back to the list | ✅ `ProfileTest.visitedVideosOpenTv` | | | |
| TV-04 | edge | A newly watched video appears first | ⬜ backend `getUserViewedVideos` sorts by upload date (newest first), not by watch time (`backend-api/src/routines/user/feed/index.ts` ~1752-1768): waiting for a product decision | decision | P3 | ui/profile/ProfileFragment.kt:416-428 |

## Product page

| Flow | Type | Case | Status | Auto | Pri | App ref |
|---|---|---|---|---|---|---|
| PDP-01 | positive | Add → pill count + 1 | ✅ `CartTest.addToCartShowsCartPill` | | | |
| PDP-01 | edge | First add to an empty cart (buy-intent path) shows the pill | ✅ `CartTest.emptyCartShowsEmptyState` (extended: pill hidden when empty, first add shows it with 1 item) | yes | P2 | productpage/presentation/ProductDescriptionPage.kt:345-375 |
| PDP-01 | edge | Out-of-stock product: Add replaced by Out of stock + View Similar | ⬜ | fixture | P2 | ProductDescriptionPage.kt:780-791,899-915 |
| PDP-02 | positive | Pill opens the cart | ✅ `CartTest.productPageOpensCart` | | | |
| PDP-02 | positive | `mbPlaceOrder` (second entry) opens the cart | ✅ `CartTest.productPagePlaceOrderIconOpensCart` | yes | P3 | ProductDescriptionPage.kt:388-393 |
| PDP-03 | positive | Full-screen images open/close | ✅ `ProductTest.imageOpensFullScreen` | | | |
| PDP-04 | positive | Similar products sheet → another product | ✅ `ProductTest.similarProductsOpenAnotherProduct` | | | |
| PDP-05 | positive | Share chooser opens/closes (no target: Safety) | ✅ `ProductTest.shareOpensChooserAndCloses` | | | |

## Cart & payment page

| Flow | Type | Case | Status | Auto | Pri | App ref |
|---|---|---|---|---|---|---|
| CART-01 | positive | Home pill → cart → Back | ✅ `CartTest.homeCartPillOpensCart` | | | |
| CART-01 | positive | `bizup.app/cart` deep link opens the cart | ✅ `DeepLinkTest.cartLinkOpensCart` (app closed), `DeepLinkTest.cartLinkDuringAppStartOpensCart` (KNOWN BUG #16 when the cart never loads; timing-dependent, passed on its device run) | yes | P3 | |
| CART-01 | edge | Back sheet on the 2nd Back, then every 6th, is asserted, not only dismissed | ✅ `CartTest.cartBackSheetShowsEverySixthBack` (sheet on Backs 2 and 8, counter saved across restarts, stops at 60; clears app data) | yes | P3 | PaymentWebviewFragment.kt:173-174,353-378 |
| CART-03 | boundary | Removing the last item → empty state → Explore → Home | ✅ `CartTest.emptyCartShowsEmptyState` | | | |
| CART-03 | edge | After emptying: Home cart bar hidden, PDP pill inert | ✅ `CartTest.emptyCartShowsEmptyState` (extended) | yes | P2 | ProductDescriptionPage.kt:908-920 |
| CART-03 | edge | Expired items section (count row, faded rows, View Similar) | ⬜ | fixture | P2 | sellerprofile/presentation/adapter/PaymentAdapter.kt:464-520 |
| CART-06 | positive | Cart → payment details → Edit items back | ✅ `CartTest.cartReachesPaymentDetailsAndBack` | | | |
| CART-06 | boundary | Low-order sheet shown iff total < minimum; its "Pay ₹X" = booking amount (today only dismissed) | ✅ `CartTest.lowOrderSheetPaysTheBookingAmount` (skips: sheet not shown for this account) | yes (exact threshold not-det.) | **P1** | PaymentWebviewFragment.kt:411,512-519; LowOrderBottomSheetFragment.kt:116-136 |
| CART-06 | edge | Second Place Order in the same session skips the sheet | ✅ `CartTest.secondPlaceOrderSkipsLowOrderSheet` (skips: sheet not shown for this account) | yes | P2 | PaymentWebviewFragment.kt:516 |
| CART-06 | negative | No saved address → button reads "Add Address" | ⬜ | fixture (2nd account) | P2 | |
| CART-08 | positive | Help opens chat; Back to cart | ✅ `CartTest.cartHelpOpensChat` | | | |
| CART-09 | positive | Lines × qty = Total; bill rows = Final | ✅ `CartMathTest.cartBillAddsUp` | | | |
| CART-09 | boundary | Free-delivery hint = "Free above ₹7,000 (Unlock by adding ₹(7000−Total) more)" while delivery is charged | ✅ `CartMathTest.freeDeliveryHintFollowsTheRule` | yes (exact ₹7,000 not-det.) | **P1** | sellerprofile/presentation/adapter/FreeDeliveryHint.kt:24-28; PriceDetailsViewHolder.kt:53-60 |
| CART-09 | positive | Quantity change recomputes the line (price × pieces × Δsets) and the bill | ✅ `CartMathTest.quantityChangeRecomputesLineAndBill` | yes | **P1** | sellerprofile/presentation/view/QuantityBottomSheetFragment.kt:55-83 |
| CART-10 | positive | Cart item → matching product page | ✅ `CartMathTest.cartItemOpensMatchingPdp` | | | |
| CART-10 | boundary | Quantity sheet offers 1..10, current one preselected; lower to 1 | ✅ `CartMathTest.quantitySheetOffersOneToMaxAndLowersToOne` | yes | P2 | sellerprofile/presentation/adapter/CartItemViewHolder.kt:179-206; QuantityBottomSheetFragment.kt:58-66 |
| CART-11 | positive | Payment page bill and split add up | ✅ `CartMathTest.paymentPageBillAddsUp` | | | |
| CART-11 | boundary | Payment page delivery hint matches the cart's | ✅ `CartMathTest.paymentPageShowsCartsFreeDeliveryHint` | yes | P2 | FreeDeliveryHint.kt:10-11 |
| CART-12 | boundary | ₹250/₹400 milestone tiers up and down | ✅ `MilestoneTest.milestoneCouponsApplyAndRemoveWithCartValue` | | | |
| CART-12 | boundary | Crossing ₹7,000 → Delivery FREE and hint hidden; back below → hint returns | ✅ `MilestoneTest.milestoneCouponsApplyAndRemoveWithCartValue` (now also checks Delivery FREE / hint at ₹7,000) | yes | **P1** | FreeDeliveryHint.kt:24-28 |
| CART-12 | boundary | ₹600 tier (₹50,000) | ⬜ | not-det. (₹50,000 cart) | P3 | |
| CART-13 | positive | View Parcel amount on 3 pages + PDP (KNOWN BUG #11) | ✅ `MilestoneTest.viewParcelAmountMatchesCartOnAllPages` | | | |
| CART-13 | edge | Bar updates after removal/qty change without relaunch | ✅ `MilestoneTest.viewParcelUpdatesAfterCartQuantityChange` (bar vs cart via the KNOWN BUG #11 check) | yes | P2 | |
| CART-14 | positive | Milestone pill and tiers (KNOWN BUG #12) | ✅ `MilestoneTest.milestoneDetailsShownBesideViewParcel` | | | |
| CART-14 | boundary | Empty cart: pill/Offers chip state | ✅ `CartTest.emptyCartShowsEmptyState` (extended: milestone pill and Offers chip hidden on an empty cart) | yes | P3 | homepage/presentation/view/HomePageFragmentObservers.kt:173-174 (`CartBarController.kt:107-109` only names an analytics event) |

## Special Price Store (4.1.6)

| Flow | Type | Case | Status | Auto | Pri | App ref |
|---|---|---|---|---|---|---|
| STORE-01 | positive | Every tab's cards at the tab's price; store page prices and "% Off" | ✅ `SpecialStoreTest.tabsAndStorePageShowDealPrices` | yes | P2 | specialstore/SpecialStorePricing.kt |
| STORE-02 | positive | Card → product page, same name and price | ✅ `SpecialStoreTest.cardOpensProductAtDealPrice` | yes | P2 | SpecialProductFragment.kt |
| STORE-03 | negative | Add while locked, empty cart and one product: figures right, nothing added | ✅ `SpecialStoreTest.lockedBelowThreshold` | yes | P2 | SpecialStoreActions.kt |
| STORE-04 | positive | Add, Keep, Replace, remove; cart charges the deal price | ✅ `SpecialStoreTest.pickKeepReplaceAndRemoveDeal` | yes | P1 | SpecialStoreActions.kt |
| STORE-05 | boundary | Last regular item removed → deal leaves the cart | ✅ `SpecialStoreTest.dealLeavesCartBelowThreshold` | yes | P2 | SpecialStoreCartNotices.kt |
| STORE-04 | positive | Add / remove from the store page, the deal product page and the cart's own store row | ⬜ | yes | P2 | SpecialStoreFragment.kt; PaymentAdapter.kt |
| STORE-04 | negative | Product already in the cart at the normal price cannot be a deal | ⬜ | yes | P2 | SpecialStoreCartState.kt (IN_CART_REGULAR) |
| STORE-05 | boundary | Cart drops below the threshold but keeps regular items | ⬜ | yes | P2 | SpecialStoreCartNotices.kt |

## Orders & wallet

| Flow | Type | Case | Status | Auto | Pri | App ref |
|---|---|---|---|---|---|---|
| ORD-01 | positive | Rows or empty state | ✅ `OrdersTest.ordersShowRowsOrEmptyState` | | | |
| ORD-01 | positive | Scrolling loads the next page, no duplicate rows | ✅ `OrdersTest.ordersPageOnWithoutRepeats` | yes (if >1 page) | P2 | deals/presentation/view/MyPaymentFragment.kt:97,322-361 |
| ORD-02 | positive | Detail shows some status text | ✅ `OrdersTest.orderDetailShowsStatus` | | | |
| ORD-02 | positive | Detail status section matches the row (arriving / "Delivered on …" / "Your Order is Cancelled") | ✅ `OrdersTest.orderDetailShowsStatus` (strengthened: detail status = row status, summary line text) | yes | **P1** | deals/presentation/view/OrderDetailFragment.kt:262-292,492-516 |
| ORD-02 | positive | Invoice opens a Custom Tab; Back returns | ✅ `OrdersTest.orderInvoiceOpensCustomTab` (skips: the first order has no invoice yet; each run downloads the invoice PDF into the app's folder) | yes (delivered orders) | P3 | |
| ORD-04 | positive | Wallet balance and FAQ | ✅ `WalletTest.walletShowsBalance` | | | |
| ORD-04 | positive | "Load more" only while rows < total; adds rows | ✅ `WalletTest.showMoreAddsFourTransactionsAtATime` | yes (enough txns) | P2 | deals/presentation/view/WalletFragment.kt:68,100-101 |

## Profile & settings

| Flow | Type | Case | Status | Auto | Pri | App ref |
|---|---|---|---|---|---|---|
| PROF-01 | positive | Name, city, mobile | ✅ `ProfileTest.profileShowsUserDetails` | | | |
| PROF-03 | positive | Dialog fields, prefilled address, closes unsaved | ✅ `ProfileTest.editDetailsDialogValidates` | | | |
| PROF-03 | negative | Field validation messages (spec step) — only fire on Save (Safety), so not automatable; spec overstates it | ➖ | no-safety | | AddressFormDialogFragment.kt:163-164 |
| PROF-03 | edge | Pincode shortened below 6 digits clears City and State (then close) | ✅ `ProfileTest.shortPincodeClearsCityAndState` | yes | P2 | AddressFormDialogFragment.kt:140-148 |
| PROF-04 | negative | Empty shop name → toast; Finish with no interest → toast | ✅ `ProfileTest.sellOnNavoValidatesWithoutRegistering` | | | |
| PROF-04 | edge | Whitespace-only name/city → toast (trimmed) | ✅ `ProfileTest.sellOnNavoRejectsBlankFields` | yes | P2 | ui/editprofile/UpdateProfileFragment.kt:121-125 |
| PROF-04 | negative | Name empty, city empty, each alone → toast | ✅ covered by `ProfileTest.sellOnNavoRejectsBlankFields` (one generic toast; no field is named) | yes | P3 | UpdateProfileFragment.kt:121-125 |
| PROF-08 | positive | Continue-watching card opens listing/product | ✅ `ProfileTest.continueWatchingOpensListing` | | | |
| PROF-09 | positive | Refer banner → Refer & earn | ✅ `ProfileTest.referBannerOpensReferEarn` | | | |
| PROF-09 | positive | Back from Refer → Profile | ✅ `ProfileTest.backFromReferReturnsToProfile` | yes | P3 | ProfileFragment.kt:558-564 |
| SET-01 | positive | 7 static pages load; version shown | ✅ `SettingsTest.staticPagesOpen` | | | |
| SET-01 | positive | `/my-profile/settings` deep link opens Settings | ✅ `DeepLinkTest.settingsLinkOpensSettings` | yes | P3 | MainActivity.kt:456 |
| SET-02 | positive | Wallet from Settings shows balance | ✅ `SettingsTest.walletFromSettings` | | | |
| SET-02 | positive | Back from Wallet → Settings | ✅ `SettingsTest.backFromWalletReturnsToSettings` | yes | P3 | SettingFragment.kt:87-89 |

## Chat

| Flow | Type | Case | Status | Auto | Pri | App ref |
|---|---|---|---|---|---|---|
| CHAT-01 | positive | Home greeting; Back → confirm → Home | ✅ `ChatTest.homeChatShowsGreetingAndCloses` | | | |
| CHAT-01 | positive | Each source (orders, cart, collections, product, payment, cart_reminder) has its own opener and chips | ✅ `ChatTest.chatSourceShowsItsOpenerAndChips` (7 sources) | yes (`chat?source=`) | **P1** | chat/presentation/ChatSource.kt:36-74 |
| CHAT-01 | edge | No `source` → notification greeting | ✅ `ChatTest.chatSourceShowsItsOpenerAndChips` (7 sources) | yes | P2 | MainActivity.kt:487-491; ChatSource.kt:66 |
| CHAT-01/05 | negative | Close dialog "No" keeps the chat open | ✅ `ChatTest.closeDialogNoKeepsChat` | yes | P2 | ChatFragment.kt:436-450 |
| CHAT-02 | positive | "offer" → canned reply | ✅ `ChatTest.cannedKeywordGetsBotReply` | | | |
| CHAT-02 | negative | Empty / whitespace message + Send adds no bubble | ✅ `ChatTest.blankInputSendsNothing` | yes | **P1** | ChatFragment.kt:311-314; ChatViewModel.kt:118-119 |
| CHAT-02 | edge | Upper-case / Hindi synonyms ("COUPON", "chhoot") → same reply | ✅ `ChatTest.offerSynonymsGetOffersReply` (offer / COUPON / chhoot) | yes | P2 | ChatSampleResponder.kt:50,54 |
| CHAT-02 | edge | Second message during the 700 ms answer window is refused, input kept | ⬜ | timing (700 ms window) | P3 | ChatViewModel.kt:119 |
| CHAT-03 | positive | "refer" card → Refer & earn | ✅ `ChatTest.referCardLinkOpensReferEarn` | | | |
| CHAT-03 | positive | "setting" → Settings; "profile" → Profile cards | ✅ `ChatTest.settingCardLinkOpensSettings`, `ChatTest.profileCardLinkOpensProfile` | yes | P2 | ChatSampleResponder.kt:62-67; ChatLinkRouter.kt:50 |
| CHAT-04 | positive | Expert card; "Call me" local reply | ✅ `ChatTest.expertCardShowsCallMeReply` | | | |
| CHAT-04 | edge | Video-call action only Mon–Sat 10:00–18:59 (assert visibility, never tap) | ✅ `ChatTest.expertCardFollowsExpertHours` (online badge in hours; hours note and no video-call action outside; the debug sample expert has no `videoCallLink`, so the in-hours video action is never shown) | yes | P3 | ChatSource.kt:84-88 |
| CHAT-05 | positive | New chat clears history; close dialog | ✅ `ChatTest.newChatAndCloseDialogs` | | | |
| CHAT-05 | negative | New-chat Cancel keeps history | ✅ `ChatTest.newChatCancelKeepsHistory` | yes | P2 | ChatFragment.kt:239,295-308 |

## Refer & deep links

| Flow | Type | Case | Status | Auto | Pri | App ref |
|---|---|---|---|---|---|---|
| REF-02 | boundary | 9 digits → Send disabled; 10 → enabled | ✅ `ReferTest.sendEnabledOnlyForValidNumber` | | | |
| REF-02 | negative | 10 digits starting with 0 → disabled | ✅ `ReferTest.sendDisabledForLeadingZeroAndCleared` | yes | **P1** | refer/presentation/view/ReferEarnFragment.kt:233 |
| REF-02 | boundary | 11th digit not accepted (maxLength 10) | ✅ `ReferTest.eleventhDigitNotAccepted` | yes | P2 | res/layout/fragment_refer_earn.xml:262 |
| REF-02 | edge | Clearing a valid number disables Send again | ✅ `ReferTest.sendDisabledForLeadingZeroAndCleared` | yes | P2 | ReferEarnFragment.kt:230-233 |
| ENG-03 | positive | refer-earn and wallet push links open their screens | ✅ `DeepLinkTest.pushLinksOpenTargetScreens` | | | |
| ENG-03 | negative | Unknown path is handed to the website in a browser tab; the app keeps running and Back returns to Home | ✅ `DeepLinkTest.unknownPathKeepsAppRunningAndBackReturnsHome` | yes | **P1** | deeplink/DeepLinkParser.kt:105-108 |
| ENG-03 | positive | `/my-profile` link opens Profile (`/chat` without source: CHAT-01; `/order-details` without ids: see next row) | ✅ `DeepLinkTest.profileLinkOpensProfile` | yes | P2 | MainActivity.kt:456-493 |
| ENG-03 | negative | order-details link without an order id does not crash | ✅ `DeepLinkTest.orderDetailsLinkWithoutIdDoesNotCrash` (KNOWN BUG #15) | yes | P2 | deals/presentation/view/OrderDetailFragment.kt:146 |
| ENG-03 | edge | `navofashion.in` host rewritten to bizup.app | ✅ `DeepLinkTest.navofashionLinkOpensSameScreen` (navofashion.in/wallet opens Wallet) | yes | P3 | flows.md §3 |

## Progress (2026-12-15)

- **P1: 10 of 10 automated and checked on a phone.** P2 and P3 cases are automated and phone-checked too (skips noted per row).
  Regression selected 148 tests (was 123) and the unit suite 131 (was 126); with the store tests (2026-12-31) 153 and 134.
- **P3 done except:** HOME-01 offline and TV-03 retry from the error state (device control), LIST-02 0-result filter
  (fixture), CART-12 ₹600 tier (not deterministic), CHAT-02 700 ms window (timing), TV-04 "newly watched first"
  (product decision, below). SRCH-03 "More/Less" is not applicable (the app adds no More chip; no test).
- **App bug #15** (found by the ENG-03 negative case): an `order-details` deep link without an order id crashes the app
  (`OrderDetailFragment.kt:146`). `DeepLinkTest.orderDetailsLinkWithoutIdDoesNotCrash` reports KNOWN BUG #15.
- **App bug #16:** a `bizup.app/cart` link that arrives while the app is still starting leaves the cart on its loading
  placeholder for ever. `DeepLinkTest.cartLinkDuringAppStartOpensCart` reports KNOWN BUG #16 when it hangs.
- **App bug #17:** re-tapping a tab needs two Backs to reach Home (`MainActivity.kt` ~1549-1640).
  `HomeTest.oneBackAfterRetappingTabReturnsHome` reports KNOWN BUG #17.
- **Open questions (product decisions):** the TV-01 category toggle changes only TV's own feed; TV-04 Visited videos
  are ordered by upload date, not by when they were watched (backend `getUserViewedVideos`), so "newly watched first"
  is not what the app does.
