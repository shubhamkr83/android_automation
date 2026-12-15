package com.navo.qa.screens;

import java.time.Duration;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

/**
 * In-app web page ({@code WebViewFragment}, {@code fragment_webview}) opened by the Settings rows. Every URL loads
 * inside the WebView ({@code shouldOverrideUrlLoading} → {@code loadUrl}); the spinner hides on {@code onPageFinished}.
 *
 * <p>The WebView is found by class, not by its id {@code webView}: once Chromium exposes the page's accessibility
 * tree the WebView node loses its resource-id (seen on device, build 4.1.4, Dec 2026), so a fast page load hides the
 * id before the first poll. The loaded page shows as text nodes inside the WebView.
 */
public class WebPageScreen extends BaseScreen {

	private static final By WEB_VIEW = By.className("android.webkit.WebView");
	/**
	 * The web document has content: some node inside the WebView carries text. Not the document's title: the FAQs
	 * page lost its {@code <title>} on 2026-12-14 (document node text "", page fully rendered).
	 */
	private static final By DOCUMENT = By.xpath("//android.webkit.WebView//*[string-length(@text) > 0]");
	/**
	 * Chromium's error page: title "Webpage not available" and a body naming the net error ({@code net::ERR_...}). The
	 * WebView still fires {@code onPageFinished}, so a load that failed looks finished without this check.
	 */
	private static final By ERROR_PAGE = By.xpath("//*[contains(@text, 'Webpage not available') or contains(@text, 'ERR_')]");
	/** The page's spinner; looked up only once the WebView shows, when it is the only {@code progressBar} on screen. */
	private static final By PROGRESS = id("progressBar");

	public WebPageScreen waitLoaded() {
		visible(WEB_VIEW);
		return this;
	}

	/**
	 * True once the page has finished loading (spinner gone, page content shown) within {@code within}, and what
	 * loaded is not Chromium's error page.
	 */
	public boolean finishesLoading(Duration within) {
		boolean loaded = isGoneWithin(PROGRESS, within) && isShown(DOCUMENT, within);
		// The in-app rating sheet can pop up over the page; while it shows, the page's nodes are hidden from the
		// accessibility tree (seen on device 2026-12-14: FAQs loaded under the sheet). Dismiss it and look again.
		if (!loaded && new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1))) {
			loaded = isGoneWithin(PROGRESS, within) && isShown(DOCUMENT, within);
		}
		return loaded && !isPresent(ERROR_PAGE);
	}

	/** Back to Settings. */
	public SettingsScreen backToSettings() {
		back();
		return new SettingsScreen().waitLoaded();
	}
}
