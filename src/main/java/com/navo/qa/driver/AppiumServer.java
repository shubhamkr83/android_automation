package com.navo.qa.driver;

import java.io.File;
import java.net.MalformedURLException;
import java.net.URL;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.navo.qa.config.Config;

import io.appium.java_client.service.local.AppiumDriverLocalService;
import io.appium.java_client.service.local.AppiumServiceBuilder;

/** Starts/stops a local Appium server when {@code appium.server.start=true}; otherwise uses {@code appium.url}. */
public final class AppiumServer {

	private static final Logger log = LogManager.getLogger(AppiumServer.class);
	private static final int DEFAULT_PORT = 4723;
	private static AppiumDriverLocalService service;

	private AppiumServer() {
	}

	public static synchronized void startIfConfigured() {
		Config cfg = Config.get();
		if (!cfg.getBool("appium.server.start", true) || service != null) {
			return;
		}
		URL configured = configuredUrl(cfg);
		AppiumServiceBuilder builder = new AppiumServiceBuilder()
				.withIPAddress(configured.getHost())
				.usingPort(configured.getPort() == -1 ? DEFAULT_PORT : configured.getPort())
				// java-client waits 20 s by default; Appium took 33 s on this PC on 2026-12-15 (13.5 s loading
				// uiautomator2 alone), so every test of that run was skipped.
				.withTimeout(java.time.Duration.ofSeconds(cfg.getInt("appium.server.start.timeout.seconds", 90)));
		String js = cfg.value("appium.js.path");
		if (js != null) {
			builder.withAppiumJS(new File(js));
		}
		service = builder.build();
		service.start();
		log.info("Started Appium server at {}", service.getUrl());
	}

	/** Starts the server again if this framework started it and its process has since died. */
	public static synchronized void restartIfStopped() {
		if (service != null && !service.isRunning()) {
			log.warn("Appium server is not answering; stopping it and starting it again");
			try {
				service.stop(); // a hung (not dead) server still holds the port
			} catch (RuntimeException e) {
				log.warn("Stopping the old Appium server failed: {}", e.toString());
			}
			service = null;
			startIfConfigured();
		}
	}

	public static synchronized void stop() {
		if (service != null) {
			service.stop();
			log.info("Stopped Appium server");
			service = null;
		}
	}

	public static synchronized URL url() {
		return service != null ? service.getUrl() : configuredUrl(Config.get());
	}

	private static URL configuredUrl(Config cfg) {
		String raw = cfg.get("appium.url", "http://127.0.0.1:4723");
		try {
			return new URL(raw);
		} catch (MalformedURLException e) {
			throw new IllegalStateException("Invalid appium.url: " + raw, e);
		}
	}
}
