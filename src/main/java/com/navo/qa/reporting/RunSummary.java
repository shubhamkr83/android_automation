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
		PASSED, FAILED, SKIPPED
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

	public static RunSummary of(ISuite suite) {
		Map<Outcome, Collection<ITestResult>> byOutcome = new EnumMap<>(Outcome.class);
		for (Outcome o : Outcome.values()) {
			byOutcome.put(o, new ArrayList<>());
		}
		for (ISuiteResult sr : suite.getResults().values()) {
			ITestContext ctx = sr.getTestContext();
			byOutcome.get(Outcome.PASSED).addAll(ctx.getPassedTests().getAllResults());
			byOutcome.get(Outcome.FAILED).addAll(ctx.getFailedTests().getAllResults());
			byOutcome.get(Outcome.SKIPPED).addAll(ctx.getSkippedTests().getAllResults());
		}
		return from(byOutcome);
	}

	/** Builds the summary from results grouped by TestNG outcome. Attempts that were retried are left out. */
	public static RunSummary from(Map<Outcome, ? extends Collection<ITestResult>> byOutcome) {
		RunSummary summary = new RunSummary();
		byOutcome.forEach((outcome, results) -> summary.add(results, outcome));
		summary.rows.sort(Comparator.comparing((Row r) -> r.className).thenComparing(r -> r.method));
		return summary;
	}

	private void add(Collection<ITestResult> results, Outcome outcome) {
		for (ITestResult r : results) {
			if (r.wasRetried()) {
				continue; // an attempt that was retried; the final attempt is counted instead
			}
			Throwable t = r.getThrowable();
			rows.add(new Row(r.getTestClass().getRealClass().getSimpleName(), r.getMethod().getMethodName(),
					r.getMethod().getDescription(), outcome, t == null ? null : String.valueOf(t.getMessage())));
		}
	}

	public List<Row> rows() {
		return rows;
	}

	public int total() {
		return rows.size();
	}

	public int count(Outcome outcome) {
		return (int) rows.stream().filter(r -> r.outcome == outcome).count();
	}

	public boolean hasProblems() {
		return count(Outcome.FAILED) > 0 || count(Outcome.SKIPPED) > 0;
	}
}
