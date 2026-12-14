# Navo Buyer App — Android UI Automation

Project memory and index for Claude. Loaded every session, so keep it **accurate and short**: facts that are hard to
re-derive go here; details that live in a file get a pointer, not a copy.
Last updated: **2026-12-14** (see [Status log](#status-log) at the bottom).

## What this is

End-to-end UI tests for the Navo (formerly Bizup) **buyer** Android app, debug build `com.sot.bizup.debug`.
Appium 2 (UiAutomator2 driver 4.x) + TestNG + Java 17 + Maven. Runs on a local USB phone or BrowserStack App
Automate. Output: Extent HTML report, log4j2 logs, optional email summary.

- Maven artifact `buyer-app-automation`, package root `com.navo.qa`. ~110 tracked files, ~9.9k Java LOC.
- App source under test: `D:\Navo\workspace\android` (Kotlin, package `com.bizup`; has its own CLAUDE.md).
  Locators are Android resource-ids from that repo's XML `android:id`.
- Debug build quirks: **login skips OTP** (phone → Home); LeakCanary adds a second launcher, so `app.activity`
  must stay `com.bizup.deeplink.DeeplinkActivity`; chat bot answers keywords locally.

## Commands

```bash
mvn test                                   # smoke suite (default), local device, starts Appium itself
mvn test -Dsuite=regression                # full regression
mvn test -Dsuite=unit                      # framework self-tests, no device — run after any core/ change
mvn test -Dsuite=regression -Dtestng.mode.dryrun=true   # list selected tests without a device
mvn test -Dtest=CartMathTest#cartBillAddsUp   # one test; bypasses testng/*.xml, so no TestListener/Extent report
mvn test -Ddevice.udid=<udid>              # pick a device when several are connected
mvn test -P browserstack                   # BrowserStack (needs BROWSERSTACK_USERNAME/ACCESS_KEY + bs:// id in browserstack.yml)
```

A full regression run on a phone takes a long time: run it in the background, and prefer `-Dtest=` while iterating.
Unit suite is the quick verification gate (`mvn -q test -Dsuite=unit`).

## Index — where things live

```
src/main/java/com/navo/qa/
  config/     Config (layered: -D > NAVO_* env > config.local.properties > config.properties), Platform
  driver/     DriverManager (ThreadLocal), DriverFactory (caps), AppiumServer (auto start/stop)
  core/       BaseScreen (waits/taps/scroll/swipe helpers), AppControl (restart, launch, openDeepLink, clearData)
              Pure logic with unit tests: Bill, BillMath, FilterMatch, Milestones, Ordering, Pixels
  screens/    One class per screen — the ONLY place locators live (33 classes)
  flows/      LoginFlow (startFresh, freshLogin, ensureLoggedIn), CartFlow (openAddableProduct, homeWithCartItem, cartWithItems)
  reporting/  TestListener (also logs failed set-up methods), ExtentManager, RetryAnalyzer (retry.max), RunSummary, EmailReporter
src/main/resources/  config.properties (defaults, no secrets), log4j2.xml
src/test/java/com/navo/qa/
  tests/BaseTest.java       server/driver lifecycle, app restart before each method
  tests/<area>/*Test.java   auth, cart(Cart, CartMath, Milestone), chat, collections, deeplink, home,
                            listing(Sort, Filter), orders, product, profile, refer, search, seller, settings, smoke, tv, wallet
  unit/                     15 framework self-tests (BillMath, CampaignPopup, Config, FilterMatch, Ordering, ...)
testng/     smoke.xml, regression.xml (both exclude group `quarantine`), unit.xml
docs/flows.md   THE flow catalogue (1.4k lines) — grep it, don't read it whole
```

Largest files (slice, don't read whole): `screens/ProductListingScreen.java` (636), `screens/CartScreen.java` (598),
`screens/HomeScreen.java` (412), `docs/flows.md` (1439), `README.md` (coverage table + setup).

Key screens: `AppEntry` (decides Home vs language picker), `SystemDialogs` (`BLOCKERS[]`: permission, update,
rating "Not Now", campaign popup dismiss), `CartInterruptions` (ad video, pre-enquiry, low-order sheet),
`BottomNav`, `CartBar`, `HomeScreen.waitFeedLoaded` (restarts app once if shimmer never ends).

### docs/flows.md map
- §1 Coverage table (line ~18): ID · flow · priority · suite · status. Status vocabulary: `Automated`, `Implemented`
  (exists but skips/blocked), `Partial`, `Planned`, `Needs fixture`, `Quarantined`, `Manual only`.
- §2 Global rules (~106): account gates (zone, onedaydelivery, repeat buyer, notSeller+RC), interruptions table,
  **Safety list**, debug-build behaviour.
- §3 Deep-link jump table (~151). §4 per-flow specs (~178): steps, last safe step, locators, source refs.
- "App bugs and risks" (~1406): numbered app bugs #1–#14.

## Rules (from README + history — follow them)

- Locators only in `screens/`, as `By` fields via `id("resourceName")`; text/XPath only when no id exists.
- Screens extend `BaseScreen` directly, never each other. A navigating action returns the next screen object.
- Tests hold no locators: call flows/screens, assert outcomes.
- No `Thread.sleep`, no catch-and-log: wait for a condition, let failures throw.
- One codebase for all app versions: differences via config or TestNG groups, never copied folders.
- Flaky test → group `quarantine` and fix it within a week. Groups: `smoke`, `regression`, `quarantine`.
- New test → also update the README coverage table and the flow's status line in `docs/flows.md` (both §1 table and §4).
- UiAutomator idle wait is **disabled** on purpose: listing countdown timers never let the UI go idle.
- Tap feed cards only in the 20–70% height band (floating live button bottom-right).
- **Safety — never automate:** Pay / Confirm Order (`mbPay` on payment details, Orders `btn_pay`), rating stars,
  exchange/claim submit, refer `refer_btn_send`, address `btnSaveContinue`, seller registration `btnFinish`,
  WhatsApp sends, calls/video calls, photo uploads, picking a share target, order-confirmation "try again",
  pre-enquiry `mbPositive`. Tests stop at the flow's *last safe step*. Low-order sheet "Pay ₹X" is safe once.
- Price assertions use the **shown price** (`mtPrice`), not MRP; cart totals use the MRP Total (product decision).

## Test environment facts

- Secrets/test data: `config.local.properties` (git-ignored) or env `NAVO_*`. Required: `test.phone`
  (`NAVO_TEST_PHONE`). Optional: `test.occasion.slug` (COLL-03), `email.username/password`. Never commit values.
- Use an **india-zone** test account (other zones hide Collection/TV tabs and Home search).
- Cart tests add items to the account's real cart and need a saved delivery address. Login tests `clearApp` the device.
- "Update Required" screen = backend wants a newer build → install a current debug APK (keep APKs in `apps/`).
- Device history: Samsung Android 15 and Galaxy A20 used for device runs.
- Leftover Appium helper apps from another PC → `adb uninstall io.appium.uiautomator2.server[.test]`.

## CI (Jenkins)

`D:\Navo\workspace\android\Jenkinsfile.qa` (app repo) builds the APK, then on node label `android-phone` (this PC,
`AUTOMATION_DIR` default `D:\SK\my_workspace\android_automation`): uninstalls + installs the APK, then
`mvn -B test -Dsuite=$TEST_SUITE -Ddevice.udid=<udid>`. Param `TEST_SUITE` = smoke | regression | none.
Exit 2 = test-PC setup problem (no phone, locked screen, no SDK, `NAVO_TEST_PHONE` unset). Failures mark the build
UNSTABLE; results archived under `test-results/`. So **this checkout is what CI runs** — keep the branch Jenkins
uses green. Before pushing Jenkinsfile changes, compile-check the Groovy (see user memory).

## Branches

`new_version` = active rebuild for app 4.1.x (current work). `main` / `old_version` / `dev` = old 2.16/3.0 framework;
`new_version` has not been merged to `main`. Commit/push only when asked.

## Current status (snapshot 2026-12-14)

- Catalogue: 79 flows. Automated 54 (P1 32 · P2 16 · P3 6); Implemented-but-skipping/blocked 7; Needs fixture 9;
  Quarantined 4 (SELL-01..03 no seller entry point, COLL-03 needs slug); Manual only 2; removed/N.A./covered 3.
- Last runs: smoke 16/16 (2026-12-10 12:59, after campaign-popup fix); unit 84/84 (2026-12-14).
  No complete full-regression summary in kept logs.
- Known failing on **app bugs** (not test bugs): #10 language switch after English cold start (PROF-02);
  #11/#12 View Parcel & milestone pill use discounted total (CART-13/14); #13 price sort by MRP (LIST-01 price);
  #14 price filter by MRP (LIST-02 price). #13/#14 are data-dependent and can pass on some days.
- Blocked on fixtures: coupon on test account (CART-05), account without address (CART-04), order confirmation
  (CART-07), banner (HOME-05), visual search (SRCH-05), offers sheet (CART-02), exchange (ORD-03), ratings (ENG-01/02).
- Open housekeeping: email report never sends (`email.password` unset); README top "Status" note is stale;
  ~75 MB of ad-hoc `*.log` files in repo root (git-ignored).

## Known framework gaps (from 2026-12-14 review — remove a line when fixed)

- No session recovery: a dead UiAutomator2 session fails the rest of the class.
- Failure evidence is a screenshot only: no logcat, page source or screen recording.
- ~150 hard-coded `Duration.ofSeconds(n)` in screens bypass `wait.explicit.seconds` (no scaling for slow devices/BrowserStack).
- Known app-bug failures (#10–#14) are plain FAILs: regression can never be green; no `knownBug` group/annotation.
- Test data is a single shared real account mutated by tests (cart, coupons); no API/backend seeding → 9 flows stuck on fixtures.
- Unit suite isn't run by any CI; README "locators only in screens" rule is unenforced (currently clean: 0 `By` in tests).

## Keeping this file current

Update this file in the same turn as the change, whenever any of these happen:
- a test/flow is added, removed, quarantined or changes status → update counts in *Current status*;
- a device/CI run finishes → update *Last runs*;
- a new app bug is found → add one line under *Current status* (full write-up goes in `docs/flows.md`);
- a new rule, gotcha, config key, screen helper or package appears → add it to *Rules* / *Index*;
- branch strategy or CI wiring changes.
Then bump *Last updated* and add a one-line entry to the status log. Prune stale lines instead of appending
contradictions; keep the file under ~200 lines.

## Status log

- 2026-12-14 — Setup failures made visible: `TestListener` implements `IConfigurationListener` (ERROR log + Extent
  entry), `DriverManager` records why `start()` failed and names it in "No driver" errors, `RunSummary.setupFailures()`
  feeds the suite-finished log line and email ("setup failed"). Unit suite 84/84.
- 2026-12-14 — CLAUDE.md created from repo survey (54/79 flows automated, smoke green, bugs #10–#14 open).
- 2026-12-10 — Campaign popup ("Navo Live") added to `SystemDialogs.BLOCKERS` after a Jenkins smoke failure.
- 2026-12-04 — LIST-01/02/03 sort & filter tests; app bugs #13/#14 found.
- 2026-12-03 — Cart math + milestone tests (CART-09..14); bugs #11/#12.
- 2026-12-02 — P1/P2/P3 batches added; seller tests quarantined; HOME-06 removed (stories gone from app).
- 2026-11-29 — Framework rebuilt for new app; flow catalogue `docs/flows.md` created from app source.
