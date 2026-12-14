package com.navo.qa.reporting;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.openqa.selenium.logging.LogEntry;
import org.testng.ITestResult;

import com.aventstack.extentreports.ExtentTest;
import com.navo.qa.config.Config;

import io.appium.java_client.android.AndroidDriver;

/**
 * On failure, saves the screen hierarchy (page source XML) and the device logcat since the test started, next to
 * the screenshots (so the Jenkins job, which copies {@code reports/screenshots}, archives them too), and links them
 * from the report. Each piece is best effort: missing evidence must never mask the test's outcome.
 *
 * <p>Logcat comes from {@code adb logcat} when adb is on the PATH: Appium's own logcat buffer held only the last
 * ~20 s once screen recording flooded it with SurfaceFlinger lines. Without adb (BrowserStack) Appium's buffer is used.
 */
public final class FailureEvidence {

	private static final Logger log = LogManager.getLogger(FailureEvidence.class);
	/** Most logcat lines kept per failure. */
	static final int LOGCAT_MAX_LINES = 1000;
	/** Logcat lines from slightly before the recorded start are kept: device and host clocks differ a little. */
	static final long CLOCK_SLACK_MILLIS = 2_000;
	/**
	 * Lines logged by the UiAutomator2 server itself (tag {@code appium}, e.g. "Idle timeout is not greater than
	 * zero" on every command): they filled 80% of a failure's logcat and pushed the app's lines out.
	 */
	static final Pattern APPIUM_LINE = Pattern.compile("^\\S+\\s+\\S+\\s+\\d+\\s+\\d+\\s+[VDIWEFA]\\s+appium\\s*:");
	/** {@code threadtime} format: date, time, pid, tid, level. */
	private static final Pattern LINE_HEAD = Pattern.compile("^\\S+\\s+\\S+\\s+(\\d+)\\s+\\d+\\s+([VDIWEFA])\\s");

	private FailureEvidence() {
	}

	public static void attach(ExtentTest test, ITestResult result, AndroidDriver driver) {
		if (driver == null) {
			return;
		}
		String base = baseName(result);
		save(test, base + "_source.xml", "Screen hierarchy", () -> driver.getPageSource());
		save(test, base + "_logcat.txt", "Logcat", () -> String.join("\n", logcat(driver, result.getStartMillis())));
	}

	/** {@code <test method>_<HHmmss_SSS>}: the file name stem for one piece of evidence. */
	static String baseName(ITestResult result) {
		return result.getMethod().getMethodName() + "_" + new SimpleDateFormat("HHmmss_SSS").format(new Date());
	}

	/** The relevant logcat lines since {@code startMillis}: adb first, Appium's buffer as the fallback. */
	static List<String> logcat(AndroidDriver driver, long startMillis) {
		String udid = udid(driver);
		String pkg = Config.get().appPackage();
		List<String> lines = adbLogcatSince(udid, startMillis);
		if (lines == null) {
			lines = messagesSince(driver.manage().logs().get("logcat").getAll(), startMillis);
		}
		return keepRelevant(lines, LOGCAT_MAX_LINES, appPids(lines, pkg, adbPidof(udid, pkg)));
	}

	/** Without a known app process: Appium's lines dropped, last {@code max} kept. */
	public static List<String> logcatSince(List<LogEntry> entries, long startMillis, int max) {
		return keepRelevant(messagesSince(entries, startMillis), max, Set.of());
	}

	/** Messages of the entries from {@code startMillis} (less {@link #CLOCK_SLACK_MILLIS}) on; {@code <= 0} keeps all. */
	static List<String> messagesSince(List<LogEntry> entries, long startMillis) {
		long from = startMillis <= 0 ? Long.MIN_VALUE : startMillis - CLOCK_SLACK_MILLIS;
		List<String> lines = new ArrayList<>();
		for (LogEntry e : entries) {
			if (e.getTimestamp() >= from) {
				lines.add(e.getMessage());
			}
		}
		return lines;
	}

	/**
	 * Drops Appium's own lines ({@link #APPIUM_LINE}). With {@code appPids}, keeps only those processes' lines plus
	 * warnings and errors from any process (other processes' debug/info lines pushed the app's out). Keeps the last
	 * {@code max}.
	 */
	public static List<String> keepRelevant(List<String> lines, int max, Set<String> appPids) {
		List<String> kept = new ArrayList<>();
		for (String line : lines) {
			if (!APPIUM_LINE.matcher(line).find() && fromAppOrSevere(line, appPids)) {
				kept.add(line);
			}
		}
		return kept.size() <= max ? kept : new ArrayList<>(kept.subList(kept.size() - max, kept.size()));
	}

	static boolean fromAppOrSevere(String line, Set<String> appPids) {
		if (appPids.isEmpty()) {
			return true;
		}
		Matcher m = LINE_HEAD.matcher(line);
		if (!m.find()) {
			return true; // not a logcat line we can read: keep it rather than lose it
		}
		return appPids.contains(m.group(1)) || "WEFA".indexOf(m.group(2).charAt(0)) >= 0;
	}

	/**
	 * The app's processes during the test: every {@code Start proc <pid>:<package>} line (the app is restarted inside
	 * tests, and its earlier process holds the lines that explain a failure) plus the current one.
	 */
	public static Set<String> appPids(List<String> lines, String pkg, String currentPid) {
		Pattern start = Pattern.compile("Start proc (\\d+):" + Pattern.quote(pkg) + "(?![\\w.])");
		Set<String> pids = new LinkedHashSet<>();
		for (String line : lines) {
			Matcher m = start.matcher(line);
			if (m.find()) {
				pids.add(m.group(1));
			}
		}
		if (currentPid != null) {
			pids.add(currentPid);
		}
		return pids;
	}

	private static String udid(AndroidDriver driver) {
		try {
			Object udid = driver.getCapabilities().getCapability("udid");
			if (udid == null) {
				udid = driver.getCapabilities().getCapability("appium:udid");
			}
			return udid == null ? null : udid.toString();
		} catch (RuntimeException e) {
			return null;
		}
	}

	/** {@code adb logcat -d} from the test's start (device local time), or null when adb is not usable. */
	static List<String> adbLogcatSince(String udid, long startMillis) {
		long from = Math.max(0, startMillis - CLOCK_SLACK_MILLIS);
		String since = new SimpleDateFormat("MM-dd HH:mm:ss.SSS").format(new Date(from));
		String out = adb(udid, 30, "logcat", "-d", "-v", "threadtime", "-T", since);
		return out == null ? null : new ArrayList<>(Arrays.asList(out.split("\\R")));
	}

	/** The app's current process id, or null when adb or the process is not there. */
	static String adbPidof(String udid, String pkg) {
		String out = adb(udid, 10, "shell", "pidof", pkg);
		return out != null && out.trim().matches("\\d+") ? out.trim() : null;
	}

	/** Runs adb with its output in a temp file (so a hung adb cannot block past the timeout); null on any failure. */
	private static String adb(String udid, int timeoutSeconds, String... args) {
		List<String> cmd = new ArrayList<>(List.of("adb"));
		if (udid != null) {
			cmd.addAll(List.of("-s", udid));
		}
		cmd.addAll(Arrays.asList(args));
		Path out = null;
		try {
			out = Files.createTempFile("adb", ".txt");
			Process p = new ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(out.toFile()).start();
			if (!p.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
				p.destroyForcibly();
				return null;
			}
			return p.exitValue() == 0 ? new String(Files.readAllBytes(out), StandardCharsets.UTF_8) : null;
		} catch (Exception e) {
			log.debug("adb {} unavailable: {}", args[0], e.toString());
			return null;
		} finally {
			if (out != null) {
				out.toFile().delete();
			}
		}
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
