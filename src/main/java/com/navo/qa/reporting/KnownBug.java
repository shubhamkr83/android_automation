package com.navo.qa.reporting;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.testng.ITestResult;
import org.testng.SkipException;

/**
 * Marks a check that fails because of a known app bug (numbered as in docs/flows.md "App bugs and risks"), so the run
 * reports it as KNOWN BUG instead of FAILED and real regressions stand out.
 *
 * <p>Wrap only the one check the bug breaks, and pass {@code explained = true} only when the failure looks like the
 * bug (e.g. the cards are in MRP order). An explained failure does not stop the test: it is recorded and the test
 * carries on, so every later check still runs. When the test ends ({@link #settle}, called by {@link TestListener}):
 * <ul>
 *   <li>all other checks passed: the test is reported SKIPPED with this exception (outcome KNOWN_BUG);</li>
 *   <li>something else failed: the test FAILS as usual, with the known bugs attached as suppressed exceptions.</li>
 * </ul>
 * A failure the bug does not explain fails at once. When the bug is fixed the check passes and the wrapper can go.
 */
public final class KnownBug extends SkipException {

	private static final long serialVersionUID = 1L;
	private static final Logger log = LogManager.getLogger(KnownBug.class);
	private static final ThreadLocal<List<KnownBug>> PENDING = ThreadLocal.withInitial(ArrayList::new);

	public final int bug;

	public KnownBug(int bug, String summary, Throwable failure) {
		this(bug, "Known app bug #" + bug + " (" + summary + "): " + failure.getMessage(), failure, true);
	}

	private KnownBug(int bug, String message, Throwable cause, boolean unused) {
		super(message, cause);
		this.bug = bug;
	}

	/** Runs {@code check}; an assertion failure the bug explains is recorded for {@link #settle}, any other rethrows. */
	public static void check(int bug, String summary, boolean explained, Runnable check) {
		try {
			check.run();
		} catch (AssertionError e) {
			if (!explained) {
				throw e;
			}
			KnownBug known = new KnownBug(bug, summary, e);
			log.warn("{} (test continues)", known.getMessage());
			PENDING.get().add(known);
		}
	}

	/** Forgets known bugs recorded on this thread; called before each test method. */
	public static void clearPending() {
		PENDING.remove();
	}

	/** Applies this thread's recorded known bugs to a finished test's result (see the class comment), then clears them. */
	public static void settle(ITestResult result) {
		List<KnownBug> bugs = new ArrayList<>(PENDING.get());
		PENDING.remove();
		if (bugs.isEmpty()) {
			return;
		}
		if (result.getStatus() == ITestResult.SUCCESS) {
			result.setStatus(ITestResult.SKIP);
			result.setThrowable(bugs.size() == 1 ? bugs.get(0) : combine(bugs));
		} else if (result.getThrowable() != null) {
			bugs.forEach(result.getThrowable()::addSuppressed);
		}
	}

	private static KnownBug combine(List<KnownBug> bugs) {
		KnownBug all = new KnownBug(bugs.get(0).bug,
				bugs.stream().map(Throwable::getMessage).collect(Collectors.joining(" | ")), bugs.get(0), true);
		bugs.stream().skip(1).forEach(all::addSuppressed);
		return all;
	}
}
