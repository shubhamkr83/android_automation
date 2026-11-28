package com.navo.qa.unit;

import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import org.testng.annotations.Test;

import com.navo.qa.reporting.RetryAnalyzer;

public class RetryAnalyzerTest {

	@Test
	public void retriesExactlyMaxTimes() {
		RetryAnalyzer r = new RetryAnalyzer(2);
		assertTrue(r.retry(null));
		assertTrue(r.retry(null));
		assertFalse(r.retry(null));
	}

	@Test
	public void zeroOrNegativeDisablesRetry() {
		assertFalse(new RetryAnalyzer(0).retry(null));
		assertFalse(new RetryAnalyzer(-3).retry(null));
	}
}
