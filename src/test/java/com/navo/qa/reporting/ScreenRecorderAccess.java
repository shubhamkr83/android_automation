package com.navo.qa.reporting;

import java.nio.file.Path;

import org.testng.ITestResult;

/** Test-only bridge to {@link ScreenRecorder}'s package-private helpers for the unit suite. */
public final class ScreenRecorderAccess {
	private ScreenRecorderAccess() {}

	public static void hold(String base64) {
		ScreenRecorder.hold(base64);
	}

	public static void settle(ITestResult result, Path dir) {
		ScreenRecorder.settle(null, result, dir);
	}
}
