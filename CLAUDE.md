# Navo Buyer App — Android UI Automation

Project memory and index for Claude. Loaded every session, so keep it **accurate and short**: facts that are hard to
re-derive go here; details that live in a file get a pointer, not a copy.
Last updated: **2026-12-31** (see [Status log](#status-log) at the bottom).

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
Unit suite is the quick verification gate (`mvn -q test -Dsuite=unit`, ~1 min). Never compile (`mvn`) while a device
run is in progress: both use `target/`, and recompiling swaps classes under the running tests.

## Index — where things live

```
src/main/java/com/navo/qa/
  config/     Config (layered: -D > NAVO_* env > config.local.properties > config.properties), Platform
  driver/     DriverManager (ThreadLocal; restartIfDead before each test), DriverFactory (caps),
              AppiumServer (auto start/stop, restartIfStopped), SessionHealth (liveness probe)
  core/       BaseScreen (waits/taps/scroll/swipe helpers; waitForAnyUntil for deadline loops),
              AppControl (restart, launch, openDeepLink, clearData), Waits (wait.scale multiplier, deadline())
              Pure logic with unit tests: Bill, BillMath, DealPricing, FilterMatch, Milestones, Ordering, Pixels
  screens/    One class per screen — the ONLY place locators live (38 classes)
  flows/      LoginFlow (startFresh, freshLogin, ensureLoggedIn), CartFlow (openAddableProduct, homeWithCartItem,
              cartWithItems, trimCart, emptyCart, oneItemCartWorth)
  seed/       StagingApi — staging-only test-data seeding (host allow-list refuses prod; key `seed.internal.key`)
  reporting/  TestListener (also logs failed set-up methods), FailureEvidence (page source + logcat into
              reports/screenshots on failure; logcat via `adb logcat -T <test start>`, filtered to the app's processes
              + W/E from others, Appium buffer as fallback), ScreenRecorder (video of each test body, kept only
              for failed/retried tests as `_video.mp4`), KnownBug (app-bug-explained checks), ExtentManager,
              RetryAnalyzer (retry.max), RunSummary (outcomes + KNOWN_BUG, setupFailures, passedOnRetry), EmailReporter
src/main/resources/  config.properties (defaults, no secrets), log4j2.xml
src/test/java/com/navo/qa/
  tests/BaseTest.java       server/driver lifecycle (one session per suite when driver.reuse), restartIfDead + app
                            restart before each method
  tests/<area>/*Test.java   auth, cart(Cart, CartMath, Milestone), chat, collections, deeplink, home,
                            listing(Sort, Filter), orders, product, profile, refer, search, seller, settings, smoke, specialstore, tv, wallet
  unit/                     framework self-tests (BillMath, Config, KnownBug, LocatorRule, RunSummary, Waits, ...)
  fixtures/                 deliberately failing samples run by unit tests via nested TestNG; in no suite XML
testng/     smoke.xml, regression.xml (both exclude group `quarantine`), unit.xml
docs/flows.md   THE flow catalogue (1.4k lines) — grep it, don't read it whole
docs/test-cases.md  positive/negative/edge/boundary matrix per automated flow (audit 2026-12-14/15)
docs/automation-report.html  offline metrics report; rebuild with `python tools/report/build_report.py` after
                    a run or a docs/tests change. Run history, latest results, retries and timings come from the
                    git-ignored `logs/`: build on the test PC, copy the HTML to the mirror. Logs of runs made in a
                    worktree are lost with it; fixed-later failures go in the script's RECHECKED list
Jenkinsfile     CI for this repo: unit suite on node android-phone (job not yet created in Jenkins)
reports/screenshots/  failure PNG + `<test>_<time>_source.xml` + `_logcat.txt` (Jenkins.qa archives this folder)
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
- The in-app rating sheet ("Aapko Navo App Kaisa Laga") can cover any screen and hides everything under it from
  UiAutomator: add `SystemDialogs.RATING_NOT_NOW` to waits that can run 20+ s after launch; never tap its stars.
- A test that logs out, crashes the app or opens an unrouted link must leave the app usable: finish the login,
  `AppControl.terminate()` after a crash. `AppControl.launch` closes a leftover Chrome Custom Tab (it survives relaunch).
- `HomeScreen.isLoaded` also requires the cart gone (`CartScreen.CART_ONLY`): the cart's list shares Home's `rvHome` id.
- Special Price Store: `uiautomator dump` fails on the store page (its text strip never goes idle); Appium reads it. The
  cart's deal line shows "₹99/pc". The cart redraws right after opening: read rows inside a `waitFor().until`.
- Check whose account the phone is on before cart tests: `ensureLoggedIn` accepts any logged-in account. On 2026-12-31 it
  was someone else's; the user agreed to a fresh login. Never write to an account that is not `test.phone`.
- Open the app by hand with `am start -n com.sot.bizup.debug/com.bizup.deeplink.DeeplinkActivity` (`monkey` opens LeakCanary).
- Git Bash rewrites `/sdcard/...` in adb arguments: set `MSYS_NO_PATHCONV=1` for adb shell commands with device paths.
- Waits: pass plain `Duration`s to BaseScreen helpers — `wait.scale` scales them. Loops waiting on a deadline use
  `Waits.deadline(d)` + `waitForAnyUntil(deadline, …)` (never `waitForAny(remaining)`: that would scale twice).
- Known app bugs: wrap only the check the bug breaks, `KnownBug.check(bug#, summary, explained, () -> assert…)`, with
  `explained` true only when the failure looks exactly like the bug. The test continues; it ends KNOWN_BUG (a skip)
  if nothing else failed, FAILED otherwise. `LocatorRuleTest` fails the unit suite on locators in tests/ or flows/.

## Test environment facts

- Secrets/test data: `config.local.properties` (git-ignored) or env `NAVO_*`. Required: `test.phone`
  (`NAVO_TEST_PHONE`). Optional: `test.occasion.slug` (COLL-03), `test.seller.id` (SELL-01..03),
  `email.username/password`, `seed.internal.key` (`NAVO_SEED_INTERNAL_KEY`, staging INTERNAL_OPS_KEY). Never commit values. Tuning keys: `wait.scale` (1.0), `driver.reuse` (true),
  `test.cart.max.items` (3), `retry.max` (1),
  `recording.enabled` (true), `recording.max.seconds` (600; without ffmpeg on the PATH a test longer than 180 s keeps
  only its last 180 s chunk), `appium.read.timeout.seconds` (300), `appium.server.start.timeout.seconds` (90).
- **Long device runs: keep the laptop lid open, the charger in and the Claude app running** (a background run dies with
  the session). Closing the lid puts Windows in Modern Standby
  mid-run and looks like a lost phone (two runs froze on 2026-12-14/15; check System log event 506 "Reason: Lid").
- Use an **india-zone** test account (other zones hide Collection/TV tabs and Home search).
- Cart tests add items to the account's real cart and need a saved delivery address; CartTest/CartMathTest first
  trim it to `test.cart.max.items`. Login tests `clearApp` the device.
- No deterministic seller-page entry in the UI (only server SELLER_PAGE banners); `/seller/<id>` deep link is parsed
  but not routed (bug #3), so SELL-01..03 report KNOWN BUG #3 until the app routes it.
- Backend: debug APKs pick the API host at build time (`-PapiEnv=api|sapi`; Jenkinsfile.qa `API_ENV`). The phone's
  APK on 2026-12-14 used **staging `sapi.navofashion.in`**. Backend source: `D:\Navo\workspace\backend-api`
  (secondary API: `D:\Navo\workspace\worms`). Debug login = `POST /api/auth/login` with phone + any token, no OTP.
- "Update Required" screen = backend wants a newer build → install a current debug APK (keep APKs in `apps/`).
- Device: Galaxy A20 (SM-A205F, Android 11, udid RZ8M523CM6J) for the 2026-12-14/15 runs; a Samsung on Android 15 earlier.
- Leftover Appium helper apps from another PC → `adb uninstall io.appium.uiautomator2.server[.test]`.

## CI (Jenkins)

`D:\Navo\workspace\android\Jenkinsfile.qa` (app repo) builds the APK, then on node label `android-phone` (this PC,
`AUTOMATION_DIR` default `D:\SK\my_workspace\android_automation`): uninstalls + installs the APK, then
`mvn -B test -Dsuite=$TEST_SUITE -Ddevice.udid=<udid>`. Param `TEST_SUITE` = smoke | regression | none.
Exit 2 = test-PC setup problem (no phone, locked screen, no SDK, `NAVO_TEST_PHONE` unset). Failures mark the build
UNSTABLE; results archived under `test-results/`. So **this checkout is what CI runs** — keep the branch Jenkins
uses green. Before pushing Jenkinsfile changes, compile-check the Groovy (see user memory).
The Jenkins MCP connector returns 401 Unauthorized (2026-12-14): jobs can't be inspected or created from Claude.

## Branches

`new_version` = active rebuild for app 4.1.x (current work). `main` / `old_version` / `dev` = old 2.16/3.0 framework;
`new_version` has not been merged to `main`.

## Working agreements (from the user)

- **Ask before every commit** (user, 2026-12-14; replaces the earlier auto-commit agreement). Verify first (unit
  suite green, device run when the change touches device behaviour), then ask; one commit per task on `new_version`.
  Never push unless asked.
- Keep this file as the project's history and context: update it in the same commit as the change.
- **Two mirrored repos, same project:** `D:\SK\my_workspace\android_automation` (origin
  `shubhamkr83/android_automation`) and `D:\Navo\workspace\buyer_app_appium` (origin `Bizup-world/buyer_app_appium`).
  Histories are unrelated; `new_version` holds identical files in both (synced 2026-12-14, buyer 0ba9edb = 6b5a1a8).
  Every edit is made in both side by side, without asking (user, 2026-12-14): edit here, then
  `git diff | git -C D:/Navo/workspace/buyer_app_appium apply` (add `git add -N` for new files first) and check
  `git diff HEAD` matches in both. Commits still need approval; when approved, commit both with the same message and
  check the HEAD tree hashes match. Push only when asked; a push request covers both unless the user names one.

## Current status (snapshot 2026-12-31)

- Catalogue: 84 flows. Automated 59 (STORE-01..05 added 2026-12-31); Implemented-but-skipping/blocked 10 (incl. SELL-01..03: in regression via deep
  link, skip until `test.seller.id`, KNOWN BUG #3); Needs fixture 9; Quarantined 1 (COLL-03 needs slug);
  Manual only 2; removed/N.A./covered 3.
- Case audit (docs/test-cases.md): P1, P2 and P3 automated (P3 phone-checked 2026-12-15) except: TV category toggle and
  TV-04 watched-video order (product decisions), offline/error-retry (device control), 0-result filter (fixture),
  ₹50k tier, 700 ms chat window. Regression selects 153 tests, unit 134.
- Last runs: full regression 2026-12-15 22:25 on d5b1088, 148 tests in 2 h 41 m: 119 passed, 9 KNOWN_BUG, 15 skipped,
  5 failed + 1 setup failure. Re-checked 2026-12-16: filter ×4 (staging timed out ~23:47–00:12) and login setup pass;
  milestone build-up fixed (raised quantity to max, skipping tiers) and passes. Its removal step once timed out
  ("Cart item not removed", no evidence: `-Dtest=` run) — watch it. Smoke 16/16 on 2026-12-14 13:38 (1f29aed).
- Known **app bugs** (reported KNOWN_BUG, not FAILED): #10 language switch after English cold start (PROF-02);
  #11/#12 View Parcel & milestone pill use discounted total (CART-13/14); #13 price sort by MRP (LIST-01 price);
  #14 price filter by MRP (LIST-02 price); #15 `/order-details` link without an id crashes the app (ENG-03); #16 cart link arriving during app start never loads
  (CART-01; timing-dependent); #17 re-tapped tab needs two Backs (NAV-01). #13/#14 are data-dependent and can pass on some days.
- CART-05 seeds its coupon on staging; skips until `NAVO_SEED_INTERNAL_KEY` is set (device-checked: skips cleanly).
- Blocked on fixtures: account without address (CART-04), order confirmation
  (CART-07), banner (HOME-05), visual search (SRCH-05), offers sheet (CART-02), exchange (ORD-03), ratings (ENG-01/02).
- Open housekeeping: email report never sends (`email.password` unset).
- Open questions: TV's category toggle changes only TV's feed, not Home's saved choice; watched videos are listed by
  upload date, not watch time (TV-04). Intended, or bugs?
- Skipping on this account/build: low-order sheet (CART-06 ×2), TV filter icon (TV-01 filters), order invoice (ORD-02,
  newest order has none; each run downloads the PDF to the app folder).

## Framework improvement plan (2026-12-14 review) — state per item

1. Setup failures visible — done (87611cd).
2. Dead-session recovery (`restartIfDead`, window-size probe; stops a hung Appium server before restarting) — done.
3. Failure evidence: page source + logcat since test start beside screenshots — done; seen working on device.
4. `wait.scale` multiplies every explicit wait — done (unit-tested; no device run with scale ≠ 1 yet).
5. `KnownBug` for app bugs #10–#14 — done; deferred (test continues), conditions exact (MRP order, MRP-only range
   hits, bar = cart's discounted total, Hindi saved but text English). Not yet seen on a device regression run.
6. Passed-on-retry tracking (per data-provider case) — done.
7. One Appium session per suite — done: class gaps 13–23 s → 8–10 s (~1 min/smoke).
8. Cart trim once per regression run — done. Backend seeding started on staging (CART-05 coupon; see below).
9. Seller tests back in regression via `/seller/<id>` + KNOWN BUG #3 — done; skip until `test.seller.id` is set.
10. `Jenkinsfile` (unit suite) — done, Groovy-checked; the Jenkins job must be created by the user (MCP 401).
11. `LocatorRuleTest` — done.
Open: second device / BrowserStack nightly; email password; merge `new_version` → `main`.
Screen recording on failure — done 2026-12-14 (device-checked: pass discards, failure keeps a playable mp4).
TV-01 swipe (2026-12-14): failed once under the rating sheet, once with the swipe hint showing (hint is a
non-clickable Lottie `swipeUp`, shown after a fresh install). `TvScreen` now dismisses the rating sheet and retries
the swipe 3×. Verified 2026-12-14: fresh login + TV-01 passed on the phone.
Item 8 seeding: user chose **staging** (2026-12-14). `seed/StagingApi` + `CartFlow.cartWithCoupon` grant a ₹50 1-day
SERVICE coupon via `/v1/internal-ops/series-coupons/grant` (user id from the phone-only `/api/auth/login`). Still needs:
the staging INTERNAL_OPS_KEY as `NAVO_SEED_INTERNAL_KEY` (never read it from backend `.env`/`creds/`), a run with it,
banners (`/v1/admin/banner`, admin login) for HOME-05, a second test number for CART-04.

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

- 2026-12-31 — App 4.1.6 vs catalogue: Special Price Store added, STORE-01..05 written and green on the phone (unit
  134/134). Unmerged 4.1.7 (`compose/phase0`) moves screens to Compose: 37 of our 226 ids leave the layouts, incl. the
  language picker, and the Compose tags are not exposed (`testTagsAsResourceId` missing); developers to be asked.
- 2026-12-16 — First full regression with P1–P3 (148 tests, 2 h 41 m); milestone build-up raises one quantity
  option per step (max 20 steps); report: RECHECKED list for re-runs without kept results.
- 2026-12-15 — HTML report `docs/automation-report.html` + generator `tools/report/`; SELL-01..03 marked Implemented
  (they always skip), so 54 of 79 flows count as automated.
- 2026-12-15 — P3 cases: 25 new tests phone-checked; app bugs #16 (cart link during start) and #17 (double Back) found.
  Fixed: Home "loaded" check passed inside the cart; rating sheet over Home; recycled feed cards. Dropped More/Less (N/A).
- 2026-12-15 — P1+P2 case-audit tests (36 new methods) device-checked; app bug #15 found. Fixed: Appium call and
  server-start timeouts, leftover Custom Tab, rating sheet over web pages/empty cart, first-row order status lookup,
  bucket chip judged by reload instead of different names, pill "FREE DELIVERY", delivery-hint rows in both bills.
- 2026-12-14 — Staging cart outage (`column s.phone does not exist`, HTTP 500) lasted ~14:45–16:14; fixed by backend.
- 2026-12-14 — Screen recording on failure (`ScreenRecorder`) and logcat evidence fixed (adb from test start, app pids
  incl. restarted ones, Appium lines dropped); unit 118/118; both device-checked. Regression stopped: staging cart API
  500 `column s.phone does not exist`.
- 2026-12-14 — User: no auto-commit; ask before every commit.
- 2026-12-14 — README status note and KNOWN BUG/seller rows brought up to date; 72 MB of root `*.log` run files deleted.
- 2026-12-14 — `buyer_app_appium` (Bizup-world) synced to this repo's `new_version` (one sync commit 0ba9edb,
  its old history kept); unit 111/111 there. Every later commit is mirrored there.
- 2026-12-14 — Staging seeding: `StagingApi` (prod refused, unit-tested incl. negative gate) seeds CART-05's coupon;
  unit 111/111; CART-05 skips cleanly on the phone without the key.
- 2026-12-14 — TV-01 swipe fix (rating sheet dismissed, swipe retried 3×); fresh login + TV-01 green on the phone.
- 2026-12-14 — Smoke 16/16 at the committed state (9 m 52 s vs ~10.5 m). Found: backend `UserService.login` has the
  Firebase token check commented out, so prod login needs only a phone number — reported to the user as a security
  issue (backend fix needs a test-only login path for these tests).
- 2026-12-14 — Items 2–11 of the improvement plan done (see plan). Review found KnownBug stopped tests early,
  too-broad bug conditions, orphaned hung Appium server, adb-only probe, unbounded trim — all fixed; unit 105/105.
  Cart trim moved to regression-only (it cost ~45 s in smoke). User asked: commit per task, keep this file as history.
- 2026-12-14 — Dead-session recovery (`BaseTest.resetApp` → `DriverManager.restartIfDead`) and failure evidence
  (`FailureEvidence`: `<test>_<time>_source.xml` + `_logcat.txt` beside screenshots, linked in report). Unit 91/91.
- 2026-12-14 — Setup failures made visible: `TestListener` implements `IConfigurationListener` (ERROR log + Extent
  entry), `DriverManager` records why `start()` failed and names it in "No driver" errors, `RunSummary.setupFailures()`
  feeds the suite-finished log line and email ("setup failed"). Unit suite 84/84.
- 2026-12-14 — CLAUDE.md created from repo survey (54/79 flows automated, smoke green, bugs #10–#14 open).
- 2026-12-10 — Campaign popup ("Navo Live") added to `SystemDialogs.BLOCKERS` after a Jenkins smoke failure.
- 2026-12-04 — LIST-01/02/03 sort & filter tests; app bugs #13/#14 found.
- 2026-12-03 — Cart math + milestone tests (CART-09..14); bugs #11/#12.
- 2026-12-02 — P1/P2/P3 batches added; seller tests quarantined; HOME-06 removed (stories gone from app).
- 2026-11-29 — Framework rebuilt for new app; flow catalogue `docs/flows.md` created from app source.
