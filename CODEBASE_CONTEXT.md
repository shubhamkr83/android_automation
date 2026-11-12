# Android Automation Framework: Codebase Context

> Snapshot of `android_automation` on branch `dev` at commit `eaa86b0 2025-11-23`. Contains **45 files**: an explanation of how the project works (Part 1), the file tree (Part 2) and the full source of every file, verbatim (Part 3). Generated reports, logs, binaries and vendored tools are excluded. Credentials (passwords, access keys, tokens, webhook URLs) are replaced with `<REDACTED>`.

**How to use this file:** read Part 1 for the big picture, then jump to any file in Part 3. If you are an AI assistant answering questions about this project, treat Part 3 as the source of truth and Part 1 as a guide; cite file paths in answers.

## Contents

- [Part 1: How it works](#part-1-how-it-works)
- [Part 2: File tree](#part-2-file-tree)
- [Part 3: Source files](#part-3-source-files)

## Part 1: How it works

### 1. Overview

**Purpose.** End-to-end Android UI automation for the **Bizup Buyer App** (B2B video-shopping app, package `com.sot.bizup.debug`). It drives login, home/video-feed filters, search, seller pages, catalog add-to-cart, cart/order tab, seller chat/enquiry and profile, with separate test packages for three app builds: **143 (2.16.4)**, **148 (3.0.1)**, **151 (3.0.4)**.

**Tech stack** (`pom.xml`, groupId `Bizup`, artifactId `BuyerApp`, Java source/target 1.8):

| Library | Version |
|---|---|
| io.appium:java-client | 10.0.0 |
| org.testng:testng | 7.11.0 |
| com.aventstack:extentreports | 5.1.2 |
| com.browserstack:browserstack-java-sdk | 1.39.1 |
| commons-io | 2.18.0 |
| jackson-databind / jackson-dataformat-yaml | 2.18.2 |
| org.json:json | 20210307 |
| com.sun.mail:javax.mail | 1.6.2 |
| log4j-core / log4j-api | 2.24.3 |
| maven-surefire-plugin | 3.5.2 |
| maven-dependency-plugin | 3.3.0 (`properties` goal) |

**Running.** Six Maven profiles, each setting surefire `suiteXmlFiles` and the system property `browserstack.config`:

```
mvn clean test -P Smoke151       # testNGSuites/testng_Smoke151.xml, browserstack_app151.yml
mvn clean test -P Smoke148       # testng_Smoke148.xml, browserstack_app148.yml
mvn clean test -P Smoke143       # testng_Smoke143.xml, browserstack_app143.yml
mvn clean test -P Regression151  # testng_Regression151.xml, browserstack_app151.yml
mvn clean test -P Regression148 / Regression143
```

Every profile also passes `-Dlog4j.configurationFile=src/main/resources/log4j2.xml` via `argLine`. Suite XMLs can also be run directly from an IDE as a TestNG suite.

**How the YAML is used.**
- The framework's own code (`Base`) reads `System.getProperty("browserstack.config")` (default `browserstack_app151.yml`) **only** to log the app version and set `Base.appVersionMessage`, which appears in the report email.
- The actual capabilities (`app: bs://…`, device list, credentials) are consumed by the **BrowserStack Java SDK**, which intercepts driver creation and routes the session to BrowserStack.
- The three YAMLs are identical except for the `app: bs://…` ID: project `BizupAppCloud`, build `browserstack build`, identifier `#${BUILD_NUMBER}`, device **Samsung Galaxy S22 Ultra / Android 12.0**, `parallelsPerPlatform: 1`, `browserstackLocal: true`, `debug: false`, `networkLogs: false`, `consoleLogs: errors`, `source: java:appium-eclipse:v1.0.10`.
- In the 143 and 148 YAMLs the "PROD" app ID is active; in 151 the "Local" app ID is active.
- Credentials live under `userName` / `accessKey` (redacted in this file), or the `BROWSERSTACK_USERNAME` / `BROWSERSTACK_ACCESS_KEY` environment variables.

**Open question: BrowserStack from the command line.** The SDK normally needs `-javaagent:${com.browserstack:browserstack-java-sdk:jar}` in surefire's `argLine`. The `maven-dependency-plugin:properties` goal exposes exactly that property, but **no profile's `argLine` references it**. The `source: java:appium-eclipse` value suggests runs have gone through the BrowserStack Eclipse plugin, which injects the agent. Without the agent, the driver connects to the **local** Appium server that `Base` starts.

**Warning.** Plain `mvn test` with no profile has no suite file, so surefire falls back to its default `Test*` scan. That picks up all three version packages plus `TestCollectionloop`, which loops until it fails.

### 2. Architecture & folder map

```
src/main/java/buyer/
  pageObjects/   Page Object classes (PageFactory + @AndroidFindBy), one per screen
  utils/         AndroidUtils.java: base class for pages (waits, scroll, gestures, chat, cart, enquiry helpers)
  resources/     data.properties: Appium host/port, device names, SMTP + BrowserStack info
src/main/resources/log4j2.xml   console + file logging
src/test/java/Bizupautomation/
  testCases/version_143|148|151/  TestLogin, TestFilters, TestSearchSellerChat, TestCartFlow, TestProfile (one copy per app build)
  testCases/TestCollectionloop.java  standalone stress loop, not in any suite
  testUtils/     Base (driver lifecycle), AndroidActions (JSON, screenshots, email), Listeners, ExtentReporterNG, RetryAnalyzer
  testData/      Events.json (analytics event map), Seller.json (seller names)
testNGSuites/    testng_Smoke{143,148,151}.xml, testng_Regression{143,148,151}.xml
browserstack_app{143,148,151}.yml  BrowserStack SDK config per app build
```

**Inheritance.**
- Tests: `TestX extends Base extends AndroidActions`.
- Pages: `AndroidUtils ← VideoPage ← SellerPage ← HomePage ← {LoginPage, SearchPage}`. `ProfilePage` and `ChatPage` extend `AndroidUtils` directly; `EventsPage` stands alone.
- Because of this chain, a `HomePage` or `SearchPage` object can call every Seller, Video and Utils method.

### 3. Driver lifecycle (`testUtils/Base.java`)

**Shared driver.** `public static AndroidDriver driver` (it hides a separate static `driver` field in `AndroidActions`), plus `protected static AppiumDriverLocalService service`. Every test class extends `Base`, so there is **one driver for the whole suite**.

**`@BeforeSuite(alwaysRun = true) configureAppium()`**
1. Loads `data.properties` through `AndroidActions.loadProperties()` (path `user.dir/src/main/java/buyer/resources/data.properties`); throws `RuntimeException` if empty.
2. `loadBrowserStackConfig()`, which only logs the YAML name.
3. Maps the `browserstack.config` value (`browserstack_app151.yml`/`_148`/`_143`) to a log banner and `appVersionMessage`; any other value is treated as "Local Execution".
4. Reads `ipAddress` from the `-DipAddress` system property (falling back to `data.properties`) and `port` from `data.properties`.
5. `startAppiumServer()` builds an `AppiumServiceBuilder` with `withAppiumJS(new File(NODE_JS_MAIN_PATH))`, IP and port, then `start()`, only if `service == null`. `NODE_JS_MAIN_PATH` is a hard-coded Windows path to the global npm `appium/build/lib/main.js`; a Jenkins/Linux path is commented out next to it.
6. `driver = new AndroidDriver(service.getUrl(), new UiAutomator2Options())`. **No capabilities are set** (`setDeviceName`/`setApp` are commented out). Locally, Appium uses whichever device is attached; on BrowserStack the SDK injects `app` and platform from the YAML.
7. `driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(10))`.

**`@AfterSuite(alwaysRun = true) tearDown()`**: `driver.quit()` and `service.stop()`.

**Per-method reset.** Every test class has `@BeforeMethod setupMethod()`: if `driver != null`, `terminateApp` + `activateApp` on `com.sot.bizup.debug`, then sleep 2 s.

**App install.**
- `LoginPage.Install()` installs from a hard-coded `APK_PATH` (a local 3.0.1/148 debug APK) if the app is missing; otherwise it calls `clearAppData()` (`adb shell pm clear`). **No test calls `Install()`.**
- `AndroidUtils.launchApp()` / `RestartApp()` use `activateApp`/`terminateApp` plus a 10-second sleep.

**Waits.** `waitForElement` / `waitUntilText` in `AndroidUtils` use a 30-second `WebDriverWait`. There are also many `Thread.sleep` calls.

The bottom of `Base.java` holds a commented-out legacy version using `@BeforeClass`/`@AfterClass` and `setDeviceName(Device1)`.

### 4. Page Object Model

**Page class structure.** The constructor calls `super(driver)`, stores the driver, and runs `PageFactory.initElements(new AppiumFieldDecorator(driver), this)`. Locators are `@AndroidFindBy(id=…)` / `@AndroidFindBy(xpath=…)` fields, mostly `com.sot.bizup.debug:id/...`. Methods also build ad-hoc `By.id`/`By.xpath` locators, often with label text inserted into the XPath (e.g. `mtFilterName and @text="<product>"`).

**Common method pattern.** Check presence (`findElements(...).size() > 0` or `isDisplayed()`), act, log with emojis, and `Assert.fail(...)` inside a `catch`.

**`AndroidUtils` (utils)**
- App control and basics: `launchApp`, `RestartApp`, `Back`/`Enter` (key events), `clearAppData` (adb), `ClickId`, `ClickXp`, `GetText`.
- Waits:
  - `waitForElement(By)`: 30 s, returns a boolean.
  - `waitUntilText`.
  - `findElementWithRefresh`: falls back to pull-to-refresh.
  - `VideoWait`: waits for `mbGood` text "Catalog".
  - `CollectionPageWait`: waits for `ivSuperSellertext` "FAST SELLING PRODUCTS CURATED BY BIZUP".
- Gestures:
  - `pullToRefresh`: W3C `PointerInput` swipe from 80% to 20% of screen height.
  - `Scroll`: loops `mobile: scrollGesture`.
  - `ScrollEle(text)`: `UiScrollable.scrollIntoView(text(...))`.
- Navigation:
  - `HomeToVideoFeed`: clicks the first `ivThumbnail`; if none, the second `ivBanner`; if neither, scrolls to "Surat hit design" and retries.
  - `VideoToCollection`: clicks `mbGood` and waits for the collection page.
  - The `*Debug` variants are duplicates.
- Commerce:
  - `CatalogAddToCart`: requires `mbPlaceOrder`. It opens item 1's full view, shortlists it, closes the view, shortlists item 2, places the order, handles the pre-enquiry question, and asserts the "Cart" text.
  - `PayCartPage`: on the old cart ("Pay" text) it only logs; on the new cart it clicks content-desc "PLACE ORDER". If neither is found it does **not** fail.
  - `CartPageCheck`: asserts the "Cart" text.
- Enquiry and chat: `CatalogEnquiry`, `shortSellerEnquiry`, `shortestEnquiry`, `ShortChat`/`LongChat` (send Hinglish messages via `SendKey`, or press Back out of WhatsApp), `WhatsAppEnable`, `PreEnquiryQue`, `PreEnquiryVideoCheck` (waits 9 s, then skips), `FeedbackQue`, `WhatsAppCheck`, `CoachmarkCheck`, `Agent`, `Chat`, `Toast`.

**Page classes**
- **VideoPage** (video-feed filters):
  - `VideoProductSelect(eng, hindi)` tries the English label, then the Hindi one.
  - `VideoPriceSelect`, `VideoCitySelect(index)`, `VideoClearFilters`.
  - `ResetMsg` asserts the `tvNoResult` "no result" message and reads `mtChangeFilter`.
  - `SampleDekhe`, `NextVideo`, `VideoSaveCheck`, `RecomProdEnq(n)`.
  - `VideoCheck` is legacy: its `while` loop never re-evaluates its condition, so it loops forever if the save icon is present.
- **SellerPage** (seller and collection page):
  - `SellerPageCoachMark`, `SellerPageWait` (waits for `mbDealKare` text "Chat"), `VideoToSellerPage`.
  - Tab clicks: Video, Catalog, Info.
  - `CatalogSelect` (shortlists items 1 and 2), `BaatKareButton`, `SmallBaatKareBtn`, `ProdFilterSelect`, `EnquiryActivationQue`, `SkipEnquiryVideo`, `LastCatalogMsg`.
- **HomePage** (Android permission dialog locators plus home controls):
  - `HomeWait` waits for `mtTopAll` = "All" and fails on exception; `LoginCheck` calls `HomeWait`.
  - `Permission` clicks the location "allow one time" button (by id, then by XPath). `HomePageCoachMark`.
  - Filters: `GenderFilter(gender)` (clicks `mtTop<Gender>`), `HomeProductSelect` (opens `mtMore`, picks the product, applies with `mbDone`), `HomePriceSelect`, `HomeCitySelect`, `HomeClearFilters`, `ResetMsg`.
  - Navigation: `Save`, `Profile`, `Banner`, `HomeTab`, `SearchBar`, `CartButton` (`mbOrder`), `OrderTab`, `OrderTabCartButton` (`mbBook`).
  - Seller section: `SellerPresentCheck` / `sellerRemoveCheck` ("Keep watching your sellers"). `SellerRec` is a stub.
- **LoginPage**:
  - `SelectLanguage` runs only if `tvChooseLanguage` is shown; it clicks English, then Continue.
  - `LoginLang` compares the `tvTitle` text with the English and Hindi taglines. It only logs and never fails on a mismatch.
  - `Login` generates a random 10-digit number starting with "11", handles Truecaller's "continue with different number" (`handleTrueCaller`), and types into `etMobileNo`. The code has no OTP or submit step.
  - `Install` (see section 3).
- **SearchPage**:
  - `SearchProduct` (clicks `mbSearch`, types into `search_src_text`, hides the keyboard), `SearchWait`, `ClearResult`.
  - `VideoTab` (XPath on tab text "Videos (99+)"), `SampleTab`, `SellerTab`, `PlayVideo`, `SampleToCollection`, `SellerCard`, `SellerEnquiry` (wraps `shortSellerEnquiry`), `NavSeller`.
- **ProfilePage**:
  - `Profile`, `ProfileWait`.
  - `EditProfile(name, biz, city)` fills the fields, clicks Next, calls `CategoryEdit`, then compares `tvYourName`/`tvCity`; a match is only logged.
  - `CategoryEdit`, `Refer`, `Setting` (FAQs and About Us, with Back after each), `MyVideo`.
- **ChatPage**: `clickAgent` (`fab`), `ChatWait`. No test uses it.
- **EventsPage**: loads `testData/Events.json`. `getAndTriggerEventsFromCategory` and `clickButtonAndTriggerEvents` click the locator stored in the JSON. `triggerEvent` **only logs**; it doesn't verify analytics. No test uses it.

### 5. Test flows

All test methods use `@Test(priority = n, retryAnalyzer = RetryAnalyzer.class, description = "...")`; the description appears in the email. Every class extends `Base` and gets the per-method app restart.

**TestLogin**
- `LoginLangCheck` (p1): `SelectLanguage`, then `LoginLang`.
- `LoginFlow` (p2): `SelectLanguage` → `Login` → version step → `LoginCheck` (asserts the home "All" chip).
- The version step is the only difference between the copies:
  - 143: `HomePageCoachMark()`.
  - 148: nothing.
  - 151: `Permission()` (location dialog).

**TestFilters** (Regression only)
- `HomeReset` (p1):
  - 143 and 148: `HomeWait`, clear filters, then three scenarios, each ending in `ResetMsg`:
    1. Gender "Women" + product "Shirts".
    2. Product "Silk Saree" + price "200 and below".
    3. Clear, then product "Silk Saree" + `HomeCitySelect(2)`.
  - 151: only clear → product "Shirts" → gender "Women" → `ResetMsg`.
- `VideoReset` (p2): `HomeToVideoFeed`, then two scenarios, each ending in `ResetMsg`:
  1. Clear, price "200 and below" + product.
  2. Clear, product + price.
- The product used differs by version:
  - 151: "Silk Saree"/"सिल्क साड़ी".
  - 148: "Jeans"/"जीन्स".
  - 143: "Silk Saree"/"सिल्क सरी".
- 143 and 148 also have a third block: clear, product "Fancy Saree"/"फैंसी सरी", `VideoCitySelect(2)`, then `ResetMsg`.

**TestSearchSellerChat**
- `SearchSellerChatFlow`: `SearchProduct("Saree")` → `SellerTab` → `SellerCard` → `CatalogSelect` → `SellerEnquiry`.
- The enquiry step clicks Chat (`mbDealKare`), answers the pre-enquiry question, skips the pre-enquiry video, sends "Hello" and "Shirt chahiye", then presses Back.
- 143 adds `SellerPageCoachMark()` and `CatalogTabClick()` after `SellerCard`. 148 and 151 differ only in a comment.

**TestCartFlow**
- 148 and 151 have four tests:
  1. `HomeVideoCartFlow`: home product filter → `HomeToVideoFeed` → `VideoToCollection` → `CatalogAddToCart` → `PayCartPage`.
  2. `SearchCartFlow`, three legs:
     - Videos: search → Videos tab → play → `VideoToCollection` → add to cart → pay → Back ×3.
     - Samples: Samples tab → `SampleToCollection` → add to cart → pay → Back ×2.
     - Sellers: Sellers tab → seller card → coachmark → Catalog tab → add to cart → pay.
  3. `HomepageCartFlow`: `HomeWait` → `CartButton` → `CartPageCheck` → `PayCartPage`.
  4. `OrderpageCartFlow`: `HomeWait` → `OrderTab` → `OrderTabCartButton` → `CartPageCheck` → `PayCartPage`.
- 148 vs 151 differ only in strings: 151 uses home "Fancy Saree" and search "Cotton Saree"; 148 swaps them.
- 143 has **only** `SearchCartFlow` (search "Fancy Saree"), with two legs and no Samples leg:
  - Videos → play → `VideoToSellerPage` → coachmark → Catalog tab → add to cart → pay → Back ×4.
  - Seller tab → card → coachmark → Catalog tab → add to cart → pay.

**TestProfile** (identical in all versions)
- `ProfileFlow`: `Profile()` → `EditProfile("Test Seller", "Test Shop", "Delhi")` (includes `CategoryEdit`) → `Refer()` → `Setting()`, with 1 s sleeps between steps.

**TestCollectionloop** (in `testCases/`, no version, no retry, not in any suite)
- Home → video → collection, then `while(true)` clicks the `demo` button, waits for the collection page and counts moves.
- It always ends in `Assert.fail` reporting how many pages it reached: a stress/endurance probe.

### 6. Suites

- All six suite files share these settings:
  - `<suite name="BizupBuyerApp">`.
  - One listener, `Bizupautomation.testUtils.Listeners`.
  - **No `parallel` attribute**, so execution is sequential (and BrowserStack is set to `parallelsPerPlatform: 1`).
- Each class is its own `<test>`, and methods run in priority order.

| Suite | `<test>` blocks (in order) |
|---|---|
| Smoke143 / 148 / 151 | InstallAndLogin (TestLogin) → SearchSellerChat → CartFlow |
| Regression143 / 148 / 151 | InstallAndLogin → Filters → SearchSellerChat → CartFlow → Profile |

Each suite points at its own version package's classes.

### 7. Reporting & reliability

**ExtentReporterNG.** `getReporterObject()` creates an `ExtentSparkReporter` at `user.dir\reports\TestReport_yyyy-MM-dd_HH.html` (the backslash separator works only on Windows). Report name "Test Automation Report", document title "Bizup Test Report", plus system info.

**Listeners** (`ITestListener` + `ISuiteListener`, extends `AndroidActions`):
- `onTestStart`: creates or reuses one `ExtentTest` per **method name**, so retries share an entry.
- `onTestSuccess`: logs PASS.
- `onTestFailure`:
  - `test.fail(throwable)`.
  - Takes a screenshot via `getScreenshotPath(testName, Base.driver)`, saved to **`user.dir/reports/<methodName>.png`** and attached to the report.
  - Records the failure name and message.
- `onTestSkipped`: if `result.wasRetried()`, logs "Test failed after retry" as FAIL and sets the status to FAILURE; otherwise logs SKIP. Either way it sets `hasFailedOrSkippedTests`.
- `onFinish(ITestContext)` flushes the report. `onFinish(ISuite)` flushes again and **sends the email only if a test failed or was skipped**.

**RetryAnalyzer.** `IRetryAnalyzer` with `maxRetryCount = 2`, so a test runs at most 3 times. Each retry logs "Retrying … | Attempt n" and sets the status to FAILURE. It is attached per method via `@Test(retryAnalyzer = RetryAnalyzer.class)`, not as a global transformer, so `TestCollectionloop` has no retry.

**Email (JavaMail, in `AndroidActions`).**
- Trigger: `onFinish(ISuite)` calls `buildEmailBody(firstContext, appVersionMessage, prop)`, then `sendReportEmailWithLogs(recipient, "🚀 Bizup Buyer App Test Execution Report", body, generateReportFilePath())`.
- Recipient: hard-coded in `Listeners.onFinish`, with a commented-out multi-recipient list.
- SMTP: `smtp.gmail.com:587` with STARTTLS and auth. Username and password come from `EMAIL_USERNAME` and `EMAIL_PASSWORD` in `data.properties` (redacted here; a Gmail app password).
- HTML body:
  - App version banner.
  - `<test>` name, with any `-N` suffix stripped.
  - Summary table: Total/Passed/Failed/Skipped. Results with `wasRetried()` are excluded from the failed and skipped counts.
  - One row per method, with its `@Test` description and status.
  - Status banner.
  - A BrowserStack dashboard link built from `BROWSERSTACK_BUILD_ID`, and the login shown from `BROWSERSTACK_EMAIL`.
- The statistics come from **only one** `ITestContext`: `suite.getResults().values().iterator().next()`.
- Attachments: the Extent HTML report and `logs/TestLogs_yyyy-MM-dd_HH.log`. Missing files are skipped and logged.
- `sendEmailWithAttachment` and `sendReportEmail` are single-attachment variants that nothing calls.

**log4j2** (`src/main/resources/log4j2.xml`):
- Pattern `%d [%p] %c - %m%n`.
- Appenders: Console, a `File` appender, and a `RollingFile` appender (5 MB or hourly, `.log.gz` archives). The `File` and `RollingFile` appenders **both** write to `logs/TestLogs_${date:yyyy-MM-dd_HH}.log`.
- Root logger at `info`; the `Bizupautomation` logger at `debug` with additivity off.
- Many classes set `System.setProperty("log4j2.debug", "true")` in a static initializer.

### 8. Test data

- **`data.properties`** (`src/main/java/buyer/resources/`, loaded by `AndroidActions.loadProperties()` from `user.dir`):
  - Keys: `ipAddress`, `port`, `Device1`, `Device2`, `Devise3` (sic), `EMAIL_USERNAME`, `EMAIL_PASSWORD`, `BROWSERSTACK_EMAIL`, `BROWSERSTACK_BUILD_ID`. Commented-out "Prod" variants of the last two also exist.
  - The `Device*` keys are used only by the commented-out legacy Base.
  - **Security note:** this file and the BrowserStack YAMLs are committed with real credential values (redacted in this document), and `.gitignore` only excludes `/target/` and `.qodo`. Rotate those credentials and move them to environment variables.
- **`Events.json`**:
  - Shape: `{"events": {...}}`.
  - Keys: `LoginLanguage` (array of `{id, event, locator}`), `LoginPage`, `HomePage` (`general`, `gender_filters`, `product_filters`, `price_filters`, `city_filters`), `SearchPage` (`general`, `video_tab`, `sample_tab`, `sample_order`), `ProfilePage`, `VideoPage` (`VideoPageInitial`, `productfilter`, `cityfilter`, `locationfilter`, `general`), `CartPage`.
  - Read with `org.json` by `EventsPage` (relative path `src/test/java/Bizupautomation/testData/Events.json`). No test uses it.
- **`Seller.json`**: an array of `{ "name": ... }` seller names. `AndroidActions.getJsonData(path)` (Jackson, returning `List<HashMap<String,String>>`) can read it, but **nothing references it**.
- **Hard-coded inputs:** product names, search terms and profile values are string literals in the test methods.

### 9. FAQ

1. **How do I run version 151 smoke on BrowserStack?** `mvn clean test -P Smoke151`. It runs `testng_Smoke151.xml` with `browserstack.config=browserstack_app151.yml`. For the session to actually go to BrowserStack, the SDK java agent must be attached: either the Eclipse BrowserStack plugin, or `-javaagent:${com.browserstack:browserstack-java-sdk:jar}` added to `argLine`. Otherwise the run uses local Appium.
2. **How do I run locally?**
   1. Install Appium with the UiAutomator2 driver.
   2. Fix `Base.NODE_JS_MAIN_PATH`.
   3. Set `ipAddress` and `port` in `data.properties`.
   4. Connect one device with the debug app installed.
   5. Run a profile or suite XML without the SDK agent.
3. **Where are the locators?** In `@AndroidFindBy` fields and inline `By` locators in `src/main/java/buyer/pageObjects/*`, plus many inline `By` locators in `buyer/utils/AndroidUtils.java`.
4. **How is a failed test retried?** `RetryAnalyzer`, set per `@Test`: up to 2 retries (3 attempts total). Retried attempts appear as skipped in TestNG; the listener marks them FAIL in Extent.
5. **Where are reports and screenshots?** `reports/TestReport_<yyyy-MM-dd_HH>.html` and `reports/<methodName>.png`. Logs go to `logs/TestLogs_<yyyy-MM-dd_HH>.log`.
6. **When is the email sent?** Only at suite end, and only if at least one test failed or was skipped. It goes through Gmail SMTP with the report and log attached.
7. **How many drivers or sessions are there?** One static `AndroidDriver`, created in `@BeforeSuite` and quit in `@AfterSuite`. The app is restarted before every test method.
8. **What's the difference between Smoke and Regression?** Smoke runs Login, SearchSellerChat and CartFlow. Regression adds Filters and Profile.
9. **Can tests run in parallel?** Not as configured: there's no TestNG `parallel` attribute, the driver is a static singleton, and `parallelsPerPlatform: 1`.
10. **How do I add a new screen?** Create `buyer/pageObjects/NewPage extends AndroidUtils`, or extend an existing page to inherit its methods. In the constructor, call `super(driver)` and `PageFactory.initElements(new AppiumFieldDecorator(driver), this)`, declare `@AndroidFindBy` fields, and add action methods that log and call `Assert.fail` on error.
11. **How do I add a test?**
    1. Add a class extending `Base` in each `version_xxx` package that needs it.
    2. Copy the `@BeforeMethod` app restart.
    3. Use `@Test(priority, retryAnalyzer = RetryAnalyzer.class, description)`; the description appears in the email.
    4. Add a `<test>` block to the relevant suite XMLs.
12. **How do I support a new app build?**
    1. Upload the APK to BrowserStack.
    2. Copy a YAML file and set its `app: bs://…`.
    3. Add a profile in `pom.xml`, suite XMLs and a `version_xxx` package.
    4. Add a branch in `Base.configureAppium` for the version message.
13. **How is the app installed?** On BrowserStack, through the YAML `app` value. Locally it must already be installed: `LoginPage.Install()` with a hard-coded APK exists but is never called.
14. **Does login complete an OTP step?** The code only enters a random number starting with "11", then waits for the home screen. There's no OTP step, so the debug build presumably skips it (not verified).
15. **Which checks are soft?** These only log instead of failing:
    - `LoginLang` on a text mismatch.
    - `PayCartPage` when no cart button is found.
    - The `EditProfile` value comparison.
    - `PreEnquiryVideoCheck`.

    A green run doesn't prove those conditions held.
16. **Why could a run hang?** `TestCollectionloop` loops until it fails, and `VideoPage.VideoCheck()` has a `while` loop that never re-evaluates its condition.

## Part 2: File tree

```text
android_automation/
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── buyer/
│   │   │       ├── pageObjects/
│   │   │       │   ├── ChatPage.java
│   │   │       │   ├── EventsPage.java
│   │   │       │   ├── HomePage.java
│   │   │       │   ├── LoginPage.java
│   │   │       │   ├── ProfilePage.java
│   │   │       │   ├── SearchPage.java
│   │   │       │   ├── SellerPage.java
│   │   │       │   └── VideoPage.java
│   │   │       ├── resources/
│   │   │       │   └── data.properties
│   │   │       └── utils/
│   │   │           └── AndroidUtils.java
│   │   └── resources/
│   │       └── log4j2.xml
│   └── test/
│       └── java/
│           └── Bizupautomation/
│               ├── testCases/
│               │   ├── version_143/
│               │   │   ├── TestCartFlow.java
│               │   │   ├── TestFilters.java
│               │   │   ├── TestLogin.java
│               │   │   ├── TestProfile.java
│               │   │   └── TestSearchSellerChat.java
│               │   ├── version_148/
│               │   │   ├── TestCartFlow.java
│               │   │   ├── TestFilters.java
│               │   │   ├── TestLogin.java
│               │   │   ├── TestProfile.java
│               │   │   └── TestSearchSellerChat.java
│               │   ├── version_151/
│               │   │   ├── TestCartFlow.java
│               │   │   ├── TestFilters.java
│               │   │   ├── TestLogin.java
│               │   │   ├── TestProfile.java
│               │   │   └── TestSearchSellerChat.java
│               │   └── TestCollectionloop.java
│               ├── testData/
│               │   ├── Events.json
│               │   └── Seller.json
│               └── testUtils/
│                   ├── AndroidActions.java
│                   ├── Base.java
│                   ├── ExtentReporterNG.java
│                   ├── Listeners.java
│                   └── RetryAnalyzer.java
├── testNGSuites/
│   ├── testng_Regression143.xml
│   ├── testng_Regression148.xml
│   ├── testng_Regression151.xml
│   ├── testng_Smoke143.xml
│   ├── testng_Smoke148.xml
│   └── testng_Smoke151.xml
├── browserstack_app143.yml
├── browserstack_app148.yml
├── browserstack_app151.yml
├── pom.xml
└── README.md
```

## Part 3: Source files

- [`README.md`](#readmemd)
- [`browserstack_app143.yml`](#browserstackapp143yml)
- [`browserstack_app148.yml`](#browserstackapp148yml)
- [`browserstack_app151.yml`](#browserstackapp151yml)
- [`pom.xml`](#pomxml)
- [`src/main/java/buyer/pageObjects/ChatPage.java`](#srcmainjavabuyerpageobjectschatpagejava)
- [`src/main/java/buyer/pageObjects/EventsPage.java`](#srcmainjavabuyerpageobjectseventspagejava)
- [`src/main/java/buyer/pageObjects/HomePage.java`](#srcmainjavabuyerpageobjectshomepagejava)
- [`src/main/java/buyer/pageObjects/LoginPage.java`](#srcmainjavabuyerpageobjectsloginpagejava)
- [`src/main/java/buyer/pageObjects/ProfilePage.java`](#srcmainjavabuyerpageobjectsprofilepagejava)
- [`src/main/java/buyer/pageObjects/SearchPage.java`](#srcmainjavabuyerpageobjectssearchpagejava)
- [`src/main/java/buyer/pageObjects/SellerPage.java`](#srcmainjavabuyerpageobjectssellerpagejava)
- [`src/main/java/buyer/pageObjects/VideoPage.java`](#srcmainjavabuyerpageobjectsvideopagejava)
- [`src/main/java/buyer/resources/data.properties`](#srcmainjavabuyerresourcesdataproperties)
- [`src/main/java/buyer/utils/AndroidUtils.java`](#srcmainjavabuyerutilsandroidutilsjava)
- [`src/main/resources/log4j2.xml`](#srcmainresourceslog4j2xml)
- [`src/test/java/Bizupautomation/testCases/TestCollectionloop.java`](#srctestjavabizupautomationtestcasestestcollectionloopjava)
- [`src/test/java/Bizupautomation/testCases/version_143/TestCartFlow.java`](#srctestjavabizupautomationtestcasesversion143testcartflowjava)
- [`src/test/java/Bizupautomation/testCases/version_143/TestFilters.java`](#srctestjavabizupautomationtestcasesversion143testfiltersjava)
- [`src/test/java/Bizupautomation/testCases/version_143/TestLogin.java`](#srctestjavabizupautomationtestcasesversion143testloginjava)
- [`src/test/java/Bizupautomation/testCases/version_143/TestProfile.java`](#srctestjavabizupautomationtestcasesversion143testprofilejava)
- [`src/test/java/Bizupautomation/testCases/version_143/TestSearchSellerChat.java`](#srctestjavabizupautomationtestcasesversion143testsearchsellerchatjava)
- [`src/test/java/Bizupautomation/testCases/version_148/TestCartFlow.java`](#srctestjavabizupautomationtestcasesversion148testcartflowjava)
- [`src/test/java/Bizupautomation/testCases/version_148/TestFilters.java`](#srctestjavabizupautomationtestcasesversion148testfiltersjava)
- [`src/test/java/Bizupautomation/testCases/version_148/TestLogin.java`](#srctestjavabizupautomationtestcasesversion148testloginjava)
- [`src/test/java/Bizupautomation/testCases/version_148/TestProfile.java`](#srctestjavabizupautomationtestcasesversion148testprofilejava)
- [`src/test/java/Bizupautomation/testCases/version_148/TestSearchSellerChat.java`](#srctestjavabizupautomationtestcasesversion148testsearchsellerchatjava)
- [`src/test/java/Bizupautomation/testCases/version_151/TestCartFlow.java`](#srctestjavabizupautomationtestcasesversion151testcartflowjava)
- [`src/test/java/Bizupautomation/testCases/version_151/TestFilters.java`](#srctestjavabizupautomationtestcasesversion151testfiltersjava)
- [`src/test/java/Bizupautomation/testCases/version_151/TestLogin.java`](#srctestjavabizupautomationtestcasesversion151testloginjava)
- [`src/test/java/Bizupautomation/testCases/version_151/TestProfile.java`](#srctestjavabizupautomationtestcasesversion151testprofilejava)
- [`src/test/java/Bizupautomation/testCases/version_151/TestSearchSellerChat.java`](#srctestjavabizupautomationtestcasesversion151testsearchsellerchatjava)
- [`src/test/java/Bizupautomation/testData/Events.json`](#srctestjavabizupautomationtestdataeventsjson)
- [`src/test/java/Bizupautomation/testData/Seller.json`](#srctestjavabizupautomationtestdatasellerjson)
- [`src/test/java/Bizupautomation/testUtils/AndroidActions.java`](#srctestjavabizupautomationtestutilsandroidactionsjava)
- [`src/test/java/Bizupautomation/testUtils/Base.java`](#srctestjavabizupautomationtestutilsbasejava)
- [`src/test/java/Bizupautomation/testUtils/ExtentReporterNG.java`](#srctestjavabizupautomationtestutilsextentreporterngjava)
- [`src/test/java/Bizupautomation/testUtils/Listeners.java`](#srctestjavabizupautomationtestutilslistenersjava)
- [`src/test/java/Bizupautomation/testUtils/RetryAnalyzer.java`](#srctestjavabizupautomationtestutilsretryanalyzerjava)
- [`testNGSuites/testng_Regression143.xml`](#testngsuitestestngregression143xml)
- [`testNGSuites/testng_Regression148.xml`](#testngsuitestestngregression148xml)
- [`testNGSuites/testng_Regression151.xml`](#testngsuitestestngregression151xml)
- [`testNGSuites/testng_Smoke143.xml`](#testngsuitestestngsmoke143xml)
- [`testNGSuites/testng_Smoke148.xml`](#testngsuitestestngsmoke148xml)
- [`testNGSuites/testng_Smoke151.xml`](#testngsuitestestngsmoke151xml)

### `README.md`

_382 lines_

````markdown
<div align="center">

# 🛍️ Bizup Buyer App - Android Automation Framework

[![Java](https://img.shields.io/badge/Java-8+-orange.svg)](https://www.oracle.com/java/)
[![Appium](https://img.shields.io/badge/Appium-10.0.0-blue.svg)](http://appium.io/)
[![TestNG](https://img.shields.io/badge/TestNG-7.11.0-red.svg)](https://testng.org/)
[![Maven](https://img.shields.io/badge/Maven-Build-green.svg)](https://maven.apache.org/)

**Zero-commission B2B video shopping platform for the fashion industry**

*100% genuine sellers • Cash on Delivery • Wholesale rates*

</div>

---

## 📋 Table of Contents

- [Overview](#-overview)
- [Key Features](#-key-features)
- [Tech Stack](#-tech-stack)
- [Project Structure](#-project-structure)
- [Prerequisites](#-prerequisites)
- [Installation & Setup](#-installation--setup)
- [Configuration](#-configuration)
- [Running Tests](#-running-tests)
- [Reports & Logs](#-reports--logs)
- [BrowserStack Integration](#-browserstack-integration)
- [Email Notifications](#-email-notifications)

---

## 🎯 Overview

This repository contains the **Android UI automation framework** for the **Bizup Buyer App** – a zero-commission B2B video shopping application connecting fashion buyers and sellers.

### What We Test

✅ **Login flows** – Language selection, authentication, permissions  
✅ **Search & Discovery** – Product search, seller profiles, video feeds  
✅ **Cart & Orders** – Add to cart, checkout flows, order management  
✅ **Multi-version support** – App versions `2.16.4 (143)`, `3.0.1 (148)`, `3.0.4 (151)`  
✅ **Test types** – Smoke & Regression suites per version

## ✨ Key Features

| Feature | Description |
|---------|-------------|
| 🎨 **Page Object Model** | Clean separation of test logic and UI elements (`buyer.pageObjects`) |
| 📦 **Versioned Test Suites** | Organized by app version: `143`, `148`, `151` |
| 🔧 **Centralized Driver Management** | Single `AndroidDriver` instance via `Base` class |
| 🛠️ **Reusable Utilities** | Common actions in `AndroidActions` (screenshots, JSON parsing, etc.) |
| 📊 **Rich Reporting** | ExtentReports with screenshots on failure |
| 📝 **Structured Logging** | Log4j2 configuration for debugging |
| ☁️ **BrowserStack Ready** | YAML configs for cloud device testing |
| 📧 **Email Notifications** | Automated HTML summary with test statistics |
| 🔄 **Retry Mechanism** | Auto-retry failed tests via `RetryAnalyzer` |

## 🔧 Tech Stack

<table>
<tr>
<td width="50%">

**Core Technologies**
- ☕ Java 8+
- 📱 Appium Java Client `10.0.0`
- 🧪 TestNG `7.11.0`
- 📦 Maven (Build & Dependency Management)

</td>
<td width="50%">

**Libraries & Tools**
- 📊 ExtentReports `5.1.2`
- 📝 Log4j2 `2.24.3`
- ☁️ BrowserStack Java SDK `1.39.1`
- 📧 JavaMail `1.6.2`
- 🔄 Jackson (JSON/YAML), Commons IO

</td>
</tr>
</table>

## 📁 Project Structure

```text
android-automation/
├── 📄 pom.xml                          # Maven dependencies & test profiles
├── 📄 README.md
├── 📂 testNGSuites/                    # TestNG XML suites
│   ├── testng_Smoke143.xml
│   ├── testng_Smoke148.xml
│   ├── testng_Smoke151.xml
│   ├── testng_Regression143.xml
│   ├── testng_Regression148.xml
│   └── testng_Regression151.xml
├── 📄 browserstack_app*.yml            # BrowserStack configs per version
│
├── 📂 src/
│   ├── 📂 main/java/buyer/
│   │   ├── 📂 pageObjects/             # Page Object Model classes
│   │   ├── 📂 resources/               # data.properties (config)
│   │   └── 📂 utils/                   # Shared utilities
│   ├── 📂 main/resources/
│   │   └── 📄 log4j2.xml               # Logging configuration
│   │
│   └── 📂 test/java/Bizupautomation/
│       ├── 📂 testCases/
│       │   ├── 📂 version_143/         # Tests for app v2.16.4
│       │   ├── 📂 version_148/         # Tests for app v3.0.1
│       │   └── 📂 version_151/         # Tests for app v3.0.4
│       ├── 📂 testData/                # Test data (JSON files)
│       └── 📂 testUtils/               # Base, AndroidActions, Listeners, etc.
│
├── 📂 reports/                         # ExtentReports HTML & screenshots
└── 📂 logs/                            # Log4j2 log files
```

## 📋 Prerequisites

Before you begin, ensure you have the following installed:

| Tool | Version | Verification Command | Download Link |
|------|---------|---------------------|---------------|
| ☕ **Java JDK** | 8+ | `java -version` | [Oracle JDK](https://www.oracle.com/java/technologies/javase-downloads.html) |
| 📦 **Maven** | 3.8+ | `mvn -version` | [Maven](https://maven.apache.org/download.cgi) |
| 🟢 **Node.js & npm** | Latest LTS | `node -v` / `npm -v` | [Node.js](https://nodejs.org/) |
| 📱 **Appium** | Latest | `appium -v` | `npm install -g appium` |
| 🤖 **Android SDK** | Latest | `adb version` | [Android Studio](https://developer.android.com/studio) |

---

## 🚀 Installation & Setup

### Step 1: Clone the Repository

```bash
git clone <repository-url>
cd android-automation
```

### Step 2: Install Dependencies

```bash
# Install all Maven dependencies (includes Appium Java Client)
mvn clean install
```

> **Note:** The Appium Java Client is automatically downloaded as a Maven dependency from `pom.xml`. No need to install it separately via npm.

### Step 3: Install Appium Server

```bash
# Install Appium globally
npm install -g appium
```

### Step 4: Verify Installation

```bash
# Check all tools are properly installed
java -version
mvn -version
appium -v
adb version
```

---

## ⚙️ Configuration

### 1️⃣ Framework Settings (`data.properties`)

**Location:** `src/main/java/buyer/resources/data.properties`

```properties
# Appium Server Configuration
ipAddress=127.0.0.1
port=4723

# Device Configuration (for local execution)
Device1="Samsung SM-E146B"
Device2="Xiaomi Redmi Y1"
Devise3="Samsung SM-S711B"

# Email Configuration (for test reports)
EMAIL_USERNAME=your-email@example.com
EMAIL_PASSWORD=your-app-password

# BrowserStack Configuration
BROWSERSTACK_EMAIL=your-browserstack-email@example.com
BROWSERSTACK_BUILD_ID=your-build-id
```

> ⚠️ **Security:** Never commit real credentials to version control. Use environment variables or secret management tools.

### 2️⃣ BrowserStack Configs

Each app version has its own BrowserStack configuration:

| File | App Version | Purpose |
|------|-------------|---------|
| `browserstack_app151.yml` | 3.0.4 (151) | Latest version tests |
| `browserstack_app148.yml` | 3.0.1 (148) | Previous version tests |
| `browserstack_app143.yml` | 2.16.4 (143) | Legacy version tests |

**Key Configuration Fields:**
- `userName`, `accessKey` – BrowserStack credentials
- `app` – App under test (`bs://<app-id>`)
- `platforms` – Device & OS combinations
- `projectName`, `buildName` – Reporting metadata

### 3️⃣ Appium Server Path

Update `NODE_JS_MAIN_PATH` in `Bizupautomation.testUtils.Base`:

```java
// Windows Example
public static String NODE_JS_MAIN_PATH = 
    "C:\\Users\\<YourUser>\\AppData\\Roaming\\npm\\node_modules\\appium\\build\\lib\\main.js";

// Linux/Mac Example
// public static String NODE_JS_MAIN_PATH = 
//     "/usr/local/lib/node_modules/appium/build/lib/main.js";
```

### 4️⃣ Final Setup Checklist

- [ ] Update `data.properties` with your device/email/BrowserStack details
- [ ] Adjust `NODE_JS_MAIN_PATH` in `Base.java`
- [ ] Ensure Bizup app is installed on device/emulator OR uploaded to BrowserStack
- [ ] Verify device is connected: `adb devices`

## 🧪 Running Tests

Tests are executed via **Maven profiles** that map to TestNG XML suites in `testNGSuites/`.

### 🔥 Smoke Test Suites

Quick sanity checks covering critical flows:

```bash
# App Version 3.0.4 (151) - Latest
mvn clean test -P Smoke151

# App Version 3.0.1 (148)
mvn clean test -P Smoke148

# App Version 2.16.4 (143) - Legacy
mvn clean test -P Smoke143
```

### 🔄 Regression Test Suites

Comprehensive test coverage:

```bash
# App Version 3.0.4 (151) - Latest
mvn clean test -P Regression151

# App Version 3.0.1 (148)
mvn clean test -P Regression148

# App Version 2.16.4 (143) - Legacy
mvn clean test -P Regression143
```

### 💻 Running from IDE

1. Open any test class under `Bizupautomation.testCases.version_xxx`
2. Ensure the class extends `Base`
3. Right-click → **Run as TestNG Test**

### 📊 Available Test Profiles

| Profile | Suite File | App Version | Test Type |
|---------|-----------|-------------|-----------|
| `Smoke151` | `testng_Smoke151.xml` | 3.0.4 (151) | Smoke |
| `Smoke148` | `testng_Smoke148.xml` | 3.0.1 (148) | Smoke |
| `Smoke143` | `testng_Smoke143.xml` | 2.16.4 (143) | Smoke |
| `Regression151` | `testng_Regression151.xml` | 3.0.4 (151) | Regression |
| `Regression148` | `testng_Regression148.xml` | 3.0.1 (148) | Regression |
| `Regression143` | `testng_Regression143.xml` | 2.16.4 (143) | Regression |

## 📊 Reports & Logs

### Test Reports

| Report Type | Location | Description |
|-------------|----------|-------------|
| 📈 **ExtentReports** | `reports/` | Rich HTML reports with test details |
| 📸 **Screenshots** | `reports/` | Auto-captured on test failures |
| 📋 **TestNG Reports** | `test-output/` | Standard TestNG HTML/XML reports |
| 📝 **Log Files** | `logs/` | Detailed execution logs (Log4j2) |

### Sample Report Structure

```text
reports/
├── TestReport_2024-11-23_14.html    # Timestamped HTML report
├── TestLogin.png                     # Screenshot on failure
├── TestCartFlow.png
└── ...

logs/
├── application.log                   # Main application log
└── ...
```

---

## ☁️ BrowserStack Integration

### Features

- ✅ Run tests on **real devices** in the cloud
- ✅ Parallel execution across multiple devices
- ✅ Automatic video recording of test sessions
- ✅ Network logs and device logs capture
- ✅ Dashboard with detailed test analytics

### Configuration

Each Maven profile automatically loads the corresponding BrowserStack YAML:

```bash
mvn clean test -P Smoke151
# Loads: browserstack_app151.yml
# Runs on: Samsung Galaxy S22 Ultra (Android 12)
```

### View Results

After execution, check your BrowserStack dashboard:
```
https://app-automate.browserstack.com/dashboard/v2/builds/<BUILD_ID>
```

---

## 📧 Email Notifications

### Automated Email Reports

After each test suite execution, an **HTML email summary** is automatically sent with:

✅ **Test Statistics** – Total, Passed, Failed, Skipped counts  
✅ **Per-Test Details** – Test name, description, and status  
✅ **BrowserStack Link** – Direct link to dashboard  
✅ **Attachments** – ExtentReports HTML and log files

### Email Configuration

1. Update `data.properties`:
   ```properties
   EMAIL_USERNAME=your-email@example.com
   EMAIL_PASSWORD=your-app-password
   ```

2. For Gmail, enable **App Passwords**:
   - Go to Google Account → Security → 2-Step Verification → App Passwords
   - Generate a new app password for "Mail"

3. Update recipient list in `Listeners.java`:
   ```java
   AndroidActions.sendReportEmailWithLogs(
       "qa-team@example.com, manager@example.com",
       "🚀 Bizup Buyer App Test Execution Report",
       emailBody,
       reportFilePath
   );
   ```

### Sample Email

![BizUp Mail - 🚀 Bizup Buyer App Test Execution Report_page-0001](https://github.com/user-attachments/assets/b8990746-90a3-4413-8954-63cb606d498b)

![BizUp Mail - 🚀 Bizup Buyer App Test Execution Report_page-0002](https://github.com/user-attachments/assets/29e984e8-e15a-4d0e-aeb7-bb159c2c3901)

---
````

### `browserstack_app143.yml`

_88 lines_

```yaml
# =============================
# Set BrowserStack Credentials
# =============================
# Add your BrowserStack userName and accessKey here or set BROWSERSTACK_USERNAME and
# BROWSERSTACK_ACCESS_KEY as env variables
# ---- PROD -----
userName: <REDACTED>
accessKey: <REDACTED>

# ---- Local -----
# userName: <REDACTED>
# accessKey: <REDACTED>

# ======================
# BrowserStack Reporting
# ======================
# The following capabilities are used to set up reporting on BrowserStack:
# Set 'projectName' to the name of your project. Example, Marketing Website
projectName: BizupAppCloud
# Set `buildName` as the name of the job / testsuite being run
buildName: browserstack build
# `buildIdentifier` is a unique id to differentiate every execution that gets appended to
# buildName. Choose your buildIdentifier format from the available expressions:
# ${BUILD_NUMBER} (Default): Generates an incremental counter with every execution
# ${DATE_TIME}: Generates a Timestamp with every execution. Eg. 05-Nov-19:30
# Read more about buildIdentifiers here -> https://www.browserstack.com/docs/automate/selenium/organize-tests
buildIdentifier: '#${BUILD_NUMBER}' # Supports strings along with either/both ${expression}
# =======================================
# App
# =======================================
# Set `app` to use the appliction under test for Appium sessions.
# Available options:
# app: '/path/to/local/app.apk'
# OR
# app: 'bs://<app-id>' # App URL returned when uploading the app to BrowserStack manually
# Visit https://www.browserstack.com/docs/app-automate/appium/set-up-tests/specify-app for more options
# ---- PROD App-version_2.16.4 -------
app: bs://c3d8ef6dd5201655e4927d9a2466c63da54866a2

# ---- Local App-version_2.16.4 -------
# app: bs://cf2d864b55b30c4c3cb574011c292521779e8d4e

# =======================================
# Platforms (Browsers / Devices to test)
# =======================================
# Platforms object contains all the browser / device combinations you want to test on.
# Entire list available here -> (https://www.browserstack.com/list-of-browsers-and-platforms/automate)
platforms:
  - deviceName: Samsung Galaxy S22 Ultra
    platformVersion: 12.0
    platformName: android
  

# =======================
# Parallels per Platform
# =======================
# The number of parallel threads to be used for each platform set.
# BrowserStack's SDK runner will select the best strategy based on the configured value
#
# Example 1 - If you have configured 3 platforms and set `parallelsPerPlatform` as 2, a total of 6 (2 * 3) parallel threads will be used on BrowserStack
#
# Example 2 - If you have configured 1 platform and set `parallelsPerPlatform` as 5, a total of 5 (1 * 5) parallel threads will be used on BrowserStack
parallelsPerPlatform: 1

source: java:appium-eclipse:v1.0.10

# ==========================================
# BrowserStack Local
# (For localhost, staging/private websites)
# ==========================================
# Set browserStackLocal to true if your website under test is not accessible publicly over the internet
# Learn more about how BrowserStack Local works here -> https://www.browserstack.com/docs/automate/selenium/local-testing-introduction
browserstackLocal: true # <boolean> (Default false)

# Options to be passed to BrowserStack local in-case of advanced configurations
# browserStackLocalOptions:
  # localIdentifier: # <string> (Default: null) Needed if you need to run multiple instances of local.
  # forceLocal: true  # <boolean> (Default: false) Set to true if you need to resolve all your traffic via BrowserStack Local tunnel.
  # skipBinaryInitialisation: true # <boolean> (Default: false) Set to true if you need to skip the Local Binary initialisation through SDK.
  # Entire list of arguments available here -> https://www.browserstack.com/docs/automate/selenium/manage-incoming-connections
  
# ===================
# Debugging features
# ===================
debug: false # <boolean> # Set to true if you need screenshots for every selenium command ran
networkLogs: false # <boolean> Set to true to enable HAR logs capturing
consoleLogs: errors # <string> Remote browser's console debug levels to be printed (Default: errors)
# Available options are `disable`, `errors`, `warnings`, `info`, `verbose` (Default: errors)
```

### `browserstack_app148.yml`

_88 lines_

```yaml
# =============================
# Set BrowserStack Credentials
# =============================
# Add your BrowserStack userName and accessKey here or set BROWSERSTACK_USERNAME and
# BROWSERSTACK_ACCESS_KEY as env variables
# ---- PROD -----
userName: <REDACTED>
accessKey: <REDACTED>

# ---- Local -----
# userName: <REDACTED>
# accessKey: <REDACTED>

# ======================
# BrowserStack Reporting
# ======================
# The following capabilities are used to set up reporting on BrowserStack:
# Set 'projectName' to the name of your project. Example, Marketing Website
projectName: BizupAppCloud
# Set `buildName` as the name of the job / testsuite being run
buildName: browserstack build
# `buildIdentifier` is a unique id to differentiate every execution that gets appended to
# buildName. Choose your buildIdentifier format from the available expressions:
# ${BUILD_NUMBER} (Default): Generates an incremental counter with every execution
# ${DATE_TIME}: Generates a Timestamp with every execution. Eg. 05-Nov-19:30
# Read more about buildIdentifiers here -> https://www.browserstack.com/docs/automate/selenium/organize-tests
buildIdentifier: '#${BUILD_NUMBER}' # Supports strings along with either/both ${expression}
# =======================================
# App
# =======================================
# Set `app` to use the appliction under test for Appium sessions.
# Available options:
# app: '/path/to/local/app.apk'
# OR
# app: 'bs://<app-id>' # App URL returned when uploading the app to BrowserStack manually
# Visit https://www.browserstack.com/docs/app-automate/appium/set-up-tests/specify-app for more options
# ---- PROD App-version_3.0.1 -------
app: bs://a08b017ada0a182d601155863f42b3e7bc5f6468

# ---- Local App-version_3.0.1 -------
# app: bs://476d996a5e4e5accf563a61b8ff60177b171d1f3

# =======================================
# Platforms (Browsers / Devices to test)
# =======================================
# Platforms object contains all the browser / device combinations you want to test on.
# Entire list available here -> (https://www.browserstack.com/list-of-browsers-and-platforms/automate)
platforms:
  - deviceName: Samsung Galaxy S22 Ultra
    platformVersion: 12.0
    platformName: android
  

# =======================
# Parallels per Platform
# =======================
# The number of parallel threads to be used for each platform set.
# BrowserStack's SDK runner will select the best strategy based on the configured value
#
# Example 1 - If you have configured 3 platforms and set `parallelsPerPlatform` as 2, a total of 6 (2 * 3) parallel threads will be used on BrowserStack
#
# Example 2 - If you have configured 1 platform and set `parallelsPerPlatform` as 5, a total of 5 (1 * 5) parallel threads will be used on BrowserStack
parallelsPerPlatform: 1

source: java:appium-eclipse:v1.0.10

# ==========================================
# BrowserStack Local
# (For localhost, staging/private websites)
# ==========================================
# Set browserStackLocal to true if your website under test is not accessible publicly over the internet
# Learn more about how BrowserStack Local works here -> https://www.browserstack.com/docs/automate/selenium/local-testing-introduction
browserstackLocal: true # <boolean> (Default false)

# Options to be passed to BrowserStack local in-case of advanced configurations
# browserStackLocalOptions:
  # localIdentifier: # <string> (Default: null) Needed if you need to run multiple instances of local.
  # forceLocal: true  # <boolean> (Default: false) Set to true if you need to resolve all your traffic via BrowserStack Local tunnel.
  # skipBinaryInitialisation: true # <boolean> (Default: false) Set to true if you need to skip the Local Binary initialisation through SDK.
  # Entire list of arguments available here -> https://www.browserstack.com/docs/automate/selenium/manage-incoming-connections
  
# ===================
# Debugging features
# ===================
debug: false # <boolean> # Set to true if you need screenshots for every selenium command ran
networkLogs: false # <boolean> Set to true to enable HAR logs capturing
consoleLogs: errors # <string> Remote browser's console debug levels to be printed (Default: errors)
# Available options are `disable`, `errors`, `warnings`, `info`, `verbose` (Default: errors)
```

### `browserstack_app151.yml`

_89 lines_

```yaml
# =============================
# Set BrowserStack Credentials
# =============================
# Add your BrowserStack userName and accessKey here or set BROWSERSTACK_USERNAME and
# BROWSERSTACK_ACCESS_KEY as env variables
# ---- PROD -----
# userName: <REDACTED>
# accessKey: <REDACTED>

# ---- Local -----
userName: <REDACTED>
accessKey: <REDACTED>

# ======================
# BrowserStack Reporting
# ======================
# The following capabilities are used to set up reporting on BrowserStack:
# Set 'projectName' to the name of your project. Example, Marketing Website
projectName: BizupAppCloud
# Set `buildName` as the name of the job / testsuite being run
buildName: browserstack build
# `buildIdentifier` is a unique id to differentiate every execution that gets appended to
# buildName. Choose your buildIdentifier format from the available expressions:
# ${BUILD_NUMBER} (Default): Generates an incremental counter with every execution
# ${DATE_TIME}: Generates a Timestamp with every execution. Eg. 05-Nov-19:30
# Read more about buildIdentifiers here -> https://www.browserstack.com/docs/automate/selenium/organize-tests
buildIdentifier: '#${BUILD_NUMBER}' # Supports strings along with either/both ${expression}
# =======================================
# App
# =======================================
# Set `app` to use the appliction under test for Appium sessions.
# Available options:
# app: '/path/to/local/app.apk'
# OR
# app: 'bs://<app-id>' # App URL returned when uploading the app to BrowserStack manually
# Visit https://www.browserstack.com/docs/app-automate/appium/set-up-tests/specify-app for more options

# ---- PROD App-version_3.0.4 -------
# app: bs://9c1aabec27424d8b75173c948d02eb66ad50738b

# ---- Local App-version_3.0.4 -------
app: bs://6fe3d1b5384c247e561459cdbb1fc0e13efb09b6

# =======================================
# Platforms (Browsers / Devices to test)
# =======================================
# Platforms object contains all the browser / device combinations you want to test on.
# Entire list available here -> (https://www.browserstack.com/list-of-browsers-and-platforms/automate)
platforms:
  - deviceName: Samsung Galaxy S22 Ultra
    platformVersion: 12.0
    platformName: android
  

# =======================
# Parallels per Platform
# =======================
# The number of parallel threads to be used for each platform set.
# BrowserStack's SDK runner will select the best strategy based on the configured value
#
# Example 1 - If you have configured 3 platforms and set `parallelsPerPlatform` as 2, a total of 6 (2 * 3) parallel threads will be used on BrowserStack
#
# Example 2 - If you have configured 1 platform and set `parallelsPerPlatform` as 5, a total of 5 (1 * 5) parallel threads will be used on BrowserStack
parallelsPerPlatform: 1

source: java:appium-eclipse:v1.0.10

# ==========================================
# BrowserStack Local
# (For localhost, staging/private websites)
# ==========================================
# Set browserStackLocal to true if your website under test is not accessible publicly over the internet
# Learn more about how BrowserStack Local works here -> https://www.browserstack.com/docs/automate/selenium/local-testing-introduction
browserstackLocal: true # <boolean> (Default false)

# Options to be passed to BrowserStack local in-case of advanced configurations
# browserStackLocalOptions:
  # localIdentifier: # <string> (Default: null) Needed if you need to run multiple instances of local.
  # forceLocal: true  # <boolean> (Default: false) Set to true if you need to resolve all your traffic via BrowserStack Local tunnel.
  # skipBinaryInitialisation: true # <boolean> (Default: false) Set to true if you need to skip the Local Binary initialisation through SDK.
  # Entire list of arguments available here -> https://www.browserstack.com/docs/automate/selenium/manage-incoming-connections
  
# ===================
# Debugging features
# ===================
debug: false # <boolean> # Set to true if you need screenshots for every selenium command ran
networkLogs: false # <boolean> Set to true to enable HAR logs capturing
consoleLogs: errors # <string> Remote browser's console debug levels to be printed (Default: errors)
# Available options are `disable`, `errors`, `warnings`, `info`, `verbose` (Default: errors)
```

### `pom.xml`

_319 lines_

```xml
<?xml version="1.0" encoding="UTF-8" standalone="no"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
	xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd">
	<modelVersion>4.0.0</modelVersion>

	<groupId>Bizup</groupId>
	<artifactId>BuyerApp</artifactId>
	<version>0.0.1-SNAPSHOT</version>

	<name>BuyerApp</name>



	<properties>
		<project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
		<maven.compiler.source>1.8</maven.compiler.source>
		<maven.compiler.target>1.8</maven.compiler.target>
	</properties>

	<dependencies>
		<!-- https://mvnrepository.com/artifact/io.appium/java-client -->
		<dependency>
			<groupId>io.appium</groupId>
			<artifactId>java-client</artifactId>
			<version>10.0.0</version>
		</dependency>



		<!-- https://mvnrepository.com/artifact/org.testng/testng -->
		<dependency>
			<groupId>org.testng</groupId>
			<artifactId>testng</artifactId>
			<version>7.11.0</version>
			<scope>compile</scope>
		</dependency>


		<!-- https://mvnrepository.com/artifact/com.aventstack/extentreports -->
		<dependency>
			<groupId>com.aventstack</groupId>
			<artifactId>extentreports</artifactId>
			<version>5.1.2</version>
		</dependency>


		<!-- https://mvnrepository.com/artifact/commons-io/commons-io -->
		<dependency>
			<groupId>commons-io</groupId>
			<artifactId>commons-io</artifactId>
			<version>2.18.0</version>
		</dependency>

		<!--
		https://mvnrepository.com/artifact/com.fasterxml.jackson.core/jackson-databind -->
		<dependency>
			<groupId>com.fasterxml.jackson.core</groupId>
			<artifactId>jackson-databind</artifactId>
			<version>2.18.2</version>
		</dependency>

		<dependency>
			<groupId>org.json</groupId>
			<artifactId>json</artifactId>
			<version>20210307</version>
		</dependency>

		<dependency>
			<groupId>com.sun.mail</groupId>
			<artifactId>javax.mail</artifactId>
			<version>1.6.2</version>
		</dependency>

		<!-- https://mvnrepository.com/artifact/com.browserstack/browserstack-java-sdk -->
		<dependency>
			<groupId>com.browserstack</groupId>
			<artifactId>browserstack-java-sdk</artifactId>
			<version>1.39.1</version>
			<scope>compile</scope>
		</dependency>

<dependency>
	<groupId>com.fasterxml.jackson.dataformat</groupId>
	<artifactId>jackson-dataformat-yaml</artifactId>
	<version>2.18.2</version>
</dependency>

<dependency>
	<groupId>org.apache.logging.log4j</groupId>
	<artifactId>log4j-core</artifactId>
	<version>2.24.3</version>
</dependency>

<dependency>
	<groupId>org.apache.logging.log4j</groupId>
	<artifactId>log4j-api</artifactId>
	<version>2.24.3</version>
</dependency>



	</dependencies>


	<profiles>

		<profile>
			<id>Regression151</id>
			<build>
				<pluginManagement>
					<plugins>
						<plugin>
							<groupId>org.apache.maven.plugins</groupId>
							<artifactId>maven-surefire-plugin</artifactId>
							<version>3.5.2</version>
							<configuration>
								<suiteXmlFiles>
									<suiteXmlFile>testNGSuites/testng_Regression151.xml</suiteXmlFile>
</suiteXmlFiles>
<systemPropertyVariables>
	<browserstack.config>browserstack_app151.yml</browserstack.config>
</systemPropertyVariables>
<argLine>-Dlog4j.configurationFile=src/main/resources/log4j2.xml -Dlog4j2.debug=false</argLine>
							</configuration>
						</plugin>
					</plugins>
				</pluginManagement>
			</build>
		</profile>

		<profile>
			<id>Regression148</id>
			<build>
				<pluginManagement>
					<plugins>
						<plugin>
							<groupId>org.apache.maven.plugins</groupId>
							<artifactId>maven-surefire-plugin</artifactId>
							<version>3.5.2</version>
							<configuration>
								<suiteXmlFiles>
									<suiteXmlFile>testNGSuites/testng_Regression148.xml</suiteXmlFile>
</suiteXmlFiles>
<systemPropertyVariables>
	<browserstack.config>browserstack_app148.yml</browserstack.config>
</systemPropertyVariables>
<argLine>-Dlog4j.configurationFile=src/main/resources/log4j2.xml -Dlog4j2.debug=false</argLine>
							</configuration>
						</plugin>
					</plugins>
				</pluginManagement>
			</build>
		</profile>

		<profile>
			<id>Regression143</id>
			<build>
				<pluginManagement>
					<plugins>
						<plugin>
							<groupId>org.apache.maven.plugins</groupId>
							<artifactId>maven-surefire-plugin</artifactId>
							<version>3.5.2</version>
							<configuration>
								<suiteXmlFiles>
									<suiteXmlFile>testNGSuites/testng_Regression143.xml</suiteXmlFile>
</suiteXmlFiles>
<systemPropertyVariables>
	<browserstack.config>browserstack_app143.yml</browserstack.config>
</systemPropertyVariables>
<argLine>-Dlog4j.configurationFile=src/main/resources/log4j2.xml -Dlog4j2.debug=false</argLine>
							</configuration>
						</plugin>
					</plugins>
				</pluginManagement>
			</build>
		</profile>

		<profile>
			<id>Smoke151</id>
			<build>
				<pluginManagement>
					<plugins>
						<plugin>
							<groupId>org.apache.maven.plugins</groupId>
<artifactId>maven-surefire-plugin</artifactId>
<version>3.5.2</version>
							<configuration>
								<suiteXmlFiles>
									<suiteXmlFile>testNGSuites/testng_Smoke151.xml</suiteXmlFile>
</suiteXmlFiles>
<systemPropertyVariables>
	<browserstack.config>browserstack_app151.yml</browserstack.config>
</systemPropertyVariables>
<argLine>-Dlog4j.configurationFile=src/main/resources/log4j2.xml -Dlog4j2.debug=false</argLine>
							</configuration>
						</plugin>
					</plugins>
				</pluginManagement>
			</build>
		</profile>

		<profile>
			<id>Smoke148</id>
			<build>
				<pluginManagement>
					<plugins>
						<plugin>
							<groupId>org.apache.maven.plugins</groupId>
<artifactId>maven-surefire-plugin</artifactId>
<version>3.5.2</version>
							<configuration>
								<suiteXmlFiles>
									<suiteXmlFile>testNGSuites/testng_Smoke148.xml</suiteXmlFile>
</suiteXmlFiles>
<systemPropertyVariables>
	<browserstack.config>browserstack_app148.yml</browserstack.config>
</systemPropertyVariables>
<argLine>-Dlog4j.configurationFile=src/main/resources/log4j2.xml -Dlog4j2.debug=false</argLine>
							</configuration>
						</plugin>
					</plugins>
				</pluginManagement>
			</build>
		</profile>

		<profile>
			<id>Smoke143</id>
			<build>
				<pluginManagement>
					<plugins>
						<plugin>
							<groupId>org.apache.maven.plugins</groupId>
<artifactId>maven-surefire-plugin</artifactId>
<version>3.5.2</version>
							<configuration>
								<suiteXmlFiles>
									<suiteXmlFile>testNGSuites/testng_Smoke143.xml</suiteXmlFile>
</suiteXmlFiles>
<systemPropertyVariables>
	<browserstack.config>browserstack_app143.yml</browserstack.config>
</systemPropertyVariables>
<argLine>-Dlog4j.configurationFile=src/main/resources/log4j2.xml -Dlog4j2.debug=false</argLine>
							</configuration>
						</plugin>
					</plugins>
				</pluginManagement>
			</build>
		</profile>

	</profiles>

	<build>
<pluginManagement>	<!-- lock down plugins versions to avoid using Maven
			defaults (may be moved to parent pom) -->
			<plugins>
				<!-- clean lifecycle, see
				https://maven.apache.org/ref/current/maven-core/lifecycles.html#clean_Lifecycle -->
				<plugin>
					<artifactId>maven-clean-plugin</artifactId>
					<version>3.1.0</version>
				</plugin>
				<!-- default lifecycle, jar packaging: see
				https://maven.apache.org/ref/current/maven-core/default-bindings.html#Plugin_bindings_for_jar_packaging -->
				<plugin>
					<artifactId>maven-resources-plugin</artifactId>
					<version>3.0.2</version>
				</plugin>
				<plugin>
					<artifactId>maven-compiler-plugin</artifactId>
					<version>3.10.0</version>
				</plugin>
				<plugin>
<artifactId>maven-surefire-plugin</artifactId>
<configuration>
	<argLine>-Dlog4j.configurationFile=src/main/resources/log4j2.xml -Dlog4j2.debug=false</argLine>
</configuration>
					<version>3.5.2</version>
				</plugin>
				<plugin>
					<artifactId>maven-jar-plugin</artifactId>
					<version>3.0.2</version>
				</plugin>
				<plugin>
					<artifactId>maven-install-plugin</artifactId>
					<version>2.5.2</version>
				</plugin>
				<plugin>
					<artifactId>maven-deploy-plugin</artifactId>
					<version>2.8.2</version>
				</plugin>
				<!-- site lifecycle, see
				https://maven.apache.org/ref/current/maven-core/lifecycles.html#site_Lifecycle -->
				<plugin>
					<artifactId>maven-site-plugin</artifactId>
					<version>3.7.1</version>
				</plugin>
				<plugin>
					<artifactId>maven-project-info-reports-plugin</artifactId>
					<version>3.0.0</version>
				</plugin>
			</plugins>
		</pluginManagement>
		<plugins>
<plugin>
	<artifactId>maven-dependency-plugin</artifactId>
	<version>3.3.0</version>
	<executions>
		<execution>
			<id>getClasspathFilenames</id>
			<goals>
				<goal>properties</goal>
			</goals>
		</execution>
	</executions>
</plugin>
</plugins>
	</build>
</project>
```

### `src/main/java/buyer/pageObjects/ChatPage.java`

_65 lines_

```java
package buyer.pageObjects;

// import org.apache.logging.log4j.LogManager;
// import org.apache.logging.log4j.Logger;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.PageFactory;

import buyer.utils.AndroidUtils;
import io.appium.java_client.android.AndroidDriver;
import io.appium.java_client.pagefactory.AndroidFindBy;
import io.appium.java_client.pagefactory.AppiumFieldDecorator;

public class ChatPage extends AndroidUtils {

	// private static final Logger logger = LogManager.getLogger(ChatPage.class); //
	// Logger instance

	// static {
	// // Force log4j2 to initialize at class load time
	// System.setProperty("log4j2.debug", "true");
	// // logger.info("ChatPage class initialized ✅");
	// }

	AndroidDriver driver;

	public ChatPage(AndroidDriver driver)

	{
		super(driver);
		this.driver = driver;
		PageFactory.initElements(new AppiumFieldDecorator(driver), this);
	}

	@AndroidFindBy(id = "com.sot.bizup.debug:id/fab")
	private WebElement AgentIcon;

	@AndroidFindBy(xpath = "//android.widget.EditText")
	private WebElement message1;

	@AndroidFindBy(xpath = "//android.widget.Button[@text=\"\"]")
	private WebElement send;

	@AndroidFindBy(xpath = "//android.widget.EditText")
	private WebElement message2;

	@AndroidFindBy(xpath = "//android.widget.TextView[@text=\"ओनर से बात करे\"]")
	private WebElement whatsAppEnableTop;

	@AndroidFindBy(xpath = "//android.widget.Button[@text=\"बात करे\"]")
	private WebElement whatsAppEnableBottom;

	public void clickAgent() {
		AgentIcon.click();
	}

	public void ChatWait() {
		By chatLocator = By.xpath("//android.widget.Image[@text='Salesman Logo']");
		if (waitForElement(chatLocator)) {
			WebElement chat = driver.findElement(chatLocator);
			waitUntilText(chat, "Salesman Logo");
		}
	}

}
```

### `src/main/java/buyer/pageObjects/EventsPage.java`

_131 lines_

```java
package buyer.pageObjects;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import org.json.JSONArray;
import org.json.JSONObject;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.PageFactory;

import io.appium.java_client.android.AndroidDriver;
import io.appium.java_client.pagefactory.AppiumFieldDecorator;

public class EventsPage {

	private static final Logger logger = LogManager.getLogger(EventsPage.class); // Logger instance

	static {
		// Force log4j2 to initialize at class load time
		System.setProperty("log4j2.debug", "true");
		// logger.info("EventsPage class initialized ✅");
	}

	private AndroidDriver driver;
	private String jsonString;

	public EventsPage(AndroidDriver driver) {
		this.driver = driver;
		PageFactory.initElements(new AppiumFieldDecorator(driver), this);

		try {
			String filePath = "src/test/java/Bizupautomation/testData/Events.json";
			jsonString = new String(Files.readAllBytes(Paths.get(filePath)), StandardCharsets.UTF_8);
		} catch (Exception e) {
			logger.error("Error loading JSON file: " + e.getMessage());
			jsonString = "{}"; // Default to empty JSON
		}
	}

	private JSONArray getEvents(String page, String category) {
		JSONObject jsonObject = new JSONObject(jsonString);
		JSONObject events = jsonObject.getJSONObject("events");
		JSONObject pageObject = events.getJSONObject(page);

		if (pageObject.has(category)) {
			return pageObject.getJSONArray(category);
		} else {
			throw new IllegalArgumentException("Category not found: " + category);
		}
	}

	public void getAndTriggerEventsFromCategory(String page, String category, String eventType) {
		try {
			JSONArray eventArray = getEvents(page, category);

			if ("individual".equals(eventType)) {
				triggerIndividualEvent(eventArray);
				logger.info("Event " + eventArray.get(0) + " triggered successfully.");
			} else {
				triggerMultipleEvents(eventArray);
				logger.info("Events " + eventArray + " triggered successfully.");
			}
		} catch (Exception e) {
			logger.error("Error triggering events: " + e.getMessage());
			e.printStackTrace();
		}
	}

	private void triggerIndividualEvent(JSONArray eventArray) throws Exception {
		JSONObject event = eventArray.getJSONObject(0);
		triggerEvent(event.getString("event"));
	}

	private void triggerMultipleEvents(JSONArray eventArray) throws Exception {
		for (int i = 0; i < eventArray.length(); i++) {
			JSONObject event = eventArray.getJSONObject(i);
			triggerEvent(event.getString("event"));
		}
	}

	public void clickButtonAndTriggerEvents(String page, String id, String eventType) {
		try {
			// Fetch the JSON array for the specified category (page and category are the
			// same here)
			JSONArray eventArray = getEvents(page, page);

			// Find the event object with the specified ID
			JSONObject targetEvent = null;
			for (int i = 0; i < eventArray.length(); i++) {
				JSONObject event = eventArray.getJSONObject(i);
				if (event.getString("id").equals(id)) {
					targetEvent = event;
					break;
				}
			}

			// If the event was not found, throw an exception
			if (targetEvent == null) {
				throw new Exception("Event with ID '" + id + "' not found in category '" + page + "'.");
			}

			// Retrieve the locator from the JSON object
			String locator = targetEvent.getString("locator");
			WebElement button;

			// Determine the locator type (XPath or ID) and find the element
			if (locator.startsWith("//") || locator.startsWith("(")) {
				button = driver.findElement(By.xpath(locator));
			} else {
				button = driver.findElement(By.id(locator));
			}

			// Perform the click
			button.click();

			// Trigger events based on eventType
			getAndTriggerEventsFromCategory(page, page, eventType);

		} catch (Exception e) {
			logger.error("Error clicking button or triggering events: " + e.getMessage());
		}
	}

	public void triggerEvent(String eventName) {
		logger.info("Event " + eventName + " triggered successfully.");
	}
}
```

### `src/main/java/buyer/pageObjects/HomePage.java`

_404 lines_

```java
package buyer.pageObjects;

import java.util.List;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.PageFactory;
import org.testng.Assert;

import io.appium.java_client.android.AndroidDriver;
import io.appium.java_client.pagefactory.AndroidFindBy;
import io.appium.java_client.pagefactory.AppiumFieldDecorator;

public class HomePage extends SellerPage {

	private static final Logger logger = LogManager.getLogger(HomePage.class); // Logger instance

	static {
		// Force log4j2 to initialize at class load time
		System.setProperty("log4j2.debug", "true");
		// logger.info("HomePage class initialized ✅");
	}

	AndroidDriver driver;

	public HomePage(AndroidDriver driver) {
		super(driver);
		this.driver = driver;
		PageFactory.initElements(new AppiumFieldDecorator(driver), this);
	}

	@AndroidFindBy(id = "com.android.permissioncontroller:id/permission_allow_button")
	private WebElement notipermission;

	@AndroidFindBy(id = "com.android.permissioncontroller:id/permission_message")
	private WebElement locationPermission;

	@AndroidFindBy(id = "com.android.permissioncontroller:id/permission_deny_button")
	private WebElement locationPermissionDeny;

	@AndroidFindBy(id = "com.android.permissioncontroller:id/permission_allow_one_time_button")
	private WebElement locationPermissionAllowID;

	@AndroidFindBy(xpath = "//android.widget.Button[@resource-id='com.android.permissioncontroller:id/permission_allow_one_time_button']")
	private WebElement locationPermissionAllowXpath;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mbSearch")
	private WebElement searchBar;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mtMore")
	private WebElement productMore;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/ivSavedSeller")
	private WebElement save;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mtUserProfile")
	private WebElement profle;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/ivBanner")
	private WebElement banner;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mtTopAll")
	private WebElement genderAll;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/ivCoachmarkText")
	private WebElement coachmark;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mbCategory")
	private WebElement productFilter;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mbDone")
	private WebElement productApply;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mbMainCategory")
	private WebElement priceFilter;

	@AndroidFindBy(xpath = "//android.widget.Button[@text=\"400 and below\"]")
	private WebElement priceSelect;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mbCity")
	private WebElement cityFilter;

	@AndroidFindBy(xpath = "(//android.widget.ImageView[@resource-id=\"com.sot.bizup.debug:id/ivSelected\"])")
	private List<WebElement> citySelect;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/tvClear")
	private WebElement clear;

	@AndroidFindBy(xpath = "(//android.widget.ImageView[@resource-id=\"com.sot.bizup.debug:id/ivThumbnail\"])[1]")
	private WebElement videoPlay;

	@AndroidFindBy(xpath = "(//android.widget.ImageView[@resource-id=\"com.sot.bizup.debug:id/navigation_bar_item_icon_view\"])[1]")
	private WebElement homeTab;

	@AndroidFindBy(xpath = "(//android.widget.ImageView[@resource-id=\"com.sot.bizup.debug:id/navigation_bar_item_icon_view\"])[2]")
	private WebElement searchTab;

	@AndroidFindBy(xpath = "(//android.widget.ImageView[@resource-id=\"com.sot.bizup.debug:id/navigation_bar_item_icon_view\"])[3]")
	private WebElement mereSellerTab;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/tvNoResult")
	private WebElement resetResult;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mtChangeFilter")
	private WebElement resetBtn;

	@AndroidFindBy(xpath = "//android.widget.TextView[@text=\"Suggestion`s\"]")
	private WebElement suggestion;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/tvTitle")
	private WebElement suggestionTitle;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mbOrder")
	private WebElement cartButton;

	@AndroidFindBy(xpath = "//android.widget.TextView[@resource-id=\"com.sot.bizup.debug:id/navigation_bar_item_small_label_view\" and @text=\"Orders\"]")
	private WebElement orderTab;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mbBook")
	private WebElement orderTabCartButton;

	// Coachmark
	public void HomePageCoachMark() {
		By coachmark = By.id("com.sot.bizup.debug:id/ivCoachmarkText");

		if (driver.findElements(coachmark).size() > 0) {
			save.click();
			logger.info("Coachmark Displayed ✅");
		} else {
			logger.error("No coachmark is displayed ❌");
		}
	}

	public void HomeWait() {
		try {
			waitUntilText(genderAll, "All");

			if (genderAll.isDisplayed()) {
				logger.info("Landed on HomePage ✅");
			} else {
				logger.info("Not Landed on HomePage ❌");
			}
		} catch (Exception e) {
			Assert.fail("Homepage Landing failed " + e);
			logger.error("An error occurred: " + e.getMessage());
		}
	}

	// Notification Permission
	public void Permission() {

		// By locationID = By
		// .id("com.android.permissioncontroller:id/permission_allow_one_time_button");
		// By locationxpath = By.xpath(
		// "//android.widget.Button[@resource-id='com.android.permissioncontroller:id/permission_allow_one_time_button']");

		try {
			// if (notipermission.isDisplayed()) {
			// notipermission.click();
			// System.out.println("Notification working ✅");
			// Thread.sleep(2000);
			// if (locationPermission.isDisplayed()) {
			// locationPermissionAllow.click();
			// System.out.println("Location working ✅");
			// Thread.sleep(2000);
			// } else {
			// System.out.println("Location permission not displayed ❌");
			// }
			// } else {
			// System.out.println("Notification permission not displayed ❌");
			// }
			Thread.sleep(2000);
			// Check if location permission dialog is displayed

			// Try to find and click the allow button by ID first
			if (locationPermissionAllowID.isDisplayed()) {
				locationPermissionAllowID.click();
				logger.info("Location permission allowed via ID ✅");
			}
			// If ID approach fails, try using XPath
			else if (locationPermissionAllowXpath.isDisplayed()) {
				locationPermissionAllowXpath.click();
				logger.info("Location permission allowed via XPath ✅");
			} else {
				logger.error("Location permission dialog found but couldn't find allow button ⚠️");
			}

		} catch (Exception e) {
			logger.error("Error: " + e.getMessage());
			Assert.fail("Location permission failed " + e);
		}
	}

	public void LoginCheck() {
		HomeWait();
		logger.info("Login successfully ✅");
	}

	// Gender filter
	public void GenderFilter(String gender) {
		try {
			if (genderAll.isDisplayed()) {
				ClickXp("//android.widget.Button[@resource-id=\"com.sot.bizup.debug:id/mtTop" + gender + "\"]");
				logger.info(gender + " filter set ✅");
			}
		} catch (Exception e) {
			logger.error("Gender filter failed " + e.getMessage());
			Assert.fail("Gender filter failed " + e);
		}
	}

	// Product Select
	public void HomeProductSelect(String product) {
		try {
			if (productMore.isDisplayed()) {
				productMore.click();
				ClickXp("//android.widget.TextView[@resource-id=\"com.sot.bizup.debug:id/mtFilterName\" and @text=\""
						+ product + "\"]");
				productApply.click();
				// HomeWait();
				logger.info(product + " selected ✅");
			}
		} catch (Exception e) {
			logger.error("Product filter failed " + e.getMessage());
			Assert.fail("Product filter failed " + e);
		}
	}

	// Price Select
	public void HomePriceSelect(String price) {
		try {
			if (priceFilter.isDisplayed()) {
				priceFilter.click();
				ClickXp("//android.widget.Button[@text=\"" + price + "\"]");
				// HomeWait();
				logger.info("Price selected ✅");
			}
		} catch (Exception e) {
			logger.error("Price filter failed ❌" + e);
			Assert.fail("Price filter failed ❌" + e);
		}
	}

	// City Select
	public void HomeCitySelect(int index) {
		try {
			if (cityFilter.isDisplayed()) {
				cityFilter.click();
				citySelect.get(index).click();
				// HomeWait();
				logger.info("City selected ✅");
			}
		} catch (Exception e) {
			logger.error("City filter failed ❌" + e);
			Assert.fail("City filter failed ❌" + e);
		}
	}

	// Clear Filter
	public void HomeClearFilters() {
		By cityFiltercheck = By.id("com.sot.bizup.debug:id/mbCity");

		try {
			// HomeWait();
			genderAll.click();
			// HomeWait();
			productMore.click();
			clear.click();

			if (driver.findElements(cityFiltercheck).size() > 0) {
				driver.findElement(cityFiltercheck).click();
				clear.click();
			}
			// HomeWait();
			logger.info("All Filters are Clear ✅");
		} catch (Exception e) {
			logger.error("Filters are not clear ❌" + e);
			Assert.fail("Filters are not clear ❌" + e);
		}
	}

	// Save page
	public void Save() {
		save.click();
	}

	// Profile page
	public void Profile() {
		profle.click();
	}

	// Banner click
	public void Banner() {
		banner.click();
	}

	// Home tab
	public void HomeTab() {
		homeTab.click();
	}

	// Search tab
	public void SearchBar() {
		searchBar.click();
	}

	// Seller Journey
	public void SellerPresentCheck(String seller) throws InterruptedException {
		try {
			RestartApp();
			ScrollEle("Keep watching your sellers");
			By FindSeller = By
					.xpath("//android.widget.TextView[@resource-id=\"com.sot.bizup.debug:id/mtSellerName\" and @text=\""
							+ seller + "\"]");
			if (driver.findElements(FindSeller).size() > 0) {
				logger.info("Seller " + seller + " is present in the Seller Journey section ✅");
				ClickXp("//android.widget.TextView[@resource-id=\"com.sot.bizup.debug:id/mtSellerName\" and @text=\""
						+ seller
						+ "\"]");
				shortestEnquiry();
				RestartApp();
			}
		} catch (Exception e) {
			logger.error("Seller Present Check " + e);
			Assert.fail("Seller Present Check " + e);
		}
	}

	// Seller Journey
	public void sellerRemoveCheck(String seller) {
		try {
			ScrollEle("Keep watching your sellers");
			By FindSeller = By
					.xpath("//android.widget.TextView[@resource-id=\"com.sot.bizup.debug:id/mtSellerName\" and @text=\""
							+ seller + "\"]");
			if (driver.findElements(FindSeller).size() > 0) {
				logger.error("Seller " + seller + " is not removed from the section after doing Enquiry ❌");
				Assert.fail("Seller " + seller + " is not removed from the section after doing Enquiry ❌");
			} else {
				logger.info("Seller " + seller + " is remove from the section after doing Enquiry ✅");
			}
		} catch (Exception e) {
			logger.error("seller Remove failed " + e);
			Assert.fail("seller Remove failed " + e);
		}
	}

	// Seller Recommendation
	public void SellerRec(String product) {
		ScrollEle("Suggestion`s");

		String prod = suggestionTitle.getText();

		if (product == prod) {

		}

	}

	// Filter Reset message
	public void ResetMsg() {
		// waitUntilText(resetResult, "No Result Found");
		if (resetResult.isDisplayed()) {
			String resetMsg = resetResult.getText();
			String resetBtnMsg = resetBtn.getText();
			logger.info("Reset Message is " + resetMsg + " " + resetBtnMsg);
		} else {
			logger.error("Reset Message is not Displayed ❌");
			Assert.fail("Reset Message is not Displayed ❌");
		}
	}

	public void CartButton() {
		if (cartButton.isDisplayed()) {
			cartButton.click();
			logger.info("Cart Button clicked from Homepage ✅");
		} else {
			logger.error("Cart Button is not displayed ❌");
			Assert.fail("Cart Button is not displayed ❌");
		}
	}

	public void OrderTab() {
		if (orderTab.isDisplayed()) {
			orderTab.click();
			logger.info("Order tab clicked ✅");
		} else {
			logger.error("Order tab is not displayed ❌");
			Assert.fail("Order tab is not displayed ❌");
		}
	}

	public void OrderTabCartButton() {
		if (orderTabCartButton.isDisplayed()) {
			orderTabCartButton.click();
			logger.info("Order tab cart button clicked ✅");
		} else {
			logger.error("Order tab cart button is not displayed ❌");
			Assert.fail("Order tab cart button is not displayed ❌");
		}
	}

}
```

### `src/main/java/buyer/pageObjects/LoginPage.java`

_150 lines_

```java
// LoginPage.java
package buyer.pageObjects;

import java.util.Random;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.PageFactory;
import org.testng.Assert;

import io.appium.java_client.android.AndroidDriver;
import io.appium.java_client.pagefactory.AndroidFindBy;
import io.appium.java_client.pagefactory.AppiumFieldDecorator;

public class LoginPage extends HomePage {

	private static final Logger logger = LogManager.getLogger(LoginPage.class); // Logger instance

	static {
		// Force log4j2 to initialize at class load time
		System.setProperty("log4j2.debug", "true");
		// logger.info("LoginPage class initialized ✅");
	}

	private final AndroidDriver driver;
	private static final String APK_PATH = "C:\\Users\\lenovo\\eclipse-workspace\\bizup\\src\\test\\java\\resources\\Bizup-3.0.1-debug(148).apk";
	private static final String APP_PACKAGE = "com.sot.bizup.debug";

	@AndroidFindBy(id = "com.sot.bizup.debug:id/ivHindiBg")
	private WebElement hindi;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/tvEnglish")
	private WebElement english;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mbContinue")
	private WebElement continueBtn;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/tvTitle")
	private WebElement loginTitle;

	@AndroidFindBy(id = "com.truecaller:id/tv_continueWithDifferentNumber")
	private WebElement trueCaller;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/etMobileNo")
	private WebElement mobileNumber;

	public LoginPage(AndroidDriver driver) {
		super(driver);
		this.driver = driver;
		PageFactory.initElements(new AppiumFieldDecorator(driver), this);
	}

	public void LoginLang() {
		String expectedTextEng = "Unleash your potential";
		String expectedTextHindi = "सफलता की ओर आगे बढे";
		String currentText = loginTitle.getText();

		try {
			if (currentText.equals(expectedTextEng)) {
				logger.info("English Language implemented in login page ✅");
				logger.info("Text:- " + currentText);
			} else if (currentText.equals(expectedTextHindi)) {
				logger.info("Text:- " + currentText);
				logger.info("Hindi Language implemented in login page ✅");
			}
		} catch (Exception e) {
			logger.error("Language not implemented in login page ❌");
			Assert.fail("Language not implemented in login page ❌" + e);
		}

	}

	public LoginPage setMobileNumber(String number) {
		try {
			handleTrueCaller();
			mobileNumber.sendKeys(number);
			logger.info(number + " Mobile number set successfully ✅");

		} catch (Exception e) {
			logger.error("Failed to set mobile number: " + e.getMessage());
			throw new RuntimeException("Mobile number setup failed", e);
		}
		return this;
	}

	private void handleTrueCaller() {
		By trueCallerLocator = By.id("com.truecaller:id/tv_continueWithDifferentNumber");
		if (driver.findElements(trueCallerLocator).size() > 0) {
			driver.findElement(trueCallerLocator).click();
			logger.info("TrueCaller handled ✅");
		} else {
			logger.error("TrueCaller not enabled on device ❌");
		}
	}

	public LoginPage SelectLanguage() {
		try {
			By langTitle = By.id("com.sot.bizup.debug:id/tvChooseLanguage");
			if (driver.findElements(langTitle).size() > 0) {
				String language = english.getText();
				english.click();
				logger.info(language + " Language selected successfully ✅");
				continueBtn.click();
				logger.info("Continue Button clicked ✅");

			}
		} catch (Exception e) {
			logger.error("Language selection failed: " + e.getMessage());
			Assert.fail("Language selection failed", e);
		}
		return this;
	}

	public LoginPage Install() {
		try {
			if (!driver.isAppInstalled(APP_PACKAGE)) {
				driver.installApp(APK_PATH);
				logger.info("App installed successfully ✅");
			} else {
				logger.info("App already installed ✅");
				clearAppData();
			}
		} catch (Exception e) {
			logger.error("Installation failed: " + e.getMessage());
			Assert.fail("App installation failed", e);
		}
		return this;
	}

	public LoginPage Login() {
		try {
			String randomNumber = generateRandomPhoneNumber();
			return setMobileNumber(randomNumber);
		} catch (Exception e) {
			logger.error("Login failed: " + e.getMessage());
			Assert.fail("Login process failed", e);
		}
		return null;
	}

	private String generateRandomPhoneNumber() {
		Random rand = new Random();
		StringBuilder phoneNumber = new StringBuilder("11");
		for (int i = 0; i < 8; i++) {
			phoneNumber.append(rand.nextInt(10));
		}
		return phoneNumber.toString();
	}
}
```

### `src/main/java/buyer/pageObjects/ProfilePage.java`

_203 lines_

```java
package buyer.pageObjects;

import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.PageFactory;
import org.testng.Assert;

import buyer.utils.AndroidUtils;
import io.appium.java_client.android.AndroidDriver;
import io.appium.java_client.pagefactory.AndroidFindBy;
import io.appium.java_client.pagefactory.AppiumFieldDecorator;

public class ProfilePage extends AndroidUtils {

	private static final Logger logger = LogManager.getLogger(ProfilePage.class); // Logger instance

	static {
		// Force log4j2 to initialize at class load time
		System.setProperty("log4j2.debug", "true");
		// logger.info("ProfilePage class initialized ✅");
	}

	AndroidDriver driver;

	public ProfilePage(AndroidDriver driver) {
		super(driver);
		this.driver = driver;
		PageFactory.initElements(new AppiumFieldDecorator(driver), this);
	}

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mtProfile")
	private WebElement profile;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/tvEditProfile")
	private WebElement editProfile;

	@AndroidFindBy(xpath = "//android.widget.TextView[@text=\"Refer\"]")
	private WebElement refer;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/ivSetting")
	private WebElement setting;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/llVideo")
	private WebElement myVideos;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/etName")
	private WebElement editName;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/etBizName")
	private WebElement editBussName;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/etCity")
	private WebElement editCity;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/btnNext")
	private WebElement nextBtn;

	@AndroidFindBy(xpath = "(//android.widget.CheckBox[@resource-id=\"com.sot.bizup.debug:id/checkBox\"])")
	private List<WebElement> categorySelect;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/btnFinish")
	private WebElement save;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/btnChat")
	private WebElement referShare;

	@AndroidFindBy(xpath = "//android.widget.TextView[@resource-id=\"com.sot.bizup.debug:id/text1\" and @text=\"FAQs\"]")
	private WebElement faq;

	@AndroidFindBy(xpath = "//android.widget.TextView[@resource-id=\"com.sot.bizup.debug:id/text1\" and @text=\"About Us\"]")
	private WebElement about;

	@AndroidFindBy(xpath = "//android.widget.TextView[@resource-id=\"com.sot.bizup.debug:id/text1\" and @text=\"Support\"]")
	private WebElement support;

	@AndroidFindBy(xpath = "//android.widget.TextView[@resource-id=\"com.sot.bizup.debug:id/text1\" and @text=\"Terms & Conditions\"]")
	private WebElement terms;

	@AndroidFindBy(xpath = "//android.widget.TextView[@resource-id=\"com.sot.bizup.debug:id/text1\" and @text=\"Privacy Policy\"]")
	private WebElement privacy;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/btnRedirect")
	private WebElement videoUploadSupport;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/tvYourName")
	private WebElement cName;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/tvCity")
	private WebElement cCity;

	public void Profile() {
		try {
			if (profile.isDisplayed()) {
				profile.click();
				logger.info("Landed Profile Page ✅");
			}
		} catch (Exception e) {
			logger.error("Profile icon missing " + e);
			Assert.fail("Profile icon missing ", e);
		}

	}

	public void ProfileWait() {
		By profileLocator = By.id("com.sot.bizup.debug:id/tvYourProfile");
		if (waitForElement(profileLocator)) {
			WebElement profile = driver.findElement(profileLocator);
			waitUntilText(profile, "Your Profile,");
		}
	}

	public void EditProfile(String name, String bizname, String city) {
		try {
			if (editProfile.isDisplayed()) {
				editProfile.click();
				editName.sendKeys(name);
				editBussName.sendKeys(bizname);
				editCity.sendKeys(city);
				nextBtn.click();

				CategoryEdit();

				String Name = cName.getText();
				String City = cCity.getText();

				if (Name.equals(name) && City.equals(city)) {
					logger.info("Name: " + name + ", " + "Business Name: " + bizname + ", " + "City: " + city);
					logger.info("Profile Edit success ✅");
				}
			}
		} catch (Exception e) {
			logger.error("Profile edit failed " + e);
			Assert.fail("Profile edit failed ", e);
		}
	}

	public void CategoryEdit() {
		try {
			if (save.isDisplayed()) {
				categorySelect.get(1).click();
				categorySelect.get(2).click();
				categorySelect.get(3).click();
				save.click();
			}
		} catch (Exception e) {
			logger.error("Category edit failed " + e);
			Assert.fail("Category edit failed ", e);
		}
	}

	public void Refer() {
		try {
			if (refer.isDisplayed()) {
				refer.click();
//				referShare.click();
//				Back();
				Back();
				logger.info("Refer success ✅");
			}
		} catch (Exception e) {
			logger.error("Refer failed " + e);
			Assert.fail("Refer failed ", e);
		}
	}

	public void Setting() {
		try {
			if (setting.isDisplayed()) {
				setting.click();
				faq.click();
				Back();
				about.click();
				Back();
				Back();
				logger.info("Setting checked ✅");
			}
		} catch (Exception e) {
			logger.error("Setting failed " + e);
			Assert.fail("Setting failed ", e);
		}
	}

	public void MyVideo() {
		try {
			if (setting.isDisplayed()) {
				myVideos.click();
//				videoUploadSupport.click();
//				Back();
//				Back();
				Back();
				logger.info("MyVideo checked ✅");
			}
		} catch (Exception e) {
			logger.error("MyVideo failed " + e);
			Assert.fail("MyVideo failed ", e);
		}
	}

}
```

### `src/main/java/buyer/pageObjects/SearchPage.java`

_183 lines_

```java
package buyer.pageObjects;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.PageFactory;
import org.testng.Assert;

import io.appium.java_client.android.AndroidDriver;
import io.appium.java_client.pagefactory.AndroidFindBy;
import io.appium.java_client.pagefactory.AppiumFieldDecorator;

public class SearchPage extends HomePage {

	private static final Logger logger = LogManager.getLogger(SearchPage.class); // Logger instance

	static {
		// Force log4j2 to initialize at class load time
		System.setProperty("log4j2.debug", "true");
		// logger.info("SearchPage class initialized ✅");
	}

	AndroidDriver driver;

	public SearchPage(AndroidDriver driver)

	{
		super(driver);
		this.driver = driver;
		PageFactory.initElements(new AppiumFieldDecorator(driver), this);
	}

	@AndroidFindBy(xpath = "//android.widget.Button[@resource-id=\"com.sot.bizup.debug:id/mbSearch\"]")
	private WebElement SearchIcon;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/search_src_text")
	private WebElement searchInputType;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mtClear")
	private WebElement clearResult;

	@AndroidFindBy(xpath = "//android.widget.TextView[@resource-id=\"com.sot.bizup.debug:id/tabText\" and @text=\"Videos (99+)\"]")
	private WebElement videoTab;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mbGood")
	private WebElement sampleDekhe;

	@AndroidFindBy(xpath = "(//android.widget.ImageView[@resource-id=\"com.sot.bizup.debug:id/ivThumbnail\"])[1]")
	private WebElement playVideo;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mbGood")
	private WebElement videoLikeButton;

	@AndroidFindBy(xpath = "//android.widget.TextView[@resource-id=\"com.sot.bizup.debug:id/tabText\" and @text=\"Samples\"]")
	private WebElement sampleTab;

	@AndroidFindBy(xpath = "(//android.widget.TextView[@resource-id=\"com.sot.bizup.debug:id/mtOrder\"])[1]")
	private WebElement sampleOrder;

	@AndroidFindBy(xpath = "//android.widget.TextView[@resource-id=\"com.sot.bizup.debug:id/tabText\" and @text=\"Sellers\"]")
	private WebElement sellerTab;

	@AndroidFindBy(xpath = "(//android.view.ViewGroup[@resource-id=\"com.sot.bizup.debug:id/clItem\"])[1]")
	private WebElement sellerCard;

	@AndroidFindBy(xpath = "(//android.widget.Button[@resource-id=\"com.sot.bizup.debug:id/mbExploreCatalog\"])[1]")
	private WebElement exploreCatalog;

	public void SearchWait() {
		By searchResultText = By.id("com.sot.bizup.debug:id/mtTitle");
		waitForElement(searchResultText);
	}

	public void SearchProduct(String product) {
		try {
			if (SearchIcon.isDisplayed()) {
				SearchIcon.click();
				searchInputType.sendKeys(product);
				driver.hideKeyboard();
				logger.info("Sucessfully Searched " + product + " ✅");
			}
		} catch (Exception e) {
			logger.error(product + " searched failed" + e);
			Assert.fail(product + " Product searched failed" + e);
		}

		// String resultsSearch =
		// driver.findElement(By.id("com.sot.bizup.debug:id/mtTitle")).getText();
//		Assert.assertEquals("Showing results for \"" + product + "\"", resultsSearch);
	}

	public void ClearResult() {
		clearResult.click();
		logger.info("Result cleared ✅");
	}

	public void PlayVideo() {
		playVideo.click();
		logger.info("Video Played ✅");
	}

	public void VideoLikeButton() {
		videoLikeButton.click();
	}

	public void VideoTab() throws InterruptedException {
		if (videoTab.isDisplayed()) {
			videoTab.click();
			SearchWait();
			logger.info("Landed on Video Tab ✅");
		}

	}

	public void SampleTab() throws InterruptedException {
		if (sampleTab.isDisplayed()) {
			sampleTab.click();
			SearchWait();
			logger.info("Landed on Sample Tab ✅");
		}
	}

	public void SellerTab() throws InterruptedException {
		if (sellerTab.isDisplayed()) {
			sellerTab.click();
			logger.info("Landed on Seller Tab ✅");
		}
	}

//	public void VideoTabEnq() throws InterruptedException {
//		try {
//			playVideo.click();
//			videoLikeButton.click();
//			shortSellerEnquiry();
//			Back();
//			Back();
//			Back();
//			Back();
//		} catch (Exception e) {
// logger.error("Video Search Enquiry failed" + e);
//		}
//
//	}

	public void SampleToCollection() throws InterruptedException {
		try {
			sampleOrder.click();
			Thread.sleep(3000);
			logger.info("Clicked on Order button ✅");
		} catch (Exception e) {
			logger.error("Sample Search Enquiry failed" + e);
			Assert.fail("Sample Search Enquiry failed" + e);
		}
	}

	public void SellerCard() {
		try {
			if (sellerCard.isDisplayed()) {
				sellerCard.click();
				logger.info("Seller Card Clicked ✅");
			}
		} catch (Exception e) {
			logger.error("Seller Card failed" + e);
			Assert.fail("Seller Card failed" + e);
		}
	}

	public void SellerEnquiry() throws InterruptedException {
		try {
			shortSellerEnquiry();
			logger.info("Seller Search Enquiry working ✅");
		} catch (Exception e) {
			logger.error("Seller Search Enquiry failed" + e);
			Assert.fail("Seller Search Enquiry failed" + e);
		}
	}

	public void NavSeller() {
		ClickId("com.sot.bizup.debug:id/tvViewCatalog");
	}

}
```

### `src/main/java/buyer/pageObjects/SellerPage.java`

_193 lines_

```java
package buyer.pageObjects;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.PageFactory;
import org.testng.Assert;

import io.appium.java_client.AppiumBy;
import io.appium.java_client.android.AndroidDriver;
import io.appium.java_client.pagefactory.AndroidFindBy;
import io.appium.java_client.pagefactory.AppiumFieldDecorator;

public class SellerPage extends VideoPage {

	private static final Logger logger = LogManager.getLogger(SellerPage.class); // Logger instance

	static {
		// Force log4j2 to initialize at class load time
		System.setProperty("log4j2.debug", "true");
		// logger.info("SellerPage class initialized ✅");
	}

	AndroidDriver driver;

	public SellerPage(AndroidDriver driver)

	{
		super(driver);
		this.driver = driver;
		PageFactory.initElements(new AppiumFieldDecorator(driver), this);
	}

	@AndroidFindBy(xpath = "//android.widget.ImageView[@resource-id=\"com.sot.bizup.debug:id/ivDealsCoachmarkText\"]")
	private WebElement dealCoachmark;

	@AndroidFindBy(xpath = "/hierarchy/android.widget.FrameLayout/android.view.ViewGroup/android.widget.ImageView")
	private WebElement saveCoachmark;

	@AndroidFindBy(xpath = "//android.widget.ImageView[@resource-id=\"com.sot.bizup.debug:id/ivDealsCoachmarkText\"]")
	private WebElement superCoachmark;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mtSellerName")
	private WebElement sellerName;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mbSave")
	private WebElement saveButton;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mbDealKare")
	private WebElement smallBaatKareBtn;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/ivSuperProfileBadge")
	private WebElement superSellerIcon;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/ivSuperSellerline")
	private WebElement superSellerLine;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mtSellerVideos")
	private WebElement VideoTab;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mtSellerCatalog")
	private WebElement CatalogTab;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mtSellerAboutStroke")
	private WebElement InfoTab;

	@AndroidFindBy(xpath = "(//android.widget.Button[@resource-id=\"com.sot.bizup.debug:id/mbShortlist\"])[1]")
	private WebElement Catalog1stItemShortlist;

	@AndroidFindBy(xpath = "(//android.widget.Button[@resource-id=\"com.sot.bizup.debug:id/mbShortlist\"])[2]")
	private WebElement Catalog2ndItemShortlist;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/ivBackBg")
	private WebElement BackButton;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mbChat")
	private WebElement VideoBaatKareButton;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mbPlaceOrder")
	private WebElement baatKareButton;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mbPositive")
	private WebElement EnquiryActiQue;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mbButton")
	private WebElement SkipEnqVideo;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/gpSelectedItems")
	private WebElement gpSelectedItems;

	public void SellerPageCoachMark() {

		By coachmark = By
				.xpath("//android.widget.ImageView[@resource-id=\"com.sot.bizup.debug:id/ivDealsCoachmarkText\"]");

		if (driver.findElements(coachmark).size() > 0) {
			driver.findElement(coachmark).click();
			logger.info("Coachmark Displayed ✅");
		} else {
			logger.error("No coachmark is displayed ❌");
		}

	}

	public void SmallBaatKareBtn() {
		if (smallBaatKareBtn.isDisplayed()) {
			smallBaatKareBtn.click();
		} else {
			logger.error("Not redirect to seller page ❌");
			Assert.fail("Condition failed, marking test as failed ❌");
		}
	}

	public void SellerPageWait() {
		By sellerPageLocator = By.id("com.sot.bizup.debug:id/mbDealKare");
		if (waitForElement(sellerPageLocator)) {
			WebElement sellerPage = driver.findElement(sellerPageLocator);
			waitUntilText(sellerPage, "Chat");
		}
	}

	public void VideoToSellerPage() throws InterruptedException {
		ClickId("com.sot.bizup.debug:id/mbGood");
		SellerPageWait();
		logger.info("Landed on the Seller page ✅");
	}

	public void VideoTabClick() {
		VideoTab.click();
		VideoTab.click();
	}

	public void CatalogTabClick() {
		CatalogTab.click();
	}

	public void InfoTabClick() {
		InfoTab.click();
	}

	public void VideoBaatKare() {
		VideoBaatKareButton.click();
	}

	public void BaatKareButton() throws InterruptedException {
		baatKareButton.click();
		Thread.sleep(3000);
	}

	public void CatalogSelect() {
		if (Catalog1stItemShortlist.isDisplayed()) {
			Catalog1stItemShortlist.click();
			Catalog2ndItemShortlist.click();
			logger.info("Catalog selected ✅");
		} else {
			logger.error("Catalog not selected ❌");
		}

	}

	public void ProdFilterSelect() {
		driver.findElements(AppiumBy.className("android.widget.TextView")).get(1).click();
	}

	public void EnquiryActivationQue() {
		EnquiryActiQue.click();
	}

	public void SkipEnquiryVideo() {
		SkipEnqVideo.click();
	}

//	public void HomeToSeller() throws InterruptedException {
//
//		String VSeller = HomeToCollection();
//		String seller = sellerName.getText();
//
//		if (VSeller.equals(seller)) {
// logger.info("Seller matched " + seller + "✅");
//		} else {
// logger.error("Seller name not match ❌");
//		}
//	}

	// Last catalog select message
	public void LastCatalogMsg() {
		Back();
		SampleDekhe();
		gpSelectedItems.isDisplayed();
	}

}
```

### `src/main/java/buyer/pageObjects/VideoPage.java`

_228 lines_

```java
package buyer.pageObjects;

import java.util.List;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.PageFactory;
import org.testng.Assert;

import buyer.utils.AndroidUtils;
import io.appium.java_client.android.AndroidDriver;
import io.appium.java_client.pagefactory.AndroidFindBy;
import io.appium.java_client.pagefactory.AppiumFieldDecorator;

public class VideoPage extends AndroidUtils {

	private static final Logger logger = LogManager.getLogger(VideoPage.class); // Logger instance

	static {
		// Force log4j2 to initialize at class load time
		System.setProperty("log4j2.debug", "true");
		// logger.info("VideoPage class initialized ✅");
	}

	AndroidDriver driver;

	public VideoPage(AndroidDriver driver) {
		super(driver);
		this.driver = driver;
		PageFactory.initElements(new AppiumFieldDecorator(driver), this);
	}

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mbProductTag")
	private WebElement productFilter;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mbDone")
	private WebElement productApply;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mbPriceRangeText")
	private WebElement priceFilter;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mbMarketText")
	private WebElement cityFilter;

	@AndroidFindBy(xpath = "(//android.widget.ImageView[@resource-id=\"com.sot.bizup.debug:id/ivSelected\"])")
	private List<WebElement> citySelect;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/tvClear")
	private WebElement clear;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/tvNoResult")
	private WebElement resetResult;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mtChangeFilter")
	private WebElement resetBtn;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mtSellerNameD")
	private WebElement sellerName;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/ivSavedSeller")
	private WebElement saveIcon;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mbGood")
	private WebElement sampleDekhe;

	@AndroidFindBy(id = "com.sot.bizup.debug:id/mbNotGood")
	private WebElement nextVideo;

	public void SampleDekhe() {
		sampleDekhe.click();
	}

	public void NextVideo() {
		nextVideo.click();
	}

	// Product Select
	public void VideoProductSelect(String prod1, String prod2) {
		try {

			By ProdEng = By
					.xpath("//android.widget.TextView[@resource-id=\"com.sot.bizup.debug:id/mtFilterName\" and @text=\""
							+ prod1 + "\"]");
			By ProdHin = By
					.xpath("//android.widget.TextView[@resource-id=\"com.sot.bizup.debug:id/mtFilterName\" and @text=\""
							+ prod2 + "\"]");

			if (productFilter.isDisplayed()) {
				productFilter.click();
				if (driver.findElements(ProdEng).size() > 0) {
					ClickXp("//android.widget.TextView[@resource-id=\"com.sot.bizup.debug:id/mtFilterName\" and @text=\""
							+ prod1 + "\"]");
					productApply.click();
//					VideoWait();
logger.info(prod1 + " Product selected ✅");
				} else if (driver.findElements(ProdHin).size() > 0) {
					ClickXp("//android.widget.TextView[@resource-id=\"com.sot.bizup.debug:id/mtFilterName\" and @text=\""
							+ prod2 + "\"]");
					productApply.click();
//					VideoWait();
logger.info(prod2 + " Product selected ✅");
				}
			}
		} catch (Exception e) {
			logger.error("Product filter failed " + e);
			Assert.fail("Product filter failed " + e);
		}
	}

	// Price Select
	public void VideoPriceSelect(String price) {
		try {
			if (priceFilter.isDisplayed()) {
				priceFilter.click();
				ClickXp("//android.widget.Button[@text=\"" + price + "\"]");
//				VideoWait();
logger.info(price + " Price selected ✅");
			}
		} catch (Exception e) {
			logger.error("Price filter failed ❌" + e);
			Assert.fail("Price filter failed ❌" + e);
		}
	}

	// City Select
	public void VideoCitySelect(int index) {
		try {
			if (cityFilter.isDisplayed()) {
				cityFilter.click();
				citySelect.get(index).click();
				VideoWait();
				logger.info("City selected ✅");
			}
		} catch (Exception e) {
			logger.error("City filter failed ❌" + e);
			Assert.fail("City filter failed ❌" + e);
		}
	}

	// Clear Filter
	public void VideoClearFilters() {

		By cityFilterVideocheck = By.id("com.sot.bizup.debug:id/mbMarketText");
		try {
//			VideoWait();
			productFilter.click();
			clear.click();
//			VideoWait();
			priceFilter.click();
			clear.click();

			if (driver.findElements(cityFilterVideocheck).size() > 0) {
				driver.findElement(cityFilterVideocheck).click();
				clear.click();
			}
//			VideoWait();
logger.info("All Filters are Clear ✅");
		} catch (Exception e) {
			logger.error("Filters are not clear ❌");
			Assert.fail("Filters are not clear ❌");
		}
	}

	// -------------- Old video check --------------
	public String VideoCheck() {
		String videoSeller = "";

		By saveIcon = By.id("com.sot.bizup.debug:id/ivSavedSeller");

		boolean isSaveIconPresent = driver.findElements(saveIcon).size() > 0;

		while (isSaveIconPresent) {
			if (isSaveIconPresent) {
				nextVideo.click();
			}
		}
		videoSeller = sellerName.getText();
		sampleDekhe.click();
		logger.info("VideoFeed Save Icon Checked ✅");

		return videoSeller;

	}

	// Video Save Check
	public void VideoSaveCheck() {
		By saveIcon = By.id("com.sot.bizup.debug:id/ivSavedSeller");
		boolean isSaveIconPresent = driver.findElements(saveIcon).size() > 0;

		if (sampleDekhe.isDisplayed()) {
			logger.info("Landed on VideoFeed Page ✅");
			if (isSaveIconPresent) {
				logger.info("Video Save Icon Present ✅");
				Back();
			} else {
				logger.error("Video Save Icon not Present ❌");
			}
		} else {
			logger.error("Not landed on VideoFeed Page ❌");
		}
	}

	// Filter Reset message
	public void ResetMsg() {
		if (resetResult.isDisplayed()) {
			String resetMsg = resetResult.getText();
			String resetBtnMsg = resetBtn.getText();
			logger.info("Reset Message is " + resetMsg + " " + resetBtnMsg);
		} else {
			logger.error("Reset Message is not Displayed ❌");
			Assert.fail("Reset Message is not Displayed ❌");
		}
	}

	// Seller Recommendation
	public void RecomProdEnq(int num) throws InterruptedException {
		for (int i = 0; i <= num; i++) {
			SampleDekhe();
			CatalogEnquiry();
			Back();
			Back();
			NextVideo();
		}

	}

}
```

### `src/main/java/buyer/resources/data.properties`

_18 lines_

```properties
ipAddress=127.0.0.1
port=4723
Device1="samsung SM-E146B";
Device2="Xiaomi Redmi Y1";
Devise3="samsung SM-S711B";
EMAIL_USERNAME=<REDACTED>
EMAIL_PASSWORD=<REDACTED>


# Prod BrowserStack Credential
#  BROWSERSTACK_EMAIL=ratoma7076@boyaga.com
#  BROWSERSTACK_BUILD_ID=88bbcb564432b1ae98c785ed2e23378cc4031cd0


# Local BrowserStack Credential
BROWSERSTACK_EMAIL=pobiw87719@iotrama.com
BROWSERSTACK_BUILD_ID=a1a257cf117624f1fb6ffaa01d070cecac1c3e7e

```

### `src/main/java/buyer/utils/AndroidUtils.java`

_679 lines_

```java
// AndroidUtils.java
package buyer.utils;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import java.time.Duration;
import java.util.Collections;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.interactions.PointerInput;
import org.openqa.selenium.interactions.Sequence;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;

import com.google.common.collect.ImmutableMap;

import io.appium.java_client.AppiumBy;
import io.appium.java_client.android.AndroidDriver;
import io.appium.java_client.android.nativekey.AndroidKey;
import io.appium.java_client.android.nativekey.KeyEvent;

public class AndroidUtils {

	private static final Logger logger = LogManager.getLogger(AndroidUtils.class); // Logger instance

	static {
		// Force log4j2 to initialize at class load time
		System.setProperty("log4j2.debug", "true");
		// logger.info("AndroidUtils class initialized ✅");
	}

	protected final AndroidDriver driver;
	private static final String APP_PACKAGE = "com.sot.bizup.debug";
	private static final Duration DEFAULT_WAIT = Duration.ofSeconds(10);

	public AndroidUtils(AndroidDriver driver) {
		this.driver = driver;
	}

	public void launchApp() {
		try {
			driver.activateApp(APP_PACKAGE);
			Thread.sleep(DEFAULT_WAIT.toMillis());
			logger.info("App Launched ✅");
		} catch (Exception e) {
			logger.error("App Launch Failed ❌: " + e.getMessage());
			throw new RuntimeException("Failed to launch app", e);
		}

	}

	public void RestartApp() {
		try {
			driver.terminateApp(APP_PACKAGE);
			driver.activateApp(APP_PACKAGE);
			Thread.sleep(DEFAULT_WAIT.toMillis());
			logger.info("App Restarted ✅");

		} catch (Exception e) {
			logger.error("App Restart Failed ❌: " + e.getMessage());
			throw new RuntimeException("Failed to restart app", e);
		}

	}

	protected void waitForStability() {
		try {
			Thread.sleep(2000); // Base stability wait
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	// Back Method
	public void Back() {
		driver.pressKey(new KeyEvent(AndroidKey.BACK));
	}

	// Enter Method
	public void Enter() {
		driver.pressKey(new KeyEvent(AndroidKey.ENTER));
	}

	// Clear App Data Method
	public void clearAppData() {
		String appPackage = "com.sot.bizup.debug";
		ProcessBuilder processBuilder = new ProcessBuilder("adb", "shell", "pm", "clear", appPackage);

		try {
			Process process = processBuilder.start();
			int exitCode = process.waitFor();

			if (exitCode == 0) {
				logger.info("App Data Cleared ✅");
			} else {
				logger.error("App Data Not Cleared ❌");
			}
		} catch (Exception e) {
			logger.error("App Data Not Cleared ❌");
			e.printStackTrace();
		}
	}

	// Click method for ID
	public void ClickId(String element) {
		driver.findElement(By.id(element)).click();
	}

	// Click method for xpath
	public void ClickXp(String element) {
		driver.findElement(By.xpath(element)).click();
	}

	public String GetText(WebElement element) {
		String text = element.getText();
		logger.info("Text is :- " + text);
		return text;
	}

	// Send message in the chat
	public void SendKey(String message) throws InterruptedException {
		driver.findElement(By.xpath("//android.widget.EditText")).sendKeys(message);
		ClickXp("//android.widget.Button[@text=\"\"]");
		driver.hideKeyboard();
		Thread.sleep(4000);
	}

	public boolean waitForElement(By locator) {
		try {
			WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(30));
			wait.until(ExpectedConditions.visibilityOfElementLocated(locator));
			// logger.info("Element found: " + locator);
			return true; // Element is visible
		} catch (Exception e) { // Catch any exception, including TimeoutException
			logger.error("Element not found within 30 seconds: " + locator);
			return false; // Element is not visible
		}
	}

	public boolean waitUntilText(WebElement element, String expectedText) {
		try {
			WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(30));
			wait.until(ExpectedConditions.textToBePresentInElement(element, expectedText));
			// logger.info("Text found: " + expectedText);
			return true;
		} catch (Exception e) {
			logger.error("Expected text not found within 30 seconds: " + expectedText);
			return false;
		}
	}

	// Method to perform pull-down refresh
	public void pullToRefresh() {
		int screenWidth = driver.manage().window().getSize().width;
		int screenHeight = driver.manage().window().getSize().height;

		int startX = screenWidth / 2;
		int startY = (int) (screenHeight * 0.8); // Start from 80% height
		int endY = (int) (screenHeight * 0.2); // End at 20% height

		// Creating touch action using W3C actions
		PointerInput finger = new PointerInput(PointerInput.Kind.TOUCH, "finger1");
		Sequence swipe = new Sequence(finger, 1);

		// Move finger to start position
		swipe.addAction(finger.createPointerMove(Duration.ofMillis(0), PointerInput.Origin.viewport(), startX, startY));
		// Press down
		swipe.addAction(finger.createPointerDown(PointerInput.MouseButton.LEFT.asArg()));
		// Move to end position (swipe action)
		swipe.addAction(
				finger.createPointerMove(Duration.ofMillis(1000), PointerInput.Origin.viewport(), startX, endY));
		// Release
		swipe.addAction(finger.createPointerUp(PointerInput.MouseButton.LEFT.asArg()));

		driver.perform(Collections.singletonList(swipe));
		logger.info("Pull-to-refresh gesture performed.");
	}

	// Main method to wait for element and refresh if needed
	public void findElementWithRefresh(By locator) {
		if (!waitForElement(locator)) {
			logger.error("Element not found, performing pull-down refresh...");
			pullToRefresh();
			waitForElement(locator);
		}
	}

	public void VideoWait() {
		By videoLocator = By.id("com.sot.bizup.debug:id/mbGood");
		if (waitForElement(videoLocator)) {
			WebElement video = driver.findElement(videoLocator);
			waitUntilText(video, "Catalog");
		}
	}

	public void CollectionPageWait() {
		By collectionPageLocator = By.id("com.sot.bizup.debug:id/ivSuperSellertext");
		if (waitForElement(collectionPageLocator)) {
			WebElement collectionPage = driver.findElement(collectionPageLocator);
			waitUntilText(collectionPage, "FAST SELLING PRODUCTS CURATED BY BIZUP");
		}
	}

	public void VideoWaitDebug() {
		By videoLocator = By.id("com.sot.bizup.debug:id/mbGood");
		if (waitForElement(videoLocator)) {
			WebElement video = driver.findElement(videoLocator);
			waitUntilText(video, "Catalog");
		}
	}

	public void CollectionPageWaitDebug() {
		By collectionPageLocator = By.id("com.sot.bizup.debug:id/ivSuperSellertext");
		if (waitForElement(collectionPageLocator)) {
			WebElement collectionPage = driver.findElement(collectionPageLocator);
			waitUntilText(collectionPage, "FAST SELLING PRODUCTS CURATED BY BIZUP");
		}
	}

	// Home to Video page navigation
	public void HomeToVideoFeed() throws InterruptedException {
		By videoThumb = By
				.xpath("(//android.widget.ImageView[@resource-id=\"com.sot.bizup.debug:id/ivThumbnail\"])[1]");
		By banner = By.xpath("(//android.widget.ImageView[@resource-id=\"com.sot.bizup.debug:id/ivBanner\"])[2]");

		if (driver.findElements(videoThumb).size() > 0) {
			driver.findElement(videoThumb).click();
		} else {
			if (driver.findElements(banner).size() > 0) {
				driver.findElement(banner).click();
			} else {
				ScrollEle("Surat hit design");
				driver.findElement(videoThumb).click();
			}
		}

		VideoWait();
		logger.info("Landed on Videofeed ✅");
	}

	public void HomeToVideoFeedDebug() throws InterruptedException {
		By videoThumb = By
				.xpath("(//android.widget.ImageView[@resource-id=\"com.sot.bizup.debug:id/ivThumbnail\"])[1]");
		By banner = By.xpath("(//android.widget.ImageView[@resource-id=\"com.sot.bizup.debug:id/ivBanner\"])[2]");

		if (driver.findElements(videoThumb).size() > 0) {
			driver.findElement(videoThumb).click();
		} else {
			if (driver.findElements(banner).size() > 0) {
				driver.findElement(banner).click();
			} else {
				ScrollEle("Surat hit design");
				driver.findElement(videoThumb).click();
			}
		}

		VideoWait();
		logger.info("Landed on Videofeed ✅");
	}

	// Getting seller name from seller page
	public String SpSellerName() {
		String sellerName = driver.findElement(By.id("com.sot.bizup.debug:id/mtSellerName")).getText();
		logger.info("Seller name is :- " + sellerName);
		return sellerName;
	}

	// Home to seller page navigation
	public void VideoToCollection() throws InterruptedException {
		ClickId("com.sot.bizup.debug:id/mbGood");
		CollectionPageWait();
		logger.info("Landed on the Collection page ✅");
	}

	public void VideoToCollectionDebug() throws InterruptedException {
		ClickId("com.sot.bizup.debug:id/mbGood");
		CollectionPageWait();
		logger.info("Landed on the Collection page ✅");
	}

	// Scroll without element
	public void Scroll() {
		boolean canScrollMore;
		do {
			canScrollMore = (Boolean) ((JavascriptExecutor) driver).executeScript("mobile: scrollGesture", ImmutableMap
					.of("left", 100, "top", 100, "width", 200, "height", 200, "direction", "down", "percent", 3.0));
		} while (canScrollMore);
	}

	// Scroll to find Element
	public void ScrollEle(String ele) {
		driver.findElement(AppiumBy
				.androidUIAutomator("new UiScrollable(new UiSelector()).scrollIntoView(text(\"" + ele + "\"));"));
	}

	// Toast Message Method
	@SuppressWarnings("deprecation")
	public String Toast() {

		String message = "";
		By toast = By.xpath("//android.widget.Toast");

		boolean istoast = driver.findElements(toast).size() > 0;

		if (istoast) {
			message = driver.findElement(toast).getAttribute("name");
			logger.info("Toast Message Appers ✅");
			logger.info(message);
		} else {
			logger.error("Toast Message not Appers ❌");
			Assert.fail("Condition failed, marking test as failed");
		}

		return message;
	}

	// Chat Methods
	public void ShortChat() throws InterruptedException {
		checkAndSend("Hello");
		checkAndSend("Shirt chahiye");
	}

	public void LongChat() throws InterruptedException {
		checkAndSend("Hi", "Pant chahiye", "aur dekhao");
		checkAndSend("COD milega??", "Delivery charge kitna lagega??", "Delivery kab tak hogi??");
	}

	private void checkAndSend(String... messages) throws InterruptedException {
		By chatButton = By.xpath("//android.widget.Button[@text=\"\"]");
		By sendButton = By.id("com.whatsapp:id/send");

		if (driver.findElements(chatButton).size() > 0) {
			ClickXp("//android.widget.Button[@text=\"\"]");
			logger.info("Message send ✅");
			for (String message : messages) {
				SendKey(message);
			}
		} else if (driver.findElements(sendButton).size() > 0) {
			logger.info("Landed on WhatsApp ✅");
			Thread.sleep(2000);
			Back();
			Back();
		}
	}

	public void WhatsAppEnable() throws InterruptedException {

		// WhatsApp Enable Click
		By secondElement = By.xpath("//android.widget.TextView[@text=\"ओनर से बात करे\"]");
		By firstElement = By.xpath("//android.widget.Button[@text=\"बात करे\"]");

		// Check if the first element exists
		if (driver.findElements(firstElement).size() > 0) {
			// If the first element exists, click it
			driver.findElement(firstElement).click();
		} else {
			// If the first element doesn't exist, check if the second element exists
			driver.findElement(secondElement).click();
		}

		// Check for PreEnquiryVideo
		PreEnquiryVideoCheck();

		// WhatsApp Check
		WhatsAppCheck();

		// Answer feedback question
		FeedbackQue();
	}

//	public void CatalogEnq() throws InterruptedException {
//
//		// Full screen catalog enquiry
// ClickXp("(//android.widget.ImageView[@resource-id=\"com.sot.bizup.debug:id/ivItem\"])[1]");
// logger.info("Catalog Full view displayed ✅");
// ClickXp("(//android.widget.Button[@resource-id=\"com.sot.bizup.debug:id/mbShortlist\"])[1]");
// ClickId("com.sot.bizup.debug:id/ivCross");
//
//		// Selecting Catalog
// ClickXp("(//android.widget.Button[@resource-id=\"com.sot.bizup.debug:id/mbShortlist\"])[2]");
// ClickId("com.sot.bizup.debug:id/mbPlaceOrder");
//
//		// PreEnquiryQuestion Check
//		PreEnquiryQue();
//
//		// Check for PreEnquiryVideo
//		PreEnquiryVideoCheck();
//
//		// Enter the text on the Chat box
//		LongChat1();
//		driver.hideKeyboard();
//		Back(); 
//	}

public void PayCartPage() {
	By payButton = By.xpath("//android.widget.TextView[@text='Pay']");
	By payButton2 = By.xpath("//android.view.View[@content-desc=\"PLACE ORDER\"]");

	try {
		if (driver.findElements(payButton).size() > 0) {
			logger.info("Landed on Old Cart Page ✅");

			} else if (driver.findElements(payButton2).size() > 0) {
				logger.info("Landed on New Cart Page ✅");
				driver.findElement(payButton2).click();

			}
		} catch (Exception e) {
			logger.error("Not Landed on Cart Page ❌" + e);
			Assert.fail("Not Landed on Cart Page ❌" + e);
		}

	}

	public void CartPageCheck() {

		By cartPage = By.xpath("//android.widget.TextView[@text=\"Cart\"]");

		if (driver.findElements(cartPage).size() > 0) {
			logger.info("Landed on Cart Page ✅");
		} else {
			logger.error("Not Landed on Cart Page ❌");
			Assert.fail("Not Landed on Cart Page ❌");
		}

	}

	public void CatalogAddToCart() throws InterruptedException {

		By cartPage = By.xpath("//android.widget.TextView[@text=\"Cart\"]");

		By catalogImg = By.xpath("(//android.widget.ImageView[@resource-id=\"com.sot.bizup.debug:id/ivItem\"])[1]");
		By catalogSelect1 = By
				.xpath("(//android.widget.Button[@resource-id=\"com.sot.bizup.debug:id/mbShortlist\"])[1]");
		By catalogSelect2 = By
				.xpath("(//android.widget.Button[@resource-id=\"com.sot.bizup.debug:id/mbShortlist\"])[2]");
		By closeButton = By.id("com.sot.bizup.debug:id/ivCross");
		By orderbutton = By.id("com.sot.bizup.debug:id/mbPlaceOrder");

		try {

			if (driver.findElements(orderbutton).size() > 0) {
				driver.findElement(catalogImg).click();

				if (driver.findElements(closeButton).size() > 0) {
					logger.info("Full catalog view open ✅");

					driver.findElement(catalogSelect1).click();
					logger.info("Catalog added ✅");

					driver.findElement(closeButton).click();
					logger.info("Full catalog view closed ✅");

				} else {
					logger.error("Full catalog view not open ❌");
					Assert.fail("Full catalog view not open ❌");
				}

				if (driver.findElements(catalogSelect2).size() > 0) {
					ScrollEle("Select");

					driver.findElement(catalogSelect2).click();
					logger.info("Catalog added ✅");
				}

				driver.findElement(orderbutton).click();
				logger.info("Order button clicked ✅");

				// PreEnquiryQuestion Check
				PreEnquiryQue();

				if (driver.findElements(cartPage).size() > 0) {
					logger.info("Landed on Cart Page ✅");
				} else {
					logger.error("Not Landed on Cart Page ❌");
					Assert.fail("Not Landed on Cart Page ❌");
				}
			}

			else {
				logger.error("Order button not displayed ❌");
				Assert.fail("Order button not displayed ❌");
			}

		}

		catch (Exception e) {
			logger.error("Order button not displayed ❌" + e);
			Assert.fail("Order button not displayed ❌" + e);
		}

	}

	public void CatalogEnquiry() throws InterruptedException {

		// CoachMark Check
		CoachmarkCheck("//android.widget.ImageView[@resource-id=\"com.sot.bizup.debug:id/ivDealsCoachmarkText\"]");
		CoachmarkCheck("/hierarchy/android.widget.FrameLayout/android.view.ViewGroup/android.widget.ImageView");
		ClickId("com.sot.bizup.debug:id/mtSellerCatalog");

		// Selecting Catalog
		ClickXp("(//android.widget.Button[@resource-id=\"com.sot.bizup.debug:id/mbShortlist\"])[1]");
		ClickXp("(//android.widget.Button[@resource-id=\"com.sot.bizup.debug:id/mbShortlist\"])[2]");
		ClickId("com.sot.bizup.debug:id/mbDealKare");

		// PreEnquiryQuestion Check
		PreEnquiryQue();

		// Check for PreEnquiryVideo
		PreEnquiryVideoCheck();
	}

	public void shortSellerEnquiry() throws InterruptedException {

		By chatButton = By.id("com.sot.bizup.debug:id/mbDealKare");

		try {
			if (driver.findElements(chatButton).size() > 0) {

				// Click on Chat button
				driver.findElement(chatButton).click();
				logger.info("Chat button clicked ✅");

				// PreEnquiryQuestion Check
				PreEnquiryQue();

				// Check for PreEnquiryVideo
				PreEnquiryVideoCheck();

				// Enter the text on the Chat box
				ShortChat();

				// Back from Chat
				Back();
			} else {
				logger.error("Chat button not displayed ❌");
				Assert.fail("Chat button not displayed ❌");
			}

		} catch (Exception e) {
			logger.error("Short Seller Enquiry error" + e);
		}
	}

	public void shortestEnquiry() throws InterruptedException {

		// Click on Baat Kare button
		ClickId("com.sot.bizup.debug:id/mbDealKare");

		// PreEnquiryQuestion Check
		PreEnquiryQue();

		// Check for PreEnquiryVideo
		PreEnquiryVideoCheck();

		// Enter the text on the Chat box
		ShortChat();

	}

	// CoachMark Check
	public void CoachmarkCheck(String CoachEle) {
		By coachMark = By.xpath(CoachEle);

		if (driver.findElements(coachMark).size() > 0) {
			// If the coachMark exists, click it
			driver.findElement(coachMark).click();
			logger.info("CoachMark Displayed ✅");
		}
	}

	// PreEnquiryVideo Check
//	public void PreEnquiryVideoCheck() throws InterruptedException {
//
// By preEnquiryVideo = By.id("com.sot.bizup.debug:id/mbButton");
//		WebElement element = driver.findElement(preEnquiryVideo);
//
//		if (driver.findElements(preEnquiryVideo).size() > 0) {
//			// If the PreEnquiryVideo exists, skip it
//			Wait(element, "SKIP VIDEO");
// ClickId("com.sot.bizup.debug:id/mbButton");
// logger.info("Pre-Enquiry Video Displayed ✅");
//		}
//	}

	public void PreEnquiryVideoCheck() throws InterruptedException {

		By surakshaBanner = By.id("com.sot.bizup.debug:id/mtSurakshaTitle");
		By preEnquiryVideo = By.id("com.sot.bizup.debug:id/mbButton");

		if (driver.findElements(surakshaBanner).size() > 0) {
			// If the PreEnquiryVideo exists, skip it
			Thread.sleep(9000);
			driver.findElement(preEnquiryVideo).click();
			logger.info("Pre-Enquiry Video Displayed ✅");
		}
	}

	// Feedback Question
	public void FeedbackQue() {
		try {
			By FeedbackQ = By.id("com.sot.bizup.debug:id/mtQuestion");

			if (driver.findElements(FeedbackQ).size() > 0) {
				ClickId("com.sot.bizup.debug:id/mbPositive");
				ClickId("com.sot.bizup.debug:id/mbMessage");
				driver.pressKey(new KeyEvent(AndroidKey.BACK));
				logger.info("Feedback Question working ✅");
			}
		} catch (Exception e) {
			logger.error("Feedback Question error" + e);
			Assert.fail("Feedback Question error" + e);
		}
	}

	// Feedback Question
	public void PreEnquiryQue() {

		By PreEnqQ = By.id("com.sot.bizup.debug:id/mtQuestion");
		try {
			if (driver.findElements(PreEnqQ).size() > 0) {
				ClickId("com.sot.bizup.debug:id/mbPositive");
				logger.info("PreEnquiry Question working ✅");
			}
		} catch (Exception e) {
			logger.error("PreEnquiry Question error" + e);
			Assert.fail("PreEnquiry Question error" + e);
		}

	}

	// WhatsApp Check
	public void WhatsAppCheck() {
		try {
			By WhatsAppCheck = By.id("com.whatsapp:id/send");

			if (driver.findElements(WhatsAppCheck).size() > 0) {
				logger.info("Landed on WhatsApp ✅");
				Thread.sleep(2000);
				Back();
				Back();
			}
		} catch (Exception e) {
			logger.error("WhatsApp Landing Failed" + e);
			Assert.fail("WhatsApp Landing Failed" + e);
		}
	}

	public void Agent() {
		try {
			By agent = By.id("com.sot.bizup.debug:id/fab");

			if (driver.findElements(agent).size() > 0) {
				ClickId("com.sot.bizup.debug:id/fab");
				logger.info("Agent Clicked ✅");
			}
		} catch (Exception e) {
			logger.error("Agent failed " + e);
			Assert.fail("Agent failed " + e);
		}

	}

	public void Chat() {
		try {
			ShortChat();
			driver.hideKeyboard();
			Thread.sleep(2000);
			logger.info("Chat Sucessfull ✅");
		} catch (Exception e) {
			logger.error("Chat error" + e);
			Assert.fail("Chat error" + e);
		}
	}

}
```

### `src/main/resources/log4j2.xml`

_53 lines_

```xml
<?xml version="1.0" encoding="UTF-8"?>
<Configuration status="WARN">
    <Properties>
        <Property name="LOG_DIR">logs</Property>
        <!-- Generate a timestamp at startup -->
        <Property name="TIMESTAMP">${date:yyyy-MM-dd_HH}</Property>
        <Property name="PATTERN">%d{yyyy-MM-dd HH:mm:ss} [%p] %c - %m%n</Property>
    </Properties>

    <Appenders>
        <!-- Console Logging -->
        <Console name="ConsoleLogger" target="SYSTEM_OUT">
            <PatternLayout pattern="${PATTERN}"/>
        </Console>

        <!-- File Logger with Timestamp in Filename -->
        <File name="FileLogger" 
              fileName="${LOG_DIR}/TestLogs_${TIMESTAMP}.log"
              append="true" 
              createOnDemand="true">
            <PatternLayout>
                <Pattern>${PATTERN}</Pattern>
            </PatternLayout>
        </File>

        <!-- Rolling File Appender for Rotation -->
        <RollingFile name="RollingFileLogger"
                     fileName="${LOG_DIR}/TestLogs_${TIMESTAMP}.log"
                     filePattern="${LOG_DIR}/TestLogs_%d{yyyy-MM-dd_HH}_%i.log.gz"
                     createOnDemand="true">
            <PatternLayout>
                <Pattern>${PATTERN}</Pattern>
            </PatternLayout>
            <Policies>
                <SizeBasedTriggeringPolicy size="5MB"/>
                <TimeBasedTriggeringPolicy interval="1" modulate="true"/>
            </Policies>
        </RollingFile>
    </Appenders>

    <Loggers>
        <Root level="info">
            <AppenderRef ref="ConsoleLogger"/>
            <AppenderRef ref="FileLogger"/>
            <AppenderRef ref="RollingFileLogger"/>
        </Root>
        <Logger name="Bizupautomation" level="debug" additivity="false">
            <AppenderRef ref="ConsoleLogger"/>
            <AppenderRef ref="FileLogger"/>
            <AppenderRef ref="RollingFileLogger"/>
        </Logger>
    </Loggers>
</Configuration>
```

### `src/test/java/Bizupautomation/testCases/TestCollectionloop.java`

_45 lines_

```java
package Bizupautomation.testCases;

import org.openqa.selenium.By;
import org.testng.Assert;
import org.testng.annotations.Test;

import Bizupautomation.testUtils.Base;
import buyer.pageObjects.HomePage;

public class TestCollectionloop extends Base {

	@Test
	public void CollectionToCollectionFlow() throws InterruptedException {

		HomePage home = new HomePage(driver);

		int forwardMove = 0;

		System.out.println("✨✨✨------------ Collection Loop start -----------✨✨✨");

		home.HomeToVideoFeedDebug();

		home.VideoToCollectionDebug();

		By DemoButton = By.xpath("//android.widget.Button[@resource-id=\"com.sot.bizup.debug:id/demo\"]");

		while (true) {
			try {
				// Click on Demo Button
				driver.findElement(DemoButton).click();

				// Wait Collection page to appear
				home.CollectionPageWait();

				// Increase forwardMove count
				forwardMove++;
				System.out.println("Forward move count: " + forwardMove);

			} catch (Exception e) {
				System.out.println("❌ Test Failed: Select button is not visible. Pages navigated: " + forwardMove);
				Assert.fail("Test Failed: Select button is not visible. Pages navigated: " + forwardMove, e);
			}
		}
	}
}
```

### `src/test/java/Bizupautomation/testCases/version_143/TestCartFlow.java`

_90 lines_

```java
package Bizupautomation.testCases.version_143;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import Bizupautomation.testUtils.RetryAnalyzer;
import Bizupautomation.testUtils.Base;
import buyer.pageObjects.SearchPage;

public class TestCartFlow extends Base {

    private static final Logger logger = LogManager.getLogger(TestCartFlow.class); // Logger instance

    static {
        // Force log4j2 to initialize at class load time
        System.setProperty("log4j2.debug", "true");
        logger.info("TestCartFlow class initialized ✅");
    }

    @BeforeMethod
    public void setupMethod() {
        // Reset app state before each test method
        if (driver != null) {
            try {
                // Restart the app to ensure a clean state for each test
                driver.terminateApp("com.sot.bizup.debug");
                driver.activateApp("com.sot.bizup.debug");
                Thread.sleep(2000); // Give app time to stabilize
                logger.info("App restarted before test method ✅");
            } catch (Exception e) {
                logger.error("Error resetting app state: " + e.getMessage());
            }
        }
    }

    @Test(priority = 1, retryAnalyzer = RetryAnalyzer.class, description = "Verify catalog add-to-cart functionality through search flow [Steps:- Search >> Video Tab >> VideoFeed >> Collection >> Add to cart || Search>>Seller Tab>> Seller Card >>Seller Page >> Add to cart]")
    public void SearchCartFlow() throws InterruptedException {
        SearchPage search = new SearchPage(driver);

        logger.info("✨✨------------ Search Cart Flow start ------------✨✨");

        // Click on the search icon
        search.SearchProduct("Fancy Saree");

        // Video Tab
        search.VideoTab();

        // Play Video
        search.PlayVideo();

        // Video Enquiry
        search.VideoToSellerPage();

        search.SellerPageCoachMark();

        search.CatalogTabClick();

        // Catalog Enquiry
        search.CatalogAddToCart();

        // Pay Cart
        search.PayCartPage();

        // Back to Search
        search.Back();
        search.Back();
        search.Back();
        search.Back();

        // Sample Tab
        search.SellerTab();

        search.SellerCard();

        search.SellerPageCoachMark();

        search.CatalogTabClick();

        // Catalog Enquiry
        search.CatalogAddToCart();

        // Pay Cart
        search.PayCartPage();

        logger.info("✨✨------------ Search Cart Flow End ------------✨✨");

    }

}
```

### `src/test/java/Bizupautomation/testCases/version_143/TestFilters.java`

_111 lines_

```java
package Bizupautomation.testCases.version_143;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.testng.annotations.Test;
import org.testng.annotations.BeforeMethod;
import Bizupautomation.testUtils.Base;
import Bizupautomation.testUtils.RetryAnalyzer;
import buyer.pageObjects.HomePage;
import buyer.pageObjects.VideoPage;

public class TestFilters extends Base {

	private static final Logger logger = LogManager.getLogger(TestFilters.class); // Logger instance

	static {
		// Force log4j2 to initialize at class load time
		System.setProperty("log4j2.debug", "true");
		logger.info("TestFilters class initialized ✅");
	}

	@BeforeMethod
	public void setupMethod() {
		// Reset app state before each test method
		if (driver != null) {
			try {
				// Restart the app to ensure a clean state for each test
				driver.terminateApp("com.sot.bizup.debug");
				driver.activateApp("com.sot.bizup.debug");
				Thread.sleep(2000); // Give app time to stabilize
				logger.info("App restarted before test method ✅");
			} catch (Exception e) {
				logger.error("Error resetting app state: " + e.getMessage());
			}
		}
	}

	@Test(priority = 1, retryAnalyzer = RetryAnalyzer.class, description = "Verify home page filters reset functionality")
	public void HomeReset() throws InterruptedException {
		HomePage home = new HomePage(driver);

		logger.info("✨✨------------ Home Filter Reset Flow start ------------✨✨");

		home.HomeWait();

		// ---------- Product reset message check
		home.HomeClearFilters();

		home.GenderFilter("Women");

		home.HomeProductSelect("Shirts");

		home.ResetMsg();

		// ---------- Price reset mesage check
		home.HomeProductSelect("Silk Saree");

		home.HomePriceSelect("200 and below");

		home.ResetMsg();

		// ----------- City reset message check
		home.HomeClearFilters();

		home.HomeProductSelect("Silk Saree");

		home.HomeCitySelect(2);

		home.ResetMsg();

		logger.info("✨✨------------ Home Filter Reset Flow End ------------✨✨");
	}

	@Test(priority = 2, retryAnalyzer = RetryAnalyzer.class, description = "Verify video page filters reset functionality")
	public void VideoReset() throws InterruptedException {
		VideoPage video = new VideoPage(driver);

		logger.info("✨✨------------ VideoFeed Filter Reset Flow start ------------✨✨");

		video.HomeToVideoFeed();

		// ---------- Product reset message check
		video.VideoClearFilters();

		video.VideoPriceSelect("200 and below");

		video.VideoProductSelect("Silk Saree", "सिल्क सरी");

		video.ResetMsg();

		// ---------- Price reset mesage check
		video.VideoClearFilters();

		video.VideoProductSelect("Silk Saree", "सिल्क सरी");

		video.VideoPriceSelect("200 and below");

		video.ResetMsg();

		// ----------- City reset message check
		video.VideoClearFilters();

		video.VideoProductSelect("Fancy Saree", "फैंसी सरी");

		video.VideoCitySelect(2);

		video.ResetMsg();

		logger.info("✨✨------------ VideoFeed Filter Reset Flow End ------------✨✨");
	}
}
```

### `src/test/java/Bizupautomation/testCases/version_143/TestLogin.java`

_67 lines_

```java
package Bizupautomation.testCases.version_143;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import Bizupautomation.testUtils.RetryAnalyzer;
import Bizupautomation.testUtils.Base;
import buyer.pageObjects.LoginPage;

public class TestLogin extends Base {

	private static final Logger logger = LogManager.getLogger(TestLogin.class); // Logger instance

	static {
		// Force log4j2 to initialize at class load time
		System.setProperty("log4j2.debug", "true");
		logger.info("TestLogin class initialized ✅");
	}

	@BeforeMethod
	public void setupMethod() {
		// Reset app state before each test method
		if (driver != null) {
			try {
				// Restart the app to ensure a clean state for each test
				driver.terminateApp("com.sot.bizup.debug");
				driver.activateApp("com.sot.bizup.debug");
				Thread.sleep(2000); // Give app time to stabilize
				logger.info("App restarted before test method ✅");
			} catch (Exception e) {
				logger.error("Error resetting app state: " + e.getMessage());
			}
		}
	}

	@Test(priority = 1, retryAnalyzer = RetryAnalyzer.class, description = "Verify the language implementation in the login page")
	public void LoginLangCheck() throws InterruptedException {
		LoginPage login = new LoginPage(driver);

		logger.info("✨✨------------ Login Language Check Start ------------✨✨");

		// Select language
		login.SelectLanguage();

		login.LoginLang();

		logger.info("✨✨------------ Login Language Check End ------------✨✨");
	}

	@Test(priority = 2, retryAnalyzer = RetryAnalyzer.class, description = "Verify user can successfully login")
	public void LoginFlow() throws InterruptedException {
		LoginPage login = new LoginPage(driver);

		logger.info("✨✨------------ Login Flow start ------------✨✨");

		login.SelectLanguage();

		login.Login();

		login.HomePageCoachMark();

		login.LoginCheck();

		logger.info("✨✨------------ Login Flow End ------------✨✨");
	}
}
```

### `src/test/java/Bizupautomation/testCases/version_143/TestProfile.java`

_65 lines_

```java
package Bizupautomation.testCases.version_143;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import Bizupautomation.testUtils.RetryAnalyzer;
import Bizupautomation.testUtils.Base;
import buyer.pageObjects.ProfilePage;

public class TestProfile extends Base {

	private static final Logger logger = LogManager.getLogger(TestProfile.class); // Logger instance

	static {
		// Force log4j2 to initialize at class load time
		System.setProperty("log4j2.debug", "true");
		logger.info("TestProfile class initialized ✅");
	}

	@BeforeMethod
	public void setupMethod() {
		// Reset app state before each test method
		if (driver != null) {
			try {
				// Restart the app to ensure a clean state for each test
				driver.terminateApp("com.sot.bizup.debug");
				driver.activateApp("com.sot.bizup.debug");
				Thread.sleep(2000); // Give app time to stabilize
				logger.info("App restarted before test method ✅");
			} catch (Exception e) {
				logger.error("Error resetting app state: " + e.getMessage());
			}
		}
	}

	@Test(priority = 1, retryAnalyzer = RetryAnalyzer.class, description = "Verify profile functionality [Steps:- Home >> Profile >> Edit Profile >>Refer>>Setting]")
	public void ProfileFlow() throws InterruptedException {

		ProfilePage profilePage = new ProfilePage(driver);

		logger.info("✨✨------------ Profile Flow start ------------✨✨");

		// Navigate to profile page
		profilePage.Profile();

		// Add small waits between actions to ensure stability
		Thread.sleep(1000);

		// Edit profile
		profilePage.EditProfile("Test Seller", "Test Shop", "Delhi");
		Thread.sleep(1000);

		// Refer
		profilePage.Refer();
		Thread.sleep(1000);

		// Setting
		profilePage.Setting();
		Thread.sleep(1000);

		logger.info("✨✨------------ Profile Flow End ------------✨✨");

	}
}
```

### `src/test/java/Bizupautomation/testCases/version_143/TestSearchSellerChat.java`

_65 lines_

```java
package Bizupautomation.testCases.version_143;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import Bizupautomation.testUtils.RetryAnalyzer;
import Bizupautomation.testUtils.Base;
import buyer.pageObjects.SearchPage;

public class TestSearchSellerChat extends Base {

    private static final Logger logger = LogManager.getLogger(TestSearchSellerChat.class); // Logger instance

    static {
        // Force log4j2 to initialize at class load time
        System.setProperty("log4j2.debug", "true");
        logger.info("TestSearchSellerChat class initialized ✅");
    }

    @BeforeMethod
    public void setupMethod() {
        // Reset app state before each test method
        if (driver != null) {
            try {
                // Restart the app to ensure a clean state for each test
                driver.terminateApp("com.sot.bizup.debug");
                driver.activateApp("com.sot.bizup.debug");
                Thread.sleep(2000); // Give app time to stabilize
                logger.info("App restarted before test method ✅");
            } catch (Exception e) {
                logger.error("Error resetting app state: " + e.getMessage());
            }
        }
    }

    @Test(priority = 1, retryAnalyzer = RetryAnalyzer.class, description = "Verify enquiry functionality through search flow [Steps:- Search >> Seller Tab >> Seller Page >> Chat Button Click >> Chat Page]")
    public void SearchSellerChatFlow() throws InterruptedException {
        SearchPage search = new SearchPage(driver);

        logger.info("✨✨------------ Search Seller Chat Flow start ------------✨✨");

        // Click on the search icon
        search.SearchProduct("Saree");

        search.SellerTab();

        // Seller Card
        search.SellerCard();

        search.SellerPageCoachMark();

        search.CatalogTabClick();

        // Catalog Select
        search.CatalogSelect();

        // Seller Enquiry
        search.SellerEnquiry();

        logger.info("✨✨------------ Search Seller Chat Flow End ------------✨✨");

    }

}
```

### `src/test/java/Bizupautomation/testCases/version_148/TestCartFlow.java`

_161 lines_

```java
package Bizupautomation.testCases.version_148;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import Bizupautomation.testUtils.RetryAnalyzer;
import Bizupautomation.testUtils.Base;
import buyer.pageObjects.HomePage;
import buyer.pageObjects.SearchPage;

public class TestCartFlow extends Base {

    private static final Logger logger = LogManager.getLogger(TestCartFlow.class); // Logger instance

    static {
        // Force log4j2 to initialize at class load time
        System.setProperty("log4j2.debug", "true");
        logger.info("TestCartFlow class initialized ✅");
    }

    @BeforeMethod
    public void setupMethod() {
        // Reset app state before each test method
        if (driver != null) {
            try {
                // Restart the app to ensure a clean state for each test
                driver.terminateApp("com.sot.bizup.debug");
                driver.activateApp("com.sot.bizup.debug");
                Thread.sleep(2000); // Give app time to stabilize
                logger.info("App restarted before test method ✅");
            } catch (Exception e) {
                logger.error("Error resetting app state: " + e.getMessage());
            }
        }
    }

    @Test(priority = 1, retryAnalyzer = RetryAnalyzer.class, description = "Verify catalog add-to-cart functionality through video flow [Steps:- Home >> Video >> Collection >> Add to cart]")
    public void HomeVideoCartFlow() throws InterruptedException {
        HomePage home = new HomePage(driver);

        logger.info("✨✨------------ Home Video Cart Flow Start ------------✨✨");

        // Product Filter
        home.HomeProductSelect("Cotton Saree");

        // Home to seller page
        home.HomeToVideoFeed();

        // Video to collection
        home.VideoToCollection();

        // Catalog Enquiry
        home.CatalogAddToCart();

        // Pay Cart
        home.PayCartPage();

        logger.info("✨✨------------ Home Video Cart Flow End ------------✨✨");
    }

    @Test(priority = 2, retryAnalyzer = RetryAnalyzer.class, description = "Verify catalog add-to-cart functionality through search flow [Steps:- Search >> Video Tab >> VideoFeed >> Collection >> Add to cart || Search >> Sample Tab >> Collection >> Add to cart || Search>>Seller Tab>> Seller Card >>Seller Page >> Add to cart]")
    public void SearchCartFlow() throws InterruptedException {
        SearchPage search = new SearchPage(driver);

        logger.info("✨✨------------ Search Cart Flow start ------------✨✨");

        // Click on the search icon
        search.SearchProduct("Fancy Saree");

        // Video Tab
        search.VideoTab();

        // Play Video
        search.PlayVideo();

        // Video Enquiry
        search.VideoToCollection();

        // Catalog Enquiry
        search.CatalogAddToCart();

        // Pay Cart
        search.PayCartPage();

        // Back to Search
        search.Back();
        search.Back();
        search.Back();

        // Sample Tab
        search.SampleTab();

        // Sample Enquiry
        search.SampleToCollection();

        // Catalog Enquiry
        search.CatalogAddToCart();

        // Pay Cart
        search.PayCartPage();

        search.Back();
        search.Back();

        // Sample Tab
        search.SellerTab();

        search.SellerCard();

        search.SellerPageCoachMark();

        search.CatalogTabClick();

        // Catalog Enquiry
        search.CatalogAddToCart();

        // Pay Cart
        search.PayCartPage();

        logger.info("✨✨------------ Search Cart Flow End ------------✨✨");

    }

    @Test(priority = 3, retryAnalyzer = RetryAnalyzer.class, description = "Verify Homepage cart functionality [Steps:- Homepage >> CartPage]")
    public void HomepageCartFlow() {
        HomePage home = new HomePage(driver);

        logger.info("✨✨------------ HomePage Cart Flow Start ------------✨✨");

        home.HomeWait();

        home.CartButton();

        home.CartPageCheck();

        home.PayCartPage();

        logger.info("✨✨------------ HomePage Cart Flow End ------------✨✨");
    }

    @Test(priority = 4, retryAnalyzer = RetryAnalyzer.class, description = "Verify Homepage cart functionality [Steps:- Homepage >> OrderTab >> CartPage]")
    public void OrderpageCartFlow() {
        HomePage home = new HomePage(driver);

        logger.info("✨✨------------ OrderTab Cart Flow Start ------------✨✨");

        home.HomeWait();

        home.OrderTab();

        home.OrderTabCartButton();

        home.CartPageCheck();

        home.PayCartPage();

        logger.info("✨✨------------ OrderTab Cart Flow End ------------✨✨");
    }

}
```

### `src/test/java/Bizupautomation/testCases/version_148/TestFilters.java`

_113 lines_

```java
package Bizupautomation.testCases.version_148;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.testng.annotations.Test;
import org.testng.annotations.BeforeMethod;
import Bizupautomation.testUtils.Base;
import Bizupautomation.testUtils.RetryAnalyzer;
import buyer.pageObjects.HomePage;
import buyer.pageObjects.VideoPage;

public class TestFilters extends Base {

	private static final Logger logger = LogManager.getLogger(TestFilters.class); // Logger instance

	static {
		// Force log4j2 to initialize at class load time
		System.setProperty("log4j2.debug", "true");
		logger.info("TestFilters class initialized ✅");
	}

	@BeforeMethod
	public void setupMethod() {
		// Reset app state before each test method
		if (driver != null) {
			try {
				// Restart the app to ensure a clean state for each test
				driver.terminateApp("com.sot.bizup.debug");
				driver.activateApp("com.sot.bizup.debug");
				Thread.sleep(2000); // Give app time to stabilize
				logger.info("App restarted before test method ✅");
			} catch (Exception e) {
				logger.error("Error resetting app state: " + e.getMessage());
			}
		}
	}

	@Test(priority = 1, retryAnalyzer = RetryAnalyzer.class, description = "Verify home page filters reset functionality")
	public void HomeReset() throws InterruptedException {
		HomePage home = new HomePage(driver);

		logger.info("✨✨------------ Home Filter Reset Flow start ------------✨✨");

		home.HomeWait();

		// ---------- Product reset message check
		home.HomeClearFilters();

		home.GenderFilter("Women");

		home.HomeProductSelect("Shirts");

		home.ResetMsg();

		// ---------- Price reset mesage check
		home.HomeProductSelect("Silk Saree");

		home.HomePriceSelect("200 and below");

		home.ResetMsg();

		// ----------- City reset message check
		home.HomeClearFilters();

		home.HomeProductSelect("Silk Saree");

		home.HomeCitySelect(2);

		home.ResetMsg();

		logger.info("✨✨------------ Home Filter Reset Flow End ------------✨✨");
	}

	@Test(priority = 2, retryAnalyzer = RetryAnalyzer.class, description = "Verify video page filters reset functionality")
	public void VideoReset() throws InterruptedException {
		VideoPage video = new VideoPage(driver);

		logger.info("✨✨------------ VideoFeed Filter Reset Flow start ------------✨✨");

		video.HomeToVideoFeed();

		// ---------- Product reset message check
		video.VideoClearFilters();

		video.VideoPriceSelect("200 and below");

		video.VideoProductSelect("Jeans", "जीन्स");

		video.ResetMsg();

		// ---------- Price reset mesage check
		video.VideoClearFilters();

		video.VideoProductSelect("Jeans", "जीन्स");

		video.VideoPriceSelect("200 and below");

		video.ResetMsg();

		// ----------- City reset message check
		video.VideoClearFilters();

		video.VideoProductSelect("Fancy Saree", "फैंसी सरी");

		video.VideoCitySelect(2);

		video.ResetMsg();

		logger.info("✨✨------------ VideoFeed Filter Reset Flow End ------------✨✨");

	}

}
```

### `src/test/java/Bizupautomation/testCases/version_148/TestLogin.java`

_65 lines_

```java
package Bizupautomation.testCases.version_148;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import Bizupautomation.testUtils.RetryAnalyzer;
import Bizupautomation.testUtils.Base;
import buyer.pageObjects.LoginPage;

public class TestLogin extends Base {

	private static final Logger logger = LogManager.getLogger(TestLogin.class); // Logger instance

	static {
		// Force log4j2 to initialize at class load time
		System.setProperty("log4j2.debug", "true");
		logger.info("TestLogin class initialized ✅");
	}

	@BeforeMethod
	public void setupMethod() {
		// Reset app state before each test method
		if (driver != null) {
			try {
				// Restart the app to ensure a clean state for each test
				driver.terminateApp("com.sot.bizup.debug");
				driver.activateApp("com.sot.bizup.debug");
				Thread.sleep(2000); // Give app time to stabilize
				logger.info("App restarted before test method ✅");
			} catch (Exception e) {
				logger.error("Error resetting app state: " + e.getMessage());
			}
		}
	}

	@Test(priority = 1, retryAnalyzer = RetryAnalyzer.class, description = "Verify the language implementation in the login page")
	public void LoginLangCheck() throws InterruptedException {
		LoginPage login = new LoginPage(driver);

		logger.info("✨✨------------ Login Language Check Start ------------✨✨");

		// Select language
		login.SelectLanguage();

		login.LoginLang();

		logger.info("✨✨------------ Login Language Check End ------------✨✨");
	}

	@Test(priority = 2, retryAnalyzer = RetryAnalyzer.class, description = "Verify user can successfully login")
	public void LoginFlow() throws InterruptedException {
		LoginPage login = new LoginPage(driver);

		logger.info("✨✨------------ Login Flow start ------------✨✨");

		login.SelectLanguage();

		login.Login();

		login.LoginCheck();

		logger.info("✨✨------------ Login Flow End ------------✨✨");
	}
}
```

### `src/test/java/Bizupautomation/testCases/version_148/TestProfile.java`

_65 lines_

```java
package Bizupautomation.testCases.version_148;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import Bizupautomation.testUtils.RetryAnalyzer;
import Bizupautomation.testUtils.Base;
import buyer.pageObjects.ProfilePage;

public class TestProfile extends Base {

	private static final Logger logger = LogManager.getLogger(TestProfile.class); // Logger instance

	static {
		// Force log4j2 to initialize at class load time
		System.setProperty("log4j2.debug", "true");
		logger.info("TestProfile class initialized ✅");
	}

	@BeforeMethod
	public void setupMethod() {
		// Reset app state before each test method
		if (driver != null) {
			try {
				// Restart the app to ensure a clean state for each test
				driver.terminateApp("com.sot.bizup.debug");
				driver.activateApp("com.sot.bizup.debug");
				Thread.sleep(2000); // Give app time to stabilize
				logger.info("App restarted before test method ✅");
			} catch (Exception e) {
				logger.error("Error resetting app state: " + e.getMessage());
			}
		}
	}

	@Test(priority = 1, retryAnalyzer = RetryAnalyzer.class, description = "Verify profile functionality [Steps:- Home >> Profile >> Edit Profile >> Refer >> Setting]")
	public void ProfileFlow() throws InterruptedException {

		ProfilePage profilePage = new ProfilePage(driver);

		logger.info("✨✨------------ Profile Flow start ------------✨✨");

		// Navigate to profile page
		profilePage.Profile();

		// Add small waits between actions to ensure stability
		Thread.sleep(1000);

		// Edit profile
		profilePage.EditProfile("Test Seller", "Test Shop", "Delhi");
		Thread.sleep(1000);

		// Refer
		profilePage.Refer();
		Thread.sleep(1000);

		// Setting
		profilePage.Setting();
		Thread.sleep(1000);

		logger.info("✨✨------------ Profile Flow End ------------✨✨");

	}
}
```

### `src/test/java/Bizupautomation/testCases/version_148/TestSearchSellerChat.java`

_61 lines_

```java
package Bizupautomation.testCases.version_148;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import Bizupautomation.testUtils.RetryAnalyzer;
import Bizupautomation.testUtils.Base;
import buyer.pageObjects.SearchPage;

public class TestSearchSellerChat extends Base {

    private static final Logger logger = LogManager.getLogger(TestSearchSellerChat.class); // Logger instance

    static {
        // Force log4j2 to initialize at class load time
        System.setProperty("log4j2.debug", "true");
        logger.info("TestSearchSellerChat class initialized ✅");
    }

    @BeforeMethod
    public void setupMethod() {
        // Reset app state before each test method
        if (driver != null) {
            try {
                // Restart the app to ensure a clean state for each test
                driver.terminateApp("com.sot.bizup.debug");
                driver.activateApp("com.sot.bizup.debug");
                Thread.sleep(2000); // Give app time to stabilize
                logger.info("App restarted before test method ✅");
            } catch (Exception e) {
                logger.error("Error resetting app state: " + e.getMessage());
            }
        }
    }

    @Test(priority = 1, retryAnalyzer = RetryAnalyzer.class, description = "Verify enquiry functionality through search flow [Steps:- Search >> Seller Tab >> Seller Page >> Chat Button Click >> Chat Page]")
    public void SearchSellerChatFlow() throws InterruptedException {
        SearchPage search = new SearchPage(driver);

        logger.info("✨✨------------ Search Seller Chat Flow start ------------✨✨");

        // Click on the search icon
        search.SearchProduct("Saree");

        search.SellerTab();

        // Seller Card
        search.SellerCard();

        // Catalog
        search.CatalogSelect();

        // Seller Enquiry
        search.SellerEnquiry();

        logger.info("✨✨------------ Search Seller Chat Flow End ------------✨✨");

    }

}
```

### `src/test/java/Bizupautomation/testCases/version_151/TestCartFlow.java`

_161 lines_

```java
package Bizupautomation.testCases.version_151;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import Bizupautomation.testUtils.RetryAnalyzer;
import Bizupautomation.testUtils.Base;
import buyer.pageObjects.HomePage;
import buyer.pageObjects.SearchPage;

public class TestCartFlow extends Base {

    private static final Logger logger = LogManager.getLogger(TestCartFlow.class); // Logger instance

    static {
        // Force log4j2 to initialize at class load time
        System.setProperty("log4j2.debug", "true");
        logger.info("TestCartFlow class initialized ✅");
    }

    @BeforeMethod
    public void setupMethod() {
        // Reset app state before each test method
        if (driver != null) {
            try {
                // Restart the app to ensure a clean state for each test
                driver.terminateApp("com.sot.bizup.debug");
                driver.activateApp("com.sot.bizup.debug");
                Thread.sleep(2000); // Give app time to stabilize
                logger.info("App restarted before test method ✅");
            } catch (Exception e) {
                logger.error("Error resetting app state: " + e.getMessage());
            }
        }
    }

    @Test(priority = 1, retryAnalyzer = RetryAnalyzer.class, description = "Verify catalog add-to-cart functionality through video flow [Steps:- Home >> Video >> Collection >> Add to cart]")
    public void HomeVideoCartFlow() throws InterruptedException {
        HomePage home = new HomePage(driver);

        logger.info("✨✨------------ Home Video Cart Flow Start ------------✨✨");

        // Product Filter
        home.HomeProductSelect("Fancy Saree");

        // Home to seller page
        home.HomeToVideoFeed();

        // Video to collection
        home.VideoToCollection();

        // Catalog Enquiry
        home.CatalogAddToCart();

        // Pay Cart
        home.PayCartPage();

        logger.info("✨✨------------ Home Video Cart Flow End ------------✨✨");
    }

    @Test(priority = 2, retryAnalyzer = RetryAnalyzer.class, description = "Verify catalog add-to-cart functionality through search flow [Steps:- Search >> Video Tab >> VideoFeed >> Collection >> Add to cart || Search >> Sample Tab >> Collection >> Add to cart || Search>>Seller Tab>> Seller Card >>Seller Page >> Add to cart]")
    public void SearchCartFlow() throws InterruptedException {
        SearchPage search = new SearchPage(driver);

        logger.info("✨✨------------ Search Cart Flow start ------------✨✨");

        // Click on the search icon
        search.SearchProduct("Cotton Saree");

        // Video Tab
        search.VideoTab();

        // Play Video
        search.PlayVideo();

        // Video Enquiry
        search.VideoToCollection();

        // Catalog Enquiry
        search.CatalogAddToCart();

        // Pay Cart
        search.PayCartPage();

        // Back to Search
        search.Back();
        search.Back();
        search.Back();

        // Sample Tab
        search.SampleTab();

        // Sample Enquiry
        search.SampleToCollection();

        // Catalog Enquiry
        search.CatalogAddToCart();

        // Pay Cart
        search.PayCartPage();

        search.Back();
        search.Back();

        // Sample Tab
        search.SellerTab();

        search.SellerCard();

        search.SellerPageCoachMark();

        search.CatalogTabClick();

        // Catalog Enquiry
        search.CatalogAddToCart();

        // Pay Cart
        search.PayCartPage();

        logger.info("✨✨------------ Search Cart Flow End ------------✨✨");

    }

    @Test(priority = 3, retryAnalyzer = RetryAnalyzer.class, description = "Verify Homepage cart functionality [Steps:- Homepage >> CartPage]")
    public void HomepageCartFlow() {
        HomePage home = new HomePage(driver);

        logger.info("✨✨------------ HomePage Cart Flow Start ------------✨✨");

        home.HomeWait();

        home.CartButton();

        home.CartPageCheck();

        home.PayCartPage();

        logger.info("✨✨------------ HomePage Cart Flow End ------------✨✨");
    }

    @Test(priority = 4, retryAnalyzer = RetryAnalyzer.class, description = "Verify Homepage cart functionality [Steps:- Homepage >> OrderTab >> CartPage]")
    public void OrderpageCartFlow() {
        HomePage home = new HomePage(driver);

        logger.info("✨✨------------ OrderTab Cart Flow Start ------------✨✨");

        home.HomeWait();

        home.OrderTab();

        home.OrderTabCartButton();

        home.CartPageCheck();

        home.PayCartPage();

        logger.info("✨✨------------ OrderTab Cart Flow End ------------✨✨");
    }

}
```

### `src/test/java/Bizupautomation/testCases/version_151/TestFilters.java`

_88 lines_

```java
package Bizupautomation.testCases.version_151;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.testng.annotations.Test;
import org.testng.annotations.BeforeMethod;
import Bizupautomation.testUtils.Base;
import Bizupautomation.testUtils.RetryAnalyzer;
import buyer.pageObjects.HomePage;
import buyer.pageObjects.VideoPage;

public class TestFilters extends Base {

	private static final Logger logger = LogManager.getLogger(TestFilters.class); // Logger instance

	static {
		// Force log4j2 to initialize at class load time
		System.setProperty("log4j2.debug", "true");
		logger.info("TestFilters class initialized ✅");
	}

	@BeforeMethod
	public void setupMethod() {
		// Reset app state before each test method
		if (driver != null) {
			try {
				// Restart the app to ensure a clean state for each test
				driver.terminateApp("com.sot.bizup.debug");
				driver.activateApp("com.sot.bizup.debug");
				Thread.sleep(2000); // Give app time to stabilize
				logger.info("App restarted before test method ✅");
			} catch (Exception e) {
				logger.error("Error resetting app state: " + e.getMessage());
			}
		}
	}

	@Test(priority = 1, retryAnalyzer = RetryAnalyzer.class, description = "Verify home page filters reset functionality")
	public void HomeReset() throws InterruptedException {
		HomePage home = new HomePage(driver);

		logger.info("✨✨------------ Home Filter Reset Flow start ------------✨✨");

		home.HomeWait();

		// ---------- Product reset message check
		home.HomeClearFilters();

		home.HomeProductSelect("Shirts");

		home.GenderFilter("Women");

		home.ResetMsg();

		logger.info("✨✨------------ Home Filter Reset Flow End ------------✨✨");
	}

	@Test(priority = 2, retryAnalyzer = RetryAnalyzer.class, description = "Verify video page filters reset functionality")
	public void VideoReset() throws InterruptedException {
		VideoPage video = new VideoPage(driver);

		logger.info("✨✨------------ VideoFeed Filter Reset Flow start ------------✨✨");

		video.HomeToVideoFeed();

		// ---------- Product reset message check
		video.VideoClearFilters();

		video.VideoPriceSelect("200 and below");

		video.VideoProductSelect("Silk Saree", "सिल्क साड़ी");

		video.ResetMsg();

		// ---------- Price reset mesage check
		video.VideoClearFilters();

		video.VideoProductSelect("Silk Saree", "सिल्क साड़ी");

		video.VideoPriceSelect("200 and below");

		video.ResetMsg();

		logger.info("✨✨------------ VideoFeed Filter Reset Flow End ------------✨✨");

	}

}
```

### `src/test/java/Bizupautomation/testCases/version_151/TestLogin.java`

_57 lines_

```java
package Bizupautomation.testCases.version_151;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import Bizupautomation.testUtils.RetryAnalyzer;
import Bizupautomation.testUtils.Base;
import buyer.pageObjects.LoginPage;

public class TestLogin extends Base {
	private static final Logger logger = LogManager.getLogger(TestLogin.class); // Logger instance

	static {
		// Force log4j2 to initialize at class load time
		System.setProperty("log4j2.debug", "true");
		logger.info("TestLogin class initialized ✅");
	}

	@BeforeMethod
	public void setupMethod() {
		if (driver != null) {
			try {
				driver.terminateApp("com.sot.bizup.debug");
				driver.activateApp("com.sot.bizup.debug");
				Thread.sleep(2000);
				logger.info("App restarted before test method ✅");
			} catch (Exception e) {
				logger.error("Error resetting app state: " + e.getMessage());
			}
		}
	}

	@Test(priority = 1, retryAnalyzer = RetryAnalyzer.class, description = "Verify the language implementation in the login page")
	public void LoginLangCheck() throws InterruptedException {
		LoginPage login = new LoginPage(driver);
		logger.info("✨✨------------ Login Language Check Start ------------✨✨");

		login.SelectLanguage();
		login.LoginLang();

		logger.info("✨✨------------ Login Language Check End ------------✨✨");
	}

	@Test(priority = 2, retryAnalyzer = RetryAnalyzer.class, description = "Verify user can successfully login")
	public void LoginFlow() throws InterruptedException {
		LoginPage login = new LoginPage(driver);
		logger.info("✨✨------------ Login Flow Start ------------✨✨");

		login.SelectLanguage();
		login.Login();
		login.Permission();
		login.LoginCheck();

		logger.info("✨✨------------ Login Flow End ------------✨✨");
	}
}
```

### `src/test/java/Bizupautomation/testCases/version_151/TestProfile.java`

_65 lines_

```java
package Bizupautomation.testCases.version_151;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import Bizupautomation.testUtils.RetryAnalyzer;
import Bizupautomation.testUtils.Base;
import buyer.pageObjects.ProfilePage;

public class TestProfile extends Base {

	private static final Logger logger = LogManager.getLogger(TestProfile.class); // Logger instance

	static {
		// Force log4j2 to initialize at class load time
		System.setProperty("log4j2.debug", "true");
		logger.info("TestProfile class initialized ✅");
	}

	@BeforeMethod
	public void setupMethod() {
		// Reset app state before each test method
		if (driver != null) {
			try {
				// Restart the app to ensure a clean state for each test
				driver.terminateApp("com.sot.bizup.debug");
				driver.activateApp("com.sot.bizup.debug");
				Thread.sleep(2000); // Give app time to stabilize
				logger.info("App restarted before test method ✅");
			} catch (Exception e) {
				logger.error("Error resetting app state: " + e.getMessage());
			}
		}
	}

	@Test(priority = 1, retryAnalyzer = RetryAnalyzer.class, description = "Verify profile functionality [Steps:- Home >> Profile >> Edit Profile >> Refer >> Setting]")
	public void ProfileFlow() throws InterruptedException {

		ProfilePage profilePage = new ProfilePage(driver);

		logger.info("✨✨------------ Profile Flow start ------------✨✨");

		// Navigate to profile page
		profilePage.Profile();

		// Add small waits between actions to ensure stability
		Thread.sleep(1000);

		// Edit profile
		profilePage.EditProfile("Test Seller", "Test Shop", "Delhi");
		Thread.sleep(1000);

		// Refer
		profilePage.Refer();
		Thread.sleep(1000);

		// Setting
		profilePage.Setting();
		Thread.sleep(1000);

		logger.info("✨✨------------ Profile Flow End ------------✨✨");

	}
}
```

### `src/test/java/Bizupautomation/testCases/version_151/TestSearchSellerChat.java`

_61 lines_

```java
package Bizupautomation.testCases.version_151;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import Bizupautomation.testUtils.RetryAnalyzer;
import Bizupautomation.testUtils.Base;
import buyer.pageObjects.SearchPage;

public class TestSearchSellerChat extends Base {

    private static final Logger logger = LogManager.getLogger(TestSearchSellerChat.class); // Logger instance

    static {
        // Force log4j2 to initialize at class load time
        System.setProperty("log4j2.debug", "true");
        logger.info("TestSearchSellerChat class initialized ✅");
    }

    @BeforeMethod
    public void setupMethod() {
        // Reset app state before each test method
        if (driver != null) {
            try {
                // Restart the app to ensure a clean state for each test
                driver.terminateApp("com.sot.bizup.debug");
                driver.activateApp("com.sot.bizup.debug");
                Thread.sleep(2000); // Give app time to stabilize
                logger.info("App restarted before test method ✅");
            } catch (Exception e) {
                logger.error("Error resetting app state: " + e.getMessage());
            }
        }
    }

    @Test(priority = 1, retryAnalyzer = RetryAnalyzer.class, description = "Verify enquiry functionality through search flow [Steps:- Search >> Seller Tab >> Seller Page >> Chat Button Click >> Chat Page]")
    public void SearchSellerChatFlow() throws InterruptedException {
        SearchPage search = new SearchPage(driver);

        logger.info("✨✨------------ Search Seller Chat Flow start ------------✨✨");

        // Click on the search icon
        search.SearchProduct("Saree");

        search.SellerTab();

        // Seller Card
        search.SellerCard();

        // Catalog Select
        search.CatalogSelect();

        // Seller Enquiry
        search.SellerEnquiry();

        logger.info("✨✨------------ Search Seller Chat Flow End ------------✨✨");

    }

}
```

### `src/test/java/Bizupautomation/testData/Events.json`

_257 lines_

```json
{
	"events": {
		"LoginLanguage": [
			{
				"id": "lang_hindi",
				"event": "login_lang_hindi",
				"locator": "com.sot.bizup.debug:id/ivHindiBg"
			},
			{
				"id": "lang_english",
				"event": "login_lang_english",
				"locator": "com.sot.bizup.debug:id/ivEnglishBg"
			},
			{
				"id": "lang_continue",
				"event": "login_lang_continue",
				"locator": "com.sot.bizup.debug:id/mbContinue"
				
			}
		],
		"LoginPage": [
			{
				"id": "login_number",
				"event": "send_otp_btn_clicked"
			}
		],
		"HomePage": {
			"general": [
				{
					"id": "home_view",
					"event": "home_page_viewed"
				},
				{
					"id": "outside_filter",
					"event": "product_clicked"
				},
				{
					"id": "banner",
					"event": "banner_item_click"
				}
			],
			"gender_filters": [
				{
					"id": "all",
					"event": "suitable_filter_selected",
					"value": "all"
				},
				{
					"id": "men",
					"event": "suitable_filter_selected",
					"value": "men"
				},
				{
					"id": "women",
					"event": "suitable_filter_selected",
					"value": "women"
				}
			],
			"product_filters": [
				{
					"id": "product",
					"event": "product_filter_clicked"
				},
				{
					"id": "product_view",
					"event": "product_page_viewed"
				}
			],
			"price_filters": [
				{
					"id": "price",
					"event": "price_filter_clicked"
				},
				{
					"id": "price_view",
					"event": "price_filter_viewed"
				}
			],
			"city_filters": [
				{
					"id": "city",
					"event": "city_filter_clicked"
				},
				{
					"id": "city_view",
					"event": "city_page_viewed"
				}
			]
		},
		"SearchPage": {
			"general": [
				{
					"id": "input",
					"event": "clicked_search"
				},
				{
					"id": "video_recomm_chip",
					"event": "clicked_search_video_chip"
				},
				{
					"id": "video_play",
					"event": "clicked_search_video_image"
				},
				{
					"id": "sample_recomm_chip",
					"event": "clicked_search_chip"
				},
				{
					"id": "sample_full_view_open",
					"event": "clicked_search_image"
				},
				{
					"id": "sample_full_view_close",
					"event": "search_image_close"
				},
				{
					"id": "seller_card",
					"event": "search_result_seller_clicked"
				}
			],
			"video_tab": [
				{
					"id": "view",
					"event": "search_video_page_viewed"
				},
				{
					"id": "results",
					"event": "search_video_result_visible"
				}
			],
			"sample_tab": [
				{
					"id": "view",
					"event": "search_page_viewed"
				},
				{
					"id": "results",
					"event": "search_result_visible"
				}
			],
			"sample_order": [
				{
					"id": "product_click",
					"event": "clicked_search_product"
				},
				{
					"id": "sample_order_chat",
					"event": "super_enquiry"
				}
			]
		},
		"ProfilePage": [
			{
				"id": "icon",
				"event": "clicked_profile"
			},
			{
				"id": "refer",
				"event": "refer_screen_viewed"
			},
			{
				"id": "refer_button",
				"event": "refer_button_clicked"
			},
			{
				"id": "setting",
				"event": "setting_clicked"
			},
			{
				"id": "edit",
				"event": "edit_details_clicked"
			},
			{
				"id": "edit_update",
				"event": "user_profile_update"
			},
			{
				"id": "profile_lang_hindi",
				"event": "profile_lang_hindi"
			},
			{
				"id": "profile_lang_english",
				"event": "profile_lang_english"
			}
		],
		"VideoPage": {
			"VideoPageInitial": [
				{
					"id": "view",
					"event": "video_page_viewed"
				},
				{
					"id": "subtitle",
					"event": "video_subtitle_disabled"
				},
				{
					"id": "wait_time",
					"event": "event_video_play_wait_time"
				}
			],
			"productfilter": [
				{
					"id": "filter",
					"event": "product_search_filter_clicked"
				},
				{
					"id": "view",
					"event": "video_product_page_viewed"
				}
			],
			"cityfilter": [
				{
					"id": "filter",
					"event": "product_price_filter_clicked"
				},
				{
					"id": "view",
					"event": "price_video_filter_viewed"
				}
			],
			"locationfilter": [
				{
					"id": "filter",
					"event": "location_search_filter_clicked"
				},
				{
					"id": "view",
					"event": "city_video_page_viewed"
				}
			],
			"general": [
				{
					"id": "next",
					"event": "videovariant4_cta4_noclicked"
				},
				{
					"id": "catalog",
					"event": "videovariant4_cta4_yesclicked"
				}
			]
		},
		"CartPage": [
			{
				"id": "page_view",
				"event": "pay_v2_paypage_view"
			},
			{
				"id": "bottom_pay_click",
				"event": "pay_v2_pay_top"
			},
			{
				"id": "popup_pay_click",
				"event": "pay_v2_pay_popup"
			}
		]
	}
}
```

### `src/test/java/Bizupautomation/testData/Seller.json`

_9 lines_

```json
[
    {
        "name": "Sk Shop"
    },

    {
        "name": "Vasudev Sarees"
    }
]
```

### `src/test/java/Bizupautomation/testUtils/AndroidActions.java`

_419 lines_

```java
package Bizupautomation.testUtils;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Properties;
import java.nio.file.Paths;
import javax.mail.AuthenticationFailedException;
import javax.mail.Authenticator;
import javax.mail.Message;
import javax.mail.Multipart;
import javax.mail.PasswordAuthentication;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeBodyPart;
import javax.mail.internet.MimeMessage;
import javax.mail.internet.MimeMultipart;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.commons.io.FileUtils;

import org.openqa.selenium.OutputType;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.appium.java_client.android.AndroidDriver;

import java.text.SimpleDateFormat;
import java.util.Date;

import org.testng.ITestContext;
import org.testng.ITestNGMethod;

import java.util.ArrayList;

public class AndroidActions {

	private static final Logger logger = LogManager.getLogger(AndroidActions.class); // Logger instance

	static {
		// Force log4j2 to initialize at class load time
		System.setProperty("log4j2.debug", "true");
		// logger.info("AndroidActions class initialized ✅");
	}

	// Use static driver reference to match Base class
	static AndroidDriver driver;

	public List<HashMap<String, String>> getJsonData(String jsonFilePath) throws IOException {

		// Covert json file content to json string
		String jsonContent = FileUtils.readFileToString(new File(jsonFilePath), StandardCharsets.UTF_8);

		ObjectMapper mapper = new ObjectMapper();
		List<HashMap<String, String>> data = mapper.readValue(jsonContent,
				new TypeReference<List<HashMap<String, String>>>() {
				});
		return data;
	}

	public String getScreenshotPath(String testCaseName, AndroidDriver driver) throws IOException {
		File source = driver.getScreenshotAs(OutputType.FILE);
		String destinationFile = System.getProperty("user.dir") + "/reports/" + testCaseName + ".png";
		FileUtils.copyFile(source, new File(destinationFile));
		return destinationFile;
		// 1. capture and place in folder
		// 2. extent report pick file and attach to report
	}

	public void Terminate(AndroidDriver driver) {
		driver.terminateApp("com.sot.bizup.debug");
	}

	public void RemoveApp(AndroidDriver driver) {
		driver.removeApp("com.sot.bizup.debug");
	}

	public void Restart(AndroidDriver driver) throws InterruptedException {
		driver.terminateApp("com.sot.bizup.debug");
		driver.activateApp("com.sot.bizup.debug");
		Thread.sleep(3000);
	}

	public static void sendEmailWithAttachment(String toEmail, String subject, String body, String filePath)
			throws IOException {
		// Load properties file dynamically for cross-platform support
		String propertiesPath = System.getProperty("user.dir") + File.separator + "src" + File.separator + "main"
				+ File.separator + "java" + File.separator + "buyer" + File.separator + "resources" + File.separator
				+ "data.properties";

		Properties prop = new Properties();
		try (FileInputStream fis = new FileInputStream(propertiesPath)) {
			prop.load(fis);
		}

		String fromEmail = prop.getProperty("EMAIL_USERNAME");
		String password = prop.getProperty("EMAIL_PASSWORD");

		if (fromEmail == null || password == null) {
			throw new IllegalArgumentException("EMAIL_USERNAME or EMAIL_PASSWORD environment variables are not set.");
		}

		if (toEmail == null || toEmail.isEmpty()) {
			throw new IllegalArgumentException("Recipient email address (toEmail) cannot be null or empty.");
		}

		// SMTP server configuration
		Properties props = new Properties();
		props.put("mail.smtp.host", "smtp.gmail.com");
		props.put("mail.smtp.port", "587");
		props.put("mail.smtp.auth", "true");
		props.put("mail.smtp.starttls.enable", "true");

		// Create session
		Session session = Session.getInstance(props, new Authenticator() {
			@Override
			protected PasswordAuthentication getPasswordAuthentication() {
				return new PasswordAuthentication(fromEmail, password);
			}
		});

		try {
			// Create email message
			Message message = new MimeMessage(session);
			message.setFrom(new InternetAddress(fromEmail));
			message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(toEmail));
			message.setSubject(subject);

			// Create email body part with HTML content
			MimeBodyPart messageBodyPart = new MimeBodyPart();
			messageBodyPart.setContent(body, "text/html; charset=utf-8"); // ✅ Ensures HTML is rendered properly

			// Add attachment
			MimeBodyPart attachmentPart = new MimeBodyPart();
			File file = new File(filePath);
			if (!file.exists()) {
				throw new Exception("Attachment file not found: " + filePath);
			}
			attachmentPart.attachFile(filePath);

			// Combine parts
			Multipart multipart = new MimeMultipart();
			multipart.addBodyPart(messageBodyPart);
			multipart.addBodyPart(attachmentPart);

			// Set content
			message.setContent(multipart);

			// Send email
			Transport.send(message);
			logger.info("✨✨ Email with attachment sent successfully! ✅");
		} catch (AuthenticationFailedException e) {
			logger.error("❌ Authentication failed! Check your email credentials or enable App Passwords.");
			e.printStackTrace();
		} catch (Exception e) {
			logger.error("❌ Error occurred while sending email: " + e.getMessage());
			e.printStackTrace();
		}
	}

	public static Properties loadProperties() {
		try {
			String propertiesPath = System.getProperty("user.dir") + File.separator + "src" + File.separator + "main"
					+ File.separator + "java" + File.separator + "buyer" + File.separator + "resources" + File.separator
					+ "data.properties";
			Properties prop = new Properties();
			try (FileInputStream fis = new FileInputStream(propertiesPath)) {
				prop.load(fis);
			}
			return prop;
		} catch (Exception e) {
			logger.error("Error loading properties: " + e.getMessage());
			e.printStackTrace();
			return new Properties(); // Return empty properties as fallback
		}
	}

	public static class TestStatistics {
		public int totalTests;
		public int passedTests;
		public int failedTests;
		public int skippedTests;

		public TestStatistics(int totalTests, int passedTests, int failedTests, int skippedTests) {
			this.totalTests = totalTests;
			this.passedTests = passedTests;
			this.failedTests = failedTests;
			this.skippedTests = skippedTests;
		}
	}

	public static TestStatistics getTestStatistics(ITestContext context) {
		int totalTests = context.getAllTestMethods().length;
		int passedTests = context.getPassedTests().size();
		int failedTests = (int) context.getFailedTests().getAllResults().stream()
				.filter(result -> !result.wasRetried())
				.count();
		int skippedTests = (int) context.getSkippedTests().getAllResults().stream()
				.filter(result -> !result.wasRetried())
				.count();
		return new TestStatistics(totalTests, passedTests, failedTests, skippedTests);
	}

	public static String buildEmailBody(ITestContext context, String appVersionInfo, Properties prop) {
		String testName = context.getCurrentXmlTest().getName();
		if (testName.matches(".*-\\d+$")) {
			testName = testName.replaceAll("-\\d+$", "");
		}

		String BSEmail = prop.getProperty("BROWSERSTACK_EMAIL", "Not Provided");
		String BS_BUILD_ID = prop.getProperty("BROWSERSTACK_BUILD_ID", "Unknown_Build_ID");
		String BS_DASHBOARD_LINK = "https://app-automate.browserstack.com/dashboard/v2/builds/" + BS_BUILD_ID;

		if (BS_BUILD_ID.equals("Unknown_Build_ID")) {
			logger.error("Warning: BrowserStack Build ID is missing. Check data.properties!");
		}

		TestStatistics stats = getTestStatistics(context);

		StringBuilder body = new StringBuilder();
		body.append("<html><body style='font-family: Arial, sans-serif;'>");
		body.append("<h2 style='color: #2E86C1; text-align: center;'>🔹🔹 Test Automation Summary 🔹🔹</h2>");
		body.append("<h3 style='color: #1F618D; text-align: center;'>📱 " + appVersionInfo + " 📱</h3>");
		body.append("<h2 style='color: #2E86C1; text-align: center;'>🚀 Test Name : <b>" + testName
				+ "</b> 🚀</h2>");

		body.append(
				"<table border='1' cellpadding='8' cellspacing='0' style='border-collapse: collapse; width: 100%; max-width: 600px;'>");
		body.append("<tr style='background-color: #2E86C1; color: white;'>");
		body.append("<th>📌 Metric</th><th>📊 Count</th>");
		body.append("</tr>");
		body.append("<tr><td>Total Tests</td><td><b>" + stats.totalTests + "</b></td></tr>");
		body.append("<tr><td style='color: green;'>✅ Passed</td><td><b>" + stats.passedTests + "</b></td></tr>");
		body.append("<tr><td style='color: red;'>❌ Failed</td><td><b>" + stats.failedTests + "</b></td></tr>");
		body.append("<tr><td style='color: orange;'>⚠️ Skipped</td><td><b>" + stats.skippedTests + "</b></td></tr>");
		body.append("</table><br>");

		body.append("<h3>📋 Detailed Test Case Report 📋</h3>");
		body.append(
				"<table border='1' cellpadding='8' cellspacing='0' style='border-collapse: collapse; width: 100%; max-width: 800px;'>");
		body.append("<tr style='background-color: #2E86C1; color: white;'>");
		body.append("<th>🔢 S No. </th><th>📝 Test Case Name</th><th>📄 Description</th><th>📌 Status</th>");
		body.append("</tr>");

		int index = 1;
		for (ITestNGMethod method : context.getAllTestMethods()) {
			String testCaseName = method.getMethodName();
			String description = method.getDescription();
			String status = "✅ Passed";
			if (context.getFailedTests().getResults(method).stream().anyMatch(result -> !result.wasRetried())) {
				status = "❌ Failed";
			} else if (context.getSkippedTests().getResults(method).stream()
					.anyMatch(result -> !result.wasRetried())) {
				status = "⚠️ Skipped";
			}

			body.append("<tr>");
			body.append("<td>" + index++ + "</td>");
			body.append("<td><b>" + testCaseName + "</b></td>");
			body.append(
					"<td>" + (description == null || description.isEmpty() ? "No description provided" : description)
							+ "</td>");
			body.append("<td style='font-weight: bold; color: "
					+ (status.contains("Failed") ? "red" : status.contains("Skipped") ? "orange" : "green") + ";'>"
					+ status + "</td>");
			body.append("</tr>");
		}
		body.append("</table><br>");

		if (stats.failedTests > 0) {
			body.append("<h3 style='color: red;'>🚨🚨 Some test cases failed 🚨🚨</h3>");
		} else if (stats.skippedTests > 0) {
			body.append("<h3 style='color: orange;'>⚠️⚠️ All test cases completed, but some were skipped! ⚠️⚠️</h3>");
		} else if (stats.passedTests == stats.totalTests) {
			body.append("<h3 style='color: green;'>🎉🎉 All test cases passed successfully 🎉🎉</h3>");
		}

		body.append("<h3><b>🌐 BrowserStack Build Video Link:</b> <a href='" + BS_DASHBOARD_LINK
				+ "' target='_blank'>Click Here</a></h3>");
		body.append("<h3><b>🔑 Login Email: </b>" + BSEmail + "</h3>");
		body.append("<p>📎 Please find the attached test report and log file for detailed results.</p>");
		body.append("<p>Regards,<br><b>QA Automation Team</b></p>");
		body.append("</body></html>");

		return body.toString();
	}

	public static String generateReportFilePath() {
		SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd_HH");
		String timestamp = sdf.format(new Date());

		return Paths.get(System.getProperty("user.dir"), "reports", "TestReport_" + timestamp + ".html").toString();
	}

	public static void sendReportEmail(String toEmail, String subject, String body, String attachmentPath) {
		try {
			// Assuming sendEmailWithAttachment is defined elsewhere (e.g., in Listeners or
			// another util)
			Listeners.sendEmailWithAttachment(toEmail, subject, body, attachmentPath);
		} catch (Exception e) {
			logger.error("Error sending email: " + e.getMessage());
			e.printStackTrace();
		}
	}

	public static void sendEmailWithMultipleAttachments(String toEmail, String subject, String body,
			List<String> filePaths)
			throws IOException {
		// Load properties file dynamically for cross-platform support
		String propertiesPath = System.getProperty("user.dir") + File.separator + "src" + File.separator + "main"
				+ File.separator + "java" + File.separator + "buyer" + File.separator + "resources" + File.separator
				+ "data.properties";

		Properties prop = new Properties();
		try (FileInputStream fis = new FileInputStream(propertiesPath)) {
			prop.load(fis);
		}

		String fromEmail = prop.getProperty("EMAIL_USERNAME");
		String password = prop.getProperty("EMAIL_PASSWORD");

		if (fromEmail == null || password == null) {
			throw new IllegalArgumentException("EMAIL_USERNAME or EMAIL_PASSWORD environment variables are not set.");
		}

		if (toEmail == null || toEmail.isEmpty()) {
			throw new IllegalArgumentException("Recipient email address (toEmail) cannot be null or empty.");
		}

		// SMTP server configuration
		Properties props = new Properties();
		props.put("mail.smtp.host", "smtp.gmail.com");
		props.put("mail.smtp.port", "587");
		props.put("mail.smtp.auth", "true");
		props.put("mail.smtp.starttls.enable", "true");

		// Create session
		Session session = Session.getInstance(props, new Authenticator() {
			@Override
			protected PasswordAuthentication getPasswordAuthentication() {
				return new PasswordAuthentication(fromEmail, password);
			}
		});

		try {
			// Create email message
			Message message = new MimeMessage(session);
			message.setFrom(new InternetAddress(fromEmail));
			message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(toEmail));
			message.setSubject(subject);

			// Create email body part with HTML content
			MimeBodyPart messageBodyPart = new MimeBodyPart();
			messageBodyPart.setContent(body, "text/html; charset=utf-8"); // ✅ Ensures HTML is rendered properly

			// Combine parts
			Multipart multipart = new MimeMultipart();
			multipart.addBodyPart(messageBodyPart);

			// Add all attachments
			for (String filePath : filePaths) {
				File file = new File(filePath);
				if (file.exists()) {
					MimeBodyPart attachmentPart = new MimeBodyPart();
					attachmentPart.attachFile(filePath);
					multipart.addBodyPart(attachmentPart);
					logger.info("Added attachment: " + filePath);
				} else {
					logger.error("Attachment file not found: " + filePath);
				}
			}

			// Set content
			message.setContent(multipart);

			// Send email
			Transport.send(message);
			logger.info("✨✨ Email with multiple attachments sent successfully! ✅");
		} catch (AuthenticationFailedException e) {
			logger.error("❌ Authentication failed! Check your email credentials or enable App Passwords.");
			e.printStackTrace();
		} catch (Exception e) {
			logger.error("❌ Error occurred while sending email: " + e.getMessage());
			e.printStackTrace();
		}
	}

	public static String generateCurrentLogFilePath() {
		SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd_HH");
		String timestamp = sdf.format(new Date());

		return Paths.get(System.getProperty("user.dir"), "logs", "TestLogs_" + timestamp + ".log").toString();
	}

	public static void sendReportEmailWithLogs(String toEmail, String subject, String body, String reportPath) {
		try {
			// Get the current log file
			String logFilePath = generateCurrentLogFilePath();

			// Create a list of attachments
			List<String> attachments = new ArrayList<>();
			attachments.add(reportPath);
			attachments.add(logFilePath);

			// Send email with multiple attachments
			sendEmailWithMultipleAttachments(toEmail, subject, body, attachments);
			logger.info("✅ Email sent with test report and logs!");
		} catch (Exception e) {
			logger.error("❌ Error sending email with logs: " + e.getMessage());
			e.printStackTrace();
		}
	}

}
```

### `src/test/java/Bizupautomation/testUtils/Base.java`

_182 lines_

```java
package Bizupautomation.testUtils;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.time.Duration;
import java.util.Properties;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.testng.annotations.AfterSuite;
import org.testng.annotations.BeforeSuite;

import io.appium.java_client.android.AndroidDriver;
import io.appium.java_client.android.options.UiAutomator2Options;
import io.appium.java_client.service.local.AppiumDriverLocalService;
import io.appium.java_client.service.local.AppiumServiceBuilder;

public class Base extends AndroidActions {

	private static final Logger logger = LogManager.getLogger(Base.class); // Logger instance

	static {
		// Force log4j2 to initialize at class load time
		System.setProperty("log4j2.debug", "true");
		logger.info("Base class initialized ✅");
	}

	public static AndroidDriver driver;
	protected static AppiumDriverLocalService service;
	private static Properties prop;

	// ------ Local Appium File Path -----
	public static String NODE_JS_MAIN_PATH = "C:\\Users\\HP\\AppData\\Roaming\\npm\\node_modules\\appium\\build\\lib\\main.js";

	// ------ Jenkins Appium File Path -----
	// private static final String NODE_JS_MAIN_PATH = "/home/ubuntu/.nvm/versions/node/v20.15.0/lib/node_modules/appium/build/lib/main.js";

	public static String appVersionMessage = "Running tests for app version: Local Execution"; // Default message

	@BeforeSuite(alwaysRun = true)
	public void configureAppium() throws URISyntaxException, IOException {
		// Load properties using the static method from AndroidActions
		prop = AndroidActions.loadProperties();
		if (prop == null || prop.isEmpty()) {
			throw new RuntimeException(
					"Failed to load properties from data.properties. Check file path and contents.");
		}

		loadBrowserStackConfig(); // Load YAML config

		// Print which app is running
		String browserStackConfig = System.getProperty("browserstack.config");
		// Simple condition to print the correct app version
		if ("browserstack_app151.yml".equals(browserStackConfig)) {
			logger.info("✨✨✨------------ Running tests on App Version: 3.0.4 (151) -----------✨✨✨");
			appVersionMessage = "🔹🔹 Test Executed on App Version: 3.0.4 (151) 🔹🔹";
		} else if ("browserstack_app148.yml".equals(browserStackConfig)) {
			logger.info("✨✨✨------------ Running tests on App Version: 3.0.1 (148) -----------✨✨✨");
			appVersionMessage = "🔹🔹 Test Executed on App Version: 3.0.1 (148) 🔹🔹";
		} else if ("browserstack_app143.yml".equals(browserStackConfig)) {
			logger.info("✨✨✨------------ Running tests on App Version: 2.16.4 (143) ----------✨✨✨");
			appVersionMessage = "🔹🔹 App Version: 2.16.4 (143) 🔹🔹";
		} else {
			logger.info("Running tests for app: Local Execution");
		}

		String ipAddress = System.getProperty("ipAddress") != null ? System.getProperty("ipAddress")
				: prop.getProperty("ipAddress");
		String port = prop.getProperty("port");

		startAppiumServer(ipAddress, Integer.parseInt(port));

		// Set capabilities
		UiAutomator2Options options = new UiAutomator2Options();
		// options.setDeviceName(deviceName);
		// options.setApp(APP_PATH); // Uncomment if needed

		driver = new AndroidDriver(service.getUrl(), options);
		driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(10));

		logger.info("✅ Base constructor called. Driver initialized: " + (driver != null));
	}

	private void loadBrowserStackConfig() {
		try {
			// Get YAML file from system property or default to browserstack_app1.yml
			String yamlFile = System.getProperty("browserstack.config", "browserstack_app151.yml");
			logger.info("Loading BrowserStack config: " + yamlFile);
		} catch (Exception e) {
			throw new RuntimeException("Failed to load YAML file: " + e);
		}
	}

	private void startAppiumServer(String ipAddress, int port) {
		if (service == null) {
			service = new AppiumServiceBuilder().withAppiumJS(new File(NODE_JS_MAIN_PATH)).withIPAddress(ipAddress)
					.usingPort(port).build();
			service.start();
		}
	}

	@AfterSuite(alwaysRun = true)
	public void tearDown() {
		if (driver != null) {
			driver.quit();
		}
		if (service != null) {
			service.stop();
		}
	}
}

// ----------------------------------------------------------------------------------------------------

// --------------------------------------- Local
// ------------------------------------------
// package Bizupautomation.testUtils;

// import java.io.File;
// import java.io.FileInputStream;
// import java.io.IOException;
// import java.net.URISyntaxException;
// import java.time.Duration;
// import java.util.Properties;

// import org.testng.annotations.AfterClass;
// import org.testng.annotations.BeforeClass;

// import io.appium.java_client.android.AndroidDriver;
// import io.appium.java_client.android.options.UiAutomator2Options;
// import io.appium.java_client.service.local.AppiumDriverLocalService;
// import io.appium.java_client.service.local.AppiumServiceBuilder;

// public class Base extends AndroidActions {

// public static AndroidDriver driver;
// public AppiumDriverLocalService service;
// public static String NodeJsMainPath =
// "C:\\\\Users\\\\lenovo\\\\AppData\\\\Roaming\\\\npm\\\\node_modules\\\\appium\\\\build\\\\lib\\\\main.js";
// public static String App =
// "C:\\Users\\lenovo\\eclipse-workspace\\bizup\\src\\test\\java\\resources\\Bizup-2.15.0-debug.apk";

// @BeforeClass(alwaysRun = true)
// public void ConfigureAppium() throws URISyntaxException, IOException {
// // Run appium server automatically
// Properties prop = new Properties();
// FileInputStream fis = new FileInputStream(
// System.getProperty("user.dir") +
// "\\src\\main\\java\\buyer\\resources\\data.properties");
// prop.load(fis);
// String ipAddress = System.getProperty("ipAddress") != null ?
// System.getProperty("ipAddress")
// : prop.getProperty("ipAddress");
// // String ipAddress = prop.getProperty("ipAddress");
// String port = prop.getProperty("port");
// String Device1 = prop.getProperty("Device1");

// service = new AppiumServiceBuilder().withAppiumJS(new
// File(NodeJsMainPath)).withIPAddress(ipAddress)
// .usingPort(Integer.parseInt(port)).build();

// // Create capablities
// UiAutomator2Options options = new UiAutomator2Options();
// options.setDeviceName(Device1);
// // options.setApp(App);

// driver = new AndroidDriver(service.getUrl(), options);
// driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(10));

// }

// @AfterClass(alwaysRun = true)
// public void tearDown() {
// if (driver != null) {
// driver.quit();
// }
// if (service != null) {
// service.stop();
// }
// }

// }
```

### `src/test/java/Bizupautomation/testUtils/ExtentReporterNG.java`

_48 lines_

```java
package Bizupautomation.testUtils;

import java.text.SimpleDateFormat;
import java.util.Date;

import com.aventstack.extentreports.ExtentReports;
import com.aventstack.extentreports.reporter.ExtentSparkReporter;

public class ExtentReporterNG {

	static ExtentReports extent;

//	public static ExtentReports getReporterObject() {
//		// ExtentReport, ExtentSparkReporter
//		String path = System.getProperty("user.dir") + "\\reports\\index.html";
//		ExtentSparkReporter reporter = new ExtentSparkReporter(path);
//		reporter.config().setReportName("Test Automation Report");
//		reporter.config().setDocumentTitle("Bizup Test");
//
//		extent = new ExtentReports();
//		extent.attachReporter(reporter);
//		extent.setSystemInfo("TestAutomation", "BuyerApp");
//
//		return extent;
//
//	}

	public static ExtentReports getReporterObject() {
		// Generate a timestamp for the report file name
		SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd_HH");
		String timestamp = sdf.format(new Date());

		// Dynamic report file path with timestamp
		String path = System.getProperty("user.dir") + "\\reports\\TestReport_" + timestamp + ".html";

		ExtentSparkReporter reporter = new ExtentSparkReporter(path);
		reporter.config().setReportName("Test Automation Report");
		reporter.config().setDocumentTitle("Bizup Test Report");

		extent = new ExtentReports();
		extent.attachReporter(reporter);
		extent.setSystemInfo("Test Automation", "BuyerApp");
		extent.setSystemInfo("Generated On", new Date().toString()); // Adds a timestamp to the report's system info

		return extent;
	}

}
```

### `src/test/java/Bizupautomation/testUtils/Listeners.java`

_144 lines_

```java
package Bizupautomation.testUtils;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import org.testng.ISuite;
import org.testng.ISuiteListener;
import org.testng.ITestContext;
import org.testng.ITestListener;
import org.testng.ITestResult;

import com.aventstack.extentreports.ExtentReports;
import com.aventstack.extentreports.ExtentTest;
import com.aventstack.extentreports.Status;

import io.appium.java_client.android.AndroidDriver;

public class Listeners extends AndroidActions implements ITestListener, ISuiteListener {

	private static final Logger logger = LogManager.getLogger(Listeners.class); // Logger instance

	static {
		// Force log4j2 to initialize at class load time
		System.setProperty("log4j2.debug", "true");
		// logger.info("Listeners class initialized ✅");
	}

	ExtentReports extent = ExtentReporterNG.getReporterObject();
	private Map<String, ExtentTest> testMap = new HashMap<>(); // Map to track ExtentTest instances
	private List<String> failedTestCases = new ArrayList<>();
	private List<String> failedErrorMessages = new ArrayList<>();
	private boolean hasFailedOrSkippedTests = false;

	@Override
	public void onTestStart(ITestResult result) {
		String testName = result.getMethod().getMethodName();
		// If test already exists (retry case), reuse it; otherwise, create a new one
		if (!testMap.containsKey(testName)) {
			testMap.put(testName, extent.createTest(testName));
		}
	}

	@Override
	public void onTestSuccess(ITestResult result) {
		String testName = result.getMethod().getMethodName();
		ExtentTest test = testMap.get(testName);
		test.log(Status.PASS, "Test Passed");
	}

	@Override
	public void onTestFailure(ITestResult result) {
		String testName = result.getMethod().getMethodName();
		ExtentTest test = testMap.get(testName);
		test.fail(result.getThrowable());
		hasFailedOrSkippedTests = true;

		// Use the static driver from Base class
		AndroidDriver driver = Base.driver;

		if (driver != null) {
			try {
				String screenshotPath = getScreenshotPath(testName, driver);
				test.addScreenCaptureFromPath(screenshotPath, testName + " failed");
			} catch (Exception e) {
				logger.error("Error capturing screenshot: " + e.getMessage());
				e.printStackTrace();
			}
		} else {
			logger.error("Skipping screenshot: Driver is null.");
		}

		// Add failed test case to list
		failedTestCases.add(testName);
		failedErrorMessages.add(result.getThrowable().getMessage());
	}

	@Override
	public void onTestSkipped(ITestResult result) {
		String testName = result.getMethod().getMethodName();
		ExtentTest test = testMap.get(testName);
		if (result.wasRetried()) {
			logger.warn("⏳ Test retried and now failed: " + testName);
			test.log(Status.FAIL, "Test failed after retry");
			result.setStatus(ITestResult.FAILURE);
		} else {
			logger.error("⚠️ Test Skipped: " + testName);
			test.log(Status.SKIP, "Test Skipped");
		}
		hasFailedOrSkippedTests = true;
	}

	@Override
	public void onFinish(ITestContext context) {
		extent.flush();
		// logger.info("Test context finished: " + context.getName());
	}

	@Override
	public void onStart(ISuite suite) {
		logger.info("Test suite started: " + suite.getName());
	}

	@Override
	public void onFinish(ISuite suite) {
		try {
			extent.flush();

			// Only send email if there are failed or skipped tests across the entire suite
			if (hasFailedOrSkippedTests) {
				String appVersionInfo = Base.appVersionMessage;
				// String appVersionInfo = "Demo Version";
				Properties prop = AndroidActions.loadProperties();

				// Get the last test context from the suite
				ITestContext lastContext = suite.getResults().values().iterator().next().getTestContext();
				String emailBody = AndroidActions.buildEmailBody(lastContext, appVersionInfo, prop);
				String reportFilePath = AndroidActions.generateReportFilePath();
				logger.info("Report will be saved at: " + reportFilePath);

				// AndroidActions.sendReportEmailWithLogs(
				// 		"shubham.bizup@gmail.com, soumya@bizup.app, nikhil.mathew@bizup.app, naman.jawa@bizup.app, ankit.yadav@bizup.app",
				// 		"🚀 Bizup Buyer App Test Execution Report",
				// 		emailBody,
				// 		reportFilePath);

						AndroidActions.sendReportEmailWithLogs(
						"shubham.bizup@gmail.com",
						"🚀 Bizup Buyer App Test Execution Report",
						emailBody,
						reportFilePath);
			} else {
				logger.error("No failed test cases across the entire suite. Email not sent.");
			}
		} catch (Exception e) {
			System.err.println("Error in onFinish(): " + e.getMessage());
			e.printStackTrace();
		}
	}
}
```

### `src/test/java/Bizupautomation/testUtils/RetryAnalyzer.java`

_33 lines_

```java
package Bizupautomation.testUtils;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.testng.IRetryAnalyzer;
import org.testng.ITestResult;

public class RetryAnalyzer implements IRetryAnalyzer {

    private static final Logger logger = LogManager.getLogger(RetryAnalyzer.class); // Logger instance

    static {
        // Force log4j2 to initialize at class load time
        System.setProperty("log4j2.debug", "true");
        // logger.info("RetryAnalyzer class initialized ✅");
    }

    private int retryCount = 0;
    private static final int maxRetryCount = 2; // Set the max retry attempts

    @Override
    public boolean retry(ITestResult result) {
        if (retryCount < maxRetryCount) {
            retryCount++;
            logger.info("🔄 Retrying " + result.getName() + " | Attempt " + (retryCount + 1));

            // Ensure the test is NOT marked as skipped
            result.setStatus(ITestResult.FAILURE);
            return true; // Retry the test
        }
        return false; // Stop retrying
    }
}
```

### `testNGSuites/testng_Regression143.xml`

_46 lines_

```xml
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE suite SYSTEM "https://testng.org/testng-1.0.dtd">
<suite name="BizupBuyerApp">

	<listeners>
		<listener class-name="Bizupautomation.testUtils.Listeners" />
	</listeners>

<test name="InstallAndLogin">
	<classes>
		<class name="Bizupautomation.testCases.version_143.TestLogin"/>

	</classes>
</test>

<test name="Filters">
	<classes>
		<class name="Bizupautomation.testCases.version_143.TestFilters"/>

	</classes>
</test>


<test name="SearchSellerChat">
	<classes>
		<class name="Bizupautomation.testCases.version_143.TestSearchSellerChat"/>

	</classes>
</test>

<test name="CartFlow">
	<classes>
		<class name="Bizupautomation.testCases.version_143.TestCartFlow"/>

	</classes>
</test>

<test name="Profile">
		<classes>
<class name="Bizupautomation.testCases.version_143.TestProfile"/>

		</classes>
	</test>
	

</suite> 
```

### `testNGSuites/testng_Regression148.xml`

_46 lines_

```xml
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE suite SYSTEM "https://testng.org/testng-1.0.dtd">
<suite name="BizupBuyerApp">

	<listeners>
		<listener class-name="Bizupautomation.testUtils.Listeners" />
	</listeners>

<test name="InstallAndLogin">
	<classes>
		<class name="Bizupautomation.testCases.version_148.TestLogin"/>

	</classes>
</test>

<test name="Filters">
	<classes>
		<class name="Bizupautomation.testCases.version_148.TestFilters"/>

	</classes>
</test>


<test name="SearchSellerChat">
	<classes>
		<class name="Bizupautomation.testCases.version_148.TestSearchSellerChat"/>

	</classes>
</test>

<test name="CartFlow">
	<classes>
		<class name="Bizupautomation.testCases.version_148.TestCartFlow"/>

	</classes>
</test>

<test name="Profile">
		<classes>
<class name="Bizupautomation.testCases.version_148.TestProfile"/>

		</classes>
	</test>
	

</suite> 
```

### `testNGSuites/testng_Regression151.xml`

_46 lines_

```xml
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE suite SYSTEM "https://testng.org/testng-1.0.dtd">
<suite name="BizupBuyerApp">

	<listeners>
		<listener class-name="Bizupautomation.testUtils.Listeners" />
	</listeners>

<test name="InstallAndLogin">
	<classes>
		<class name="Bizupautomation.testCases.version_151.TestLogin"/>

	</classes>
</test>

<test name="Filters">
	<classes>
		<class name="Bizupautomation.testCases.version_151.TestFilters"/>

	</classes>
</test>


<test name="SearchSellerChat">
	<classes>
		<class name="Bizupautomation.testCases.version_151.TestSearchSellerChat"/>

	</classes>
</test>

<test name="CartFlow">
	<classes>
		<class name="Bizupautomation.testCases.version_151.TestCartFlow"/>

	</classes>
</test>

<test name="Profile">
		<classes>
<class name="Bizupautomation.testCases.version_151.TestProfile"/>

		</classes>
	</test>
	

</suite> 
```

### `testNGSuites/testng_Smoke143.xml`

_32 lines_

```xml
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE suite SYSTEM "https://testng.org/testng-1.0.dtd">
<suite name="BizupBuyerApp">
	
	<listeners>
		<listener class-name="Bizupautomation.testUtils.Listeners" />
	</listeners>


<test name="InstallAndLogin">
		<classes>
<class name="Bizupautomation.testCases.version_143.TestLogin"/>

</classes>
</test>

<test name="SearchSellerChat">
<classes>
<class name="Bizupautomation.testCases.version_143.TestSearchSellerChat"/>

</classes>
</test>

<test name="CartFlow">
<classes>
<class name="Bizupautomation.testCases.version_143.TestCartFlow"/>

		</classes>
	</test>

	
</suite> 
```

### `testNGSuites/testng_Smoke148.xml`

_32 lines_

```xml
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE suite SYSTEM "https://testng.org/testng-1.0.dtd">
<suite name="BizupBuyerApp">
	
	<listeners>
		<listener class-name="Bizupautomation.testUtils.Listeners" />
	</listeners>


<test name="InstallAndLogin">
		<classes>
<class name="Bizupautomation.testCases.version_148.TestLogin"/>

</classes>
</test>

<test name="SearchSellerChat">
<classes>
<class name="Bizupautomation.testCases.version_148.TestSearchSellerChat"/>

</classes>
</test>

<test name="CartFlow">
<classes>
<class name="Bizupautomation.testCases.version_148.TestCartFlow"/>

		</classes>
	</test>

	
</suite> 
```

### `testNGSuites/testng_Smoke151.xml`

_31 lines_

```xml
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE suite SYSTEM "https://testng.org/testng-1.0.dtd">
<suite name="BizupBuyerApp">

	<listeners>
		<listener class-name="Bizupautomation.testUtils.Listeners" />
	</listeners>


<test name="InstallAndLogin">
		<classes>
<class name="Bizupautomation.testCases.version_151.TestLogin"/>

		</classes>
</test>

<test name="SearchSellerChat">
	<classes>
<class name="Bizupautomation.testCases.version_151.TestSearchSellerChat"/>

</classes>
	</test>

<test name="CartFlow">
	<classes>
<class name="Bizupautomation.testCases.version_151.TestCartFlow"/>
</classes>
</test>


</suite> 
```
