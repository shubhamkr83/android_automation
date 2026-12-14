package com.navo.qa.reporting;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.openqa.selenium.logging.LogEntry;
import org.testng.ITestResult;

import com.aventstack.extentreports.ExtentTest;

import io.appium.java_client.android.AndroidDriver;

/**
 * On failure, saves the screen hierarchy (page source XML) and the device logcat since the test started, next to
 * the screenshots (so the Jenkins job, which copies {@code reports/screenshots}, archives them too), and links them
 * from the report. Each piece is best effort: missing evidence must never mask the test's outcome.
 */
public final class FailureEvidence {

	private static final Logger log = LogManager.getLogger(FailureEvidence.class);
	/** Most logcat lines kept per failure. */
	static final int LOGCAT_MAX_LINES = 1000;
	/** Logcat lines from slightly before the recorded start are kept: device and host clocks differ a little. */
	static final long CLOCK_SLACK_MILLIS = 2_000;

	private FailureEvidence() {
	}

	public static void attach(ExtentTest test, ITestResult result, AndroidDriver driver) {
		if (driver == null) {
			return;
		}
		String base = result.getMethod().getMethodName() + "_" + new SimpleDateFormat("HHmmss_SSS").format(new Date());
		save(test, base + "_source.xml", "Screen hierarchy", () -> driver.getPageSource());
		save(test, base + "_logcat.txt", "Logcat",
				() -> String.join("\n", logcatSince(driver.manage().logs().get("logcat").getAll(),
						result.getStartMillis(), LOGCAT_MAX_LINES)));
	}

	/**
	 * Logcat entries from {@code startMillis} (less {@link #CLOCK_SLACK_MILLIS}) on, formatted one per line, keeping
	 * only the last {@code max}. {@code startMillis <= 0} keeps everything.
	 */
	public static List<String> logcatSince(List<LogEntry> entries, long startMillis, int max) {
		long from = startMillis <= 0 ? Long.MIN_VALUE : startMillis - CLOCK_SLACK_MILLIS;
		List<String> lines = new ArrayList<>();
		for (LogEntry e : entries) {
			if (e.getTimestamp() >= from) {
				lines.add(e.getMessage());
			}
		}
		return lines.size() <= max ? lines : new ArrayList<>(lines.subList(lines.size() - max, lines.size()));
	}

	private interface Content {
		String get() throws Exception;
	}

	private static void save(ExtentTest test, String file, String label, Content content) {
		try {
			Path target = ExtentManager.SCREENSHOT_DIR.resolve(file);
			Files.createDirectories(target.getParent());
			Files.write(target, content.get().getBytes(StandardCharsets.UTF_8));
			if (test != null) {
				test.info("<a href='screenshots/" + file + "' target='_blank'>" + label + "</a>");
			}
		} catch (Exception e) {
			log.warn("Could not save {}: {}", label, e.toString());
		}
	}
}
