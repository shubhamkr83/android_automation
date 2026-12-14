package com.navo.qa.fixtures;

import static org.testng.Assert.fail;

import java.util.ArrayList;
import java.util.List;

import org.testng.annotations.Test;

import com.navo.qa.reporting.KnownBug;
import com.navo.qa.reporting.RetryAnalyzer;

/**
 * Deliberately failing tests run by {@code unit.KnownBugTest} through a nested TestNG. Kept outside the unit and tests
 * packages so no suite XML picks it up.
 */
public class KnownBugSample {

	public static final List<String> reached = new ArrayList<>();

	@Test(retryAnalyzer = RetryAnalyzer.class)
	public void onlyKnownBug() {
		KnownBug.check(13, "price sort uses the MRP", true, () -> fail("cards out of order"));
		reached.add("after known bug");
	}

	@Test(retryAnalyzer = RetryAnalyzer.class)
	public void knownBugThenRealFailure() {
		KnownBug.check(13, "price sort uses the MRP", true, () -> fail("cards out of order"));
		fail("selected sort lost after Back");
	}

	@Test(retryAnalyzer = RetryAnalyzer.class)
	public void unexplainedFailure() {
		KnownBug.check(13, "price sort uses the MRP", false, () -> fail("cards out of order"));
	}

	@Test
	public void clean() {
	}
}
