package com.navo.qa.reporting;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.testng.ISuite;
import org.testng.ISuiteResult;
import org.testng.ITestContext;
import org.testng.ITestResult;

/** Final outcome of each test in a suite run, ignoring attempts that were retried. */
public final class RunSummary {

	public enum Outcome {
		PASSED, FAILED, SKIPPED,
		/** Skipped by {@link KnownBug}: a check failed the way a known app bug makes it fail. Not a problem. */
		KNOWN_BUG
	}

	public static final class Row {
		public final String className;
		public final String method;
		public final String description;
		public final Outcome outcome;
		public final String error;

		Row(String className, String method, String description, Outcome outcome, String error) {
			this.className = className;
			this.method = method;
			this.description = description;
			this.outcome = outcome;
			this.error = error;
		}
	}

	private final List<Row> rows = new ArrayList<>();
	private final List<Row> setupFailures = new ArrayList<>();
	private final List<Row> passedOnRetry = new ArrayList<>();

	public static RunSummary of(ISuite suite) {
		Map<Outcome, Collection<ITestResult>> byOutcome = new EnumMap<>(Outcome.class);
		List<ITestResult> failedSetup = new ArrayList<>();
		for (Outcome o : Outcome.values()) {
			byOutcome.put(o, new ArrayList<>());
		}
		for (ISuiteResult sr : suite.getResults().values()) {
			ITestContext ctx = sr.getTestContext();
			byOutcome.get(Outcome.PASSED).addAll(ctx.getPassedTests().getAllResults());
			byOutcome.get(Outcome.FAILED).addAll(ctx.getFailedTests().getAllResults());
			byOutcome.get(Outcome.SKIPPED).addAll(ctx.getSkippedTests().getAllResults());
			failedSetup.addAll(ctx.getFailedConfigurations().getAllResults());
		}
		return from(byOutcome, failedSetup);
	}

	/** Builds the summary from results grouped by TestNG outcome. Attempts that were retried are left out. */
	public static RunSummary from(Map<Outcome, ? extends Collection<ITestResult>> byOutcome) {
		return from(byOutcome, java.util.Collections.emptyList());
	}

	/**
	 * As {@link #from(Map)}, plus the configuration methods (set-up / tear-down such as {@code startDriver}) that
	 * failed. Those are not tests, so they are not in {@link #total()}, but they make the run a problem: when the
	 * driver cannot start, every test is only SKIPPED and the set-up failure is the one place the cause shows.
	 */
	public static RunSummary from(Map<Outcome, ? extends Collection<ITestResult>> byOutcome,
			Collection<ITestResult> failedSetup) {
		RunSummary summary = new RunSummary();
		byOutcome.forEach((outcome, results) -> add(summary.rows, results, outcome));
		add(summary.setupFailures, failedSetup, Outcome.FAILED);
		java.util.Set<String> retried = new java.util.HashSet<>();
		byOutcome.values().forEach(results -> results.stream().filter(ITestResult::wasRetried)
				.forEach(r -> retried.add(key(r))));
		Collection<ITestResult> passed = byOutcome.get(Outcome.PASSED);
		(passed == null ? java.util.Collections.<ITestResult>emptyList() : passed).stream()
				.filter(r -> !r.wasRetried() && retried.contains(key(r)))
				.forEach(r -> summary.passedOnRetry.add(new Row(r.getTestClass().getRealClass().getSimpleName(),
						r.getMethod().getMethodName(), r.getMethod().getDescription(), Outcome.PASSED, null)));
		Comparator<Row> order = Comparator.comparing((Row r) -> r.className).thenComparing(r -> r.method);
		summary.rows.sort(order);
		summary.setupFailures.sort(order);
		summary.passedOnRetry.sort(order);
		return summary;
	}

	/** Identifies one invocation: class, method and data-provider parameters. */
	private static String key(ITestResult r) {
		return r.getTestClass().getRealClass().getName() + "#" + r.getMethod().getMethodName()
				+ java.util.Arrays.deepToString(r.getParameters());
	}

	private static void add(List<Row> into, Collection<ITestResult> results, Outcome outcome) {
		for (ITestResult r : results) {
			if (r.wasRetried()) {
				continue; // an attempt that was retried; the final attempt is counted instead
			}
			Throwable t = r.getThrowable();
			Outcome o = outcome == Outcome.SKIPPED && t instanceof KnownBug ? Outcome.KNOWN_BUG : outcome;
			into.add(new Row(r.getTestClass().getRealClass().getSimpleName(), r.getMethod().getMethodName(),
					r.getMethod().getDescription(), o, t == null ? null : String.valueOf(t.getMessage())));
		}
	}

	public List<Row> rows() {
		return rows;
	}

	/** Set-up / tear-down methods that failed (not counted in {@link #total()}). */
	public List<Row> setupFailures() {
		return setupFailures;
	}

	/**
	 * Tests that passed only after a retry: green, but flaky. Not a problem for {@link #hasProblems()}; listed so a
	 * test going unstable is seen before it starts failing.
	 */
	public List<Row> passedOnRetry() {
		return passedOnRetry;
	}

	public int total() {
		return rows.size();
	}

	public int count(Outcome outcome) {
		return (int) rows.stream().filter(r -> r.outcome == outcome).count();
	}

	public boolean hasProblems() {
		return count(Outcome.FAILED) > 0 || count(Outcome.SKIPPED) > 0 || !setupFailures.isEmpty();
	}
}
