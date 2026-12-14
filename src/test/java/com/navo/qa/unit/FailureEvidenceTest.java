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
}
