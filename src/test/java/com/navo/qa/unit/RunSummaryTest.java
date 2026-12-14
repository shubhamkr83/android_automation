package com.navo.qa.unit;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

import org.testng.ITestClass;
import org.testng.ITestNGMethod;
import org.testng.ITestResult;
import org.testng.annotations.Test;

import com.navo.qa.reporting.RunSummary;
import com.navo.qa.reporting.RunSummary.Outcome;

public class RunSummaryTest {

	/** Minimal ITestResult: only what RunSummary reads. */
	private static ITestResult result(String method, boolean wasRetried, Throwable error) {
		return result(method, wasRetried, error, null);
	}

	private static ITestResult result(String method, boolean wasRetried, Throwable error, Object[] params) {
		ITestNGMethod m = (ITestNGMethod) Proxy.newProxyInstance(ITestNGMethod.class.getClassLoader(),
				new Class<?>[] { ITestNGMethod.class }, (p, meth, args) -> {
					switch (meth.getName()) {
					case "getMethodName":
						return method;
					case "getDescription":
						return method + " description";
					default:
						return null;
					}
				});
		ITestClass c = (ITestClass) Proxy.newProxyInstance(ITestClass.class.getClassLoader(),
				new Class<?>[] { ITestClass.class },
				(p, meth, args) -> "getRealClass".equals(meth.getName()) ? RunSummaryTest.class : null);
		return (ITestResult) Proxy.newProxyInstance(ITestResult.class.getClassLoader(),
				new Class<?>[] { ITestResult.class }, (p, meth, args) -> {
					switch (meth.getName()) {
					case "wasRetried":
						return wasRetried;
					case "getThrowable":
						return error;
					case "getMethod":
						return m;
					case "getTestClass":
						return c;
					case "getParameters":
						return params;
					default:
						return null;
					}
				});
	}

	private static Map<Outcome, Collection<ITestResult>> grouped(Collection<ITestResult> passed,
			Collection<ITestResult> failed, Collection<ITestResult> skipped) {
		Map<Outcome, Collection<ITestResult>> map = new EnumMap<>(Outcome.class);
		map.put(Outcome.PASSED, passed);
		map.put(Outcome.FAILED, failed);
		map.put(Outcome.SKIPPED, skipped);
		return map;
	}

	@Test
	public void retriedAttemptsAreNotCounted() {
		// login failed once (retried, reported by TestNG as a skip with wasRetried=true), then passed.
		RunSummary s = RunSummary.from(grouped(
				Arrays.asList(result("login", false, null), result("home", false, null)),
				Collections.emptyList(),
				Collections.singletonList(result("login", true, new AssertionError("flaky")))));

		assertEquals(s.total(), 2);
		assertEquals(s.count(Outcome.PASSED), 2);
		assertEquals(s.count(Outcome.SKIPPED), 0);
		assertFalse(s.hasProblems());
	}

	@Test
	public void finalFailuresAndSkipsAreProblems() {
		RunSummary s = RunSummary.from(grouped(
				Collections.singletonList(result("a", false, null)),
				Collections.singletonList(result("b", false, new AssertionError("boom"))),
				Collections.singletonList(result("c", false, null))));

		assertEquals(s.total(), 3);
		assertEquals(s.count(Outcome.FAILED), 1);
		assertEquals(s.count(Outcome.SKIPPED), 1);
		assertTrue(s.hasProblems());
		assertEquals(s.rows().get(1).error, "boom");
	}

	@Test
	public void failedSetupIsAProblemEvenWhenEveryTestOnlySkipped() {
		// The driver did not start: TestNG records the failed set-up method and skips every test.
		RunSummary s = RunSummary.from(grouped(Collections.emptyList(), Collections.emptyList(),
				Arrays.asList(result("login", false, new IllegalStateException("No driver")),
						result("home", false, new IllegalStateException("No driver")))),
				Collections.singletonList(result("startDriver", false,
						new RuntimeException("SessionNotCreatedException: device offline"))));

		assertEquals(s.total(), 2, "set-up methods are not tests");
		assertEquals(s.count(Outcome.FAILED), 0);
		assertEquals(s.setupFailures().size(), 1);
		assertEquals(s.setupFailures().get(0).method, "startDriver");
		assertEquals(s.setupFailures().get(0).error, "SessionNotCreatedException: device offline");
		assertTrue(s.hasProblems());
	}

	@Test
	public void noSetupFailuresByDefault() {
		RunSummary s = RunSummary.from(grouped(Collections.singletonList(result("a", false, null)),
				Collections.emptyList(), Collections.emptyList()));
		assertTrue(s.setupFailures().isEmpty());
		assertFalse(s.hasProblems());
	}

	@Test
	public void knownBugSkipsAreCountedApartAndAreNotProblems() {
		RunSummary s = RunSummary.from(grouped(Collections.singletonList(result("a", false, null)),
				Collections.emptyList(),
				Collections.singletonList(result("sort", false,
						new com.navo.qa.reporting.KnownBug(13, "price sort uses the MRP", new AssertionError("x"))))));
		assertEquals(s.count(Outcome.KNOWN_BUG), 1);
		assertEquals(s.count(Outcome.SKIPPED), 0);
		assertFalse(s.hasProblems());
	}

	@Test
	public void testsThatPassedOnlyOnRetryAreListed() {
		RunSummary s = RunSummary.from(grouped(
				Arrays.asList(result("login", false, null), result("home", false, null)),
				Collections.emptyList(),
				Collections.singletonList(result("login", true, new AssertionError("flaky")))));
		assertEquals(s.passedOnRetry().size(), 1);
		assertEquals(s.passedOnRetry().get(0).method, "login");
		assertFalse(s.hasProblems());
	}

	@Test
	public void retryMatchIsPerDataProviderCase() {
		// Sort "Low to High" failed once then passed; "High to Low" passed first time: only the first is flaky.
		RunSummary s = RunSummary.from(grouped(
				Arrays.asList(result("sort", false, null, new Object[] { "Low to High" }),
						result("sort", false, null, new Object[] { "High to Low" })),
				Collections.emptyList(),
				Collections.singletonList(result("sort", true, new AssertionError("x"), new Object[] { "Low to High" }))));
		assertEquals(s.passedOnRetry().size(), 1);
	}
}
