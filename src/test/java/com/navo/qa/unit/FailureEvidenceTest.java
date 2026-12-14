package com.navo.qa.unit;

import static org.testng.Assert.assertEquals;

import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;

import org.openqa.selenium.logging.LogEntry;
import org.testng.annotations.Test;

import com.navo.qa.reporting.FailureEvidence;

public class FailureEvidenceTest {

	private static LogEntry at(long millis, String msg) {
		return new LogEntry(Level.INFO, millis, msg);
	}

	private final List<LogEntry> log = Arrays.asList(at(1_000, "boot"), at(9_000, "slack"), at(10_000, "start"),
			at(11_000, "tap"), at(12_000, "crash"));

	@Test
	public void keepsLinesFromTestStartWithClockSlack() {
		assertEquals(FailureEvidence.logcatSince(log, 10_500, 100), Arrays.asList("slack", "start", "tap", "crash"));
	}

	@Test
	public void keepsOnlyTheLastLines() {
		assertEquals(FailureEvidence.logcatSince(log, 10_500, 2), Arrays.asList("tap", "crash"));
	}

	@Test
	public void unknownStartKeepsEverything() {
		assertEquals(FailureEvidence.logcatSince(log, 0, 100).size(), 5);
	}

	@Test
	public void appiumServerLinesAreDropped() {
		List<LogEntry> log = Arrays.asList(
				at(20_000, "12-14 14:53:56.283 11977 12015 I appium  : Idle timeout is not greater than zero. Skipping the wait"),
				at(20_001, "12-14 14:53:56.300  2672  3433 D SafeApiCall$Companion$safeApiCall: Errorrrr 3 timeout"),
				at(20_002, "12-14 14:53:56.310  2672  3433 I appiumHelper: an app tag that only starts with appium"),
				at(20_003, "12-14 14:53:56.320  2672  3433 I Cart: user said appium : stays"));
		assertEquals(FailureEvidence.logcatSince(log, 0, 100).size(), 3);
		assertEquals(FailureEvidence.logcatSince(log, 0, 100).get(0).contains("SafeApiCall"), true);
	}

	private static final List<String> RESTARTED = Arrays.asList(
			"12-14 15:24:30.100  4246  4398 I ActivityManager: Start proc 25187:com.sot.bizup.debug/u0a265 for top-activity",
			"12-14 15:24:31.000  1003  1003 D SurfaceFlinger: screen capture frame",
			"12-14 15:24:40.100 25187 25300 D SafeApiCall$Companion$safeApiCall: Errorrr 1: column s.phone does not exist",
			"12-14 15:24:40.198 25187 25187 E PaymentWebviewFragment: Cart info error",
			"12-14 15:24:50.000  4246  4398 I ActivityManager: Start proc 27068:com.sot.bizup.debug/u0a265 for top-activity",
			"12-14 15:24:50.100  4246  4398 I ActivityManager: Start proc 27100:com.sot.bizup.debug.other/u0a266 for service",
			"12-14 15:24:51.000 27068 27068 I Home: feed loaded",
			"12-14 15:24:52.000  4246  4398 W ActivityManager: Slow operation",
			"12-14 15:24:53.000  4246  4398 I ActivityManager: Displayed",
			"12-14 15:24:54.000 11977 12015 I appium  : Idle timeout is not greater than zero",
			"--------- beginning of crash");

	@Test
	public void appPidsIncludeEveryProcessTheAppHadInTheTest() {
		assertEquals(FailureEvidence.appPids(RESTARTED, "com.sot.bizup.debug", "27068"),
				new java.util.LinkedHashSet<>(Arrays.asList("25187", "27068")),
				"Both the restarted-away and the current process, not a package that only starts with the name");
	}

	@Test
	public void withAppPidsOnlyAppLinesAndOthersWarningsSurvive() {
		java.util.Set<String> pids = FailureEvidence.appPids(RESTARTED, "com.sot.bizup.debug", null);
		assertEquals(FailureEvidence.keepRelevant(RESTARTED, 100, pids), Arrays.asList(RESTARTED.get(2),
				RESTARTED.get(3), RESTARTED.get(6), RESTARTED.get(7), RESTARTED.get(10)));
		assertEquals(FailureEvidence.keepRelevant(RESTARTED, 100, java.util.Set.of()).size(), 10,
				"No known pid keeps every process except Appium's lines");
	}
}
