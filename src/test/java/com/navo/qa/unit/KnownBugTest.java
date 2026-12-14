package com.navo.qa.unit;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;
import static org.testng.Assert.fail;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.testng.IInvokedMethod;
import org.testng.IInvokedMethodListener;
import org.testng.ITestListener;
import org.testng.ITestResult;
import org.testng.TestNG;
import org.testng.annotations.Test;

import com.navo.qa.fixtures.KnownBugSample;
import com.navo.qa.reporting.KnownBug;

public class KnownBugTest {

	/** The same hooks TestListener uses, without its report and email side effects. */
	public static class Hooks implements IInvokedMethodListener, ITestListener {
		final Map<String, List<ITestResult>> results = new HashMap<>();

		@Override
		public void beforeInvocation(IInvokedMethod method, ITestResult result) {
			if (method.isTestMethod()) {
				KnownBug.clearPending();
			}
		}

		@Override
		public void afterInvocation(IInvokedMethod method, ITestResult result) {
			if (method.isTestMethod()) {
				KnownBug.settle(result);
			}
		}

		private void record(ITestResult r) {
			results.computeIfAbsent(r.getMethod().getMethodName(), k -> new ArrayList<>()).add(r);
		}

		@Override
		public void onTestSuccess(ITestResult r) {
			record(r);
		}

		@Override
		public void onTestFailure(ITestResult r) {
			record(r);
		}

		@Override
		public void onTestSkipped(ITestResult r) {
			record(r);
		}
	}

	private static Map<String, List<ITestResult>> runSample() {
		KnownBugSample.reached.clear();
		Hooks hooks = new Hooks();
		TestNG testng = new TestNG(false);
		testng.setUseDefaultListeners(false);
		testng.setVerbose(0);
		testng.setTestClasses(new Class<?>[] { KnownBugSample.class });
		testng.addListener(hooks);
		testng.run();
		return hooks.results;
	}

	@Test
	public void explainedFailureLetsTheTestContinueAndEndsAsKnownBug() {
		Map<String, List<ITestResult>> r = runSample();
		assertEquals(KnownBugSample.reached, List.of("after known bug"), "checks after the known bug still ran");
		List<ITestResult> only = r.get("onlyKnownBug");
		assertEquals(only.size(), 1, "not retried: " + only);
		assertEquals(only.get(0).getStatus(), ITestResult.SKIP);
		assertTrue(only.get(0).getThrowable() instanceof KnownBug, String.valueOf(only.get(0).getThrowable()));
		assertEquals(((KnownBug) only.get(0).getThrowable()).bug, 13);
	}

	@Test
	public void realFailureAfterAKnownBugStillFails() {
		List<ITestResult> results = runSample().get("knownBugThenRealFailure");
		ITestResult last = results.get(results.size() - 1);
		assertEquals(last.getStatus(), ITestResult.FAILURE);
		assertEquals(last.getThrowable().getMessage(), "selected sort lost after Back");
		assertTrue(last.getThrowable().getSuppressed().length == 1
				&& last.getThrowable().getSuppressed()[0] instanceof KnownBug, "known bug attached as suppressed");
	}

	@Test
	public void unexplainedFailureFailsAndCleanTestPasses() {
		Map<String, List<ITestResult>> r = runSample();
		List<ITestResult> unexplained = r.get("unexplainedFailure");
		assertEquals(unexplained.get(unexplained.size() - 1).getStatus(), ITestResult.FAILURE);
		assertEquals(r.get("clean").get(0).getStatus(), ITestResult.SUCCESS);
	}

	@Test
	public void knownBugMessageNamesBugAndFailure() {
		KnownBug e = new KnownBug(13, "price sort uses the MRP", new AssertionError("cards out of order"));
		assertTrue(e.getMessage().startsWith("Known app bug #13 (price sort uses the MRP): cards out of order"),
				e.getMessage());
	}
}
