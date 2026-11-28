package com.navo.qa.reporting;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.testng.IRetryAnalyzer;
import org.testng.ITestResult;

import com.navo.qa.config.Config;

/**
 * Retries a failed test up to {@code retry.max} extra times. Attached to every test automatically by
 * {@link TestListener}; tests do not declare it. Keep retries low: they hide flakiness, they do not fix it.
 */
public class RetryAnalyzer implements IRetryAnalyzer {

	private static final Logger log = LogManager.getLogger(RetryAnalyzer.class);

	private final int maxRetries;
	private int attempts;

	public RetryAnalyzer() {
		this(Config.get().getInt("retry.max", 1));
	}

	public RetryAnalyzer(int maxRetries) {
		this.maxRetries = Math.max(0, maxRetries);
	}

	@Override
	public boolean retry(ITestResult result) {
		if (attempts < maxRetries) {
			attempts++;
			log.warn("Retrying {} (retry {}/{})", result == null ? "test" : result.getName(), attempts, maxRetries);
			return true;
		}
		return false;
	}
}
