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
 * id before the first poll. The loaded document shows as a nested WebView node whose text is the page title.
 */
public class WebPageScreen extends BaseScreen {

	private static final By WEB_VIEW = By.className("android.webkit.WebView");
	/** The web document's root node: a WebView carrying the page title, exposed once the page has content. */
	private static final By DOCUMENT = By.xpath("//android.webkit.WebView[string-length(@text) > 0]");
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
	 * True once the page has finished loading (spinner gone, titled document shown) within {@code within}, and what
	 * loaded is not Chromium's error page.
	 */
	public boolean finishesLoading(Duration within) {
		return isGoneWithin(PROGRESS, within) && isShown(DOCUMENT, within) && !isPresent(ERROR_PAGE);
	}

	/** Back to Settings. */
	public SettingsScreen backToSettings() {
		back();
		return new SettingsScreen().waitLoaded();
	}
}
