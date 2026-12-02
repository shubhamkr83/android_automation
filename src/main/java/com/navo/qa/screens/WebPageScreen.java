package com.navo.qa.screens;

import java.time.Duration;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

/**
 * In-app web page ({@code WebViewFragment}, {@code fragment_webview}) opened by the Settings rows. Every URL loads
 * inside the WebView ({@code shouldOverrideUrlLoading} → {@code loadUrl}); the spinner hides on {@code onPageFinished}.
 */
public class WebPageScreen extends BaseScreen {

	private static final By WEB_VIEW = id("webView");
	/** The page's spinner; looked up only once the WebView shows, when it is the only {@code progressBar} on screen. */
	private static final By PROGRESS = id("progressBar");

	public WebPageScreen waitLoaded() {
		visible(WEB_VIEW);
		return this;
	}

	/** True once the page has finished loading (spinner gone) within {@code within}. */
	public boolean finishesLoading(Duration within) {
		return isGoneWithin(PROGRESS, within);
	}

	/** Back to Settings. */
	public SettingsScreen backToSettings() {
		back();
		return new SettingsScreen().waitLoaded();
	}
}
