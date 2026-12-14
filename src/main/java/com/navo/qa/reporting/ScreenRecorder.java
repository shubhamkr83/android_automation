package com.navo.qa.reporting;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.openqa.selenium.WebDriverException;
import org.testng.ITestResult;

import com.aventstack.extentreports.ExtentTest;
import com.navo.qa.config.Config;

import io.appium.java_client.android.AndroidDriver;
import io.appium.java_client.android.AndroidStartScreenRecordingOptions;

/**
 * Records the device screen while each test body runs and keeps the video only when the test failed or will be
 * retried, as {@code <test>_<time>_video.mp4} beside the screenshot (so Jenkins archives it too). Passing, skipped and
 * known-bug tests discard theirs. Best effort: a device that cannot record only logs a warning, once.
 *
 * <p>Config: {@code recording.enabled} (default true), {@code recording.max.seconds} (default 600). Android records
 * in 180 s chunks; Appium joins them only when {@code ffmpeg} is on the PATH of the machine running Appium. Without it
 * a longer test keeps only its last chunk (the part with the failure), which is logged once.
 */
public final class ScreenRecorder {

	private static final Logger log = LogManager.getLogger(ScreenRecorder.class);
	private static final ThreadLocal<String> PENDING = new ThreadLocal<>();
	private static volatile boolean warned;
	private static volatile boolean ffmpegChecked;
	/** Length of one Android screenrecord chunk. */
	static final int CHUNK_SECONDS = 180;

	private ScreenRecorder() {
	}

	static boolean enabled() {
		return Config.get().getBool("recording.enabled", true);
	}

	/** Starts recording; call right before the test method runs. */
	public static void start(AndroidDriver driver) {
		PENDING.remove();
		if (driver == null || !enabled()) {
			return;
		}
		int max = Config.get().getInt("recording.max.seconds", 600);
		if (!ffmpegChecked) {
			ffmpegChecked = true;
			if (max > CHUNK_SECONDS && !onPath("ffmpeg")) {
				log.info("ffmpeg is not on the PATH: a test recorded for longer than {} s keeps only its last chunk",
						CHUNK_SECONDS);
			}
		}
		try {
			driver.startRecordingScreen(new AndroidStartScreenRecordingOptions()
					.withTimeLimit(Duration.ofSeconds(max)).withBitRate(2_000_000).enableForcedRestart());
		} catch (WebDriverException e) {
			warnOnce("Screen recording unavailable: " + e.getMessage());
		}
	}

	/** Stops recording right after the test method and holds the video until the outcome is known. */
	public static void stop(AndroidDriver driver) {
		PENDING.remove();
		if (driver == null || !enabled()) {
			return;
		}
		try {
			String video = driver.stopRecordingScreen();
			if (video != null && !video.isEmpty()) {
				PENDING.set(video);
			}
		} catch (WebDriverException e) {
			warnOnce("Could not stop screen recording: " + e.getMessage());
		}
	}

	/** Holds {@code base64} as the current test's video (what {@link #stop} does after a recording). */
	static void hold(String base64) {
		PENDING.set(base64);
	}

	/** True for outcomes whose video is kept: a failure, or a failure that will be retried. */
	static boolean keep(ITestResult result) {
		return result.getStatus() == ITestResult.FAILURE || result.wasRetried();
	}

	/** Saves the held video when {@link #keep} says so, links it from the report, and always drops it. */
	public static void settle(ExtentTest test, ITestResult result) {
		settle(test, result, ExtentManager.SCREENSHOT_DIR);
	}

	static void settle(ExtentTest test, ITestResult result, Path dir) {
		String video = PENDING.get();
		PENDING.remove();
		if (video == null || !keep(result)) {
			return;
		}
		String file = FailureEvidence.baseName(result) + "_video.mp4";
		try {
			write(video, dir.resolve(file));
			if (test != null) {
				test.info("<a href='screenshots/" + file + "' target='_blank'>Screen recording</a>");
			}
		} catch (IOException | IllegalArgumentException e) {
			log.warn("Could not save the screen recording: {}", e.toString());
		}
	}

	/** Decodes Appium's base64 video into {@code target}. */
	static void write(String base64, Path target) throws IOException {
		Files.createDirectories(target.getParent());
		Files.write(target, Base64.getMimeDecoder().decode(base64));
	}

	static boolean onPath(String tool) {
		String path = System.getenv("PATH");
		if (path == null) {
			return false;
		}
		for (String dir : path.split(java.io.File.pathSeparator)) {
			try {
				if (Files.isRegularFile(Path.of(dir, tool)) || Files.isRegularFile(Path.of(dir, tool + ".exe"))) {
					return true;
				}
			} catch (java.nio.file.InvalidPathException e) {
				// a malformed PATH entry holds no tool
			}
		}
		return false;
	}

	private static void warnOnce(String message) {
		if (!warned) {
			warned = true;
			log.warn("{} (further recording errors are not logged)", message);
		}
	}
}
