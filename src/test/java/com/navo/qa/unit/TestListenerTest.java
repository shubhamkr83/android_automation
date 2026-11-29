package com.navo.qa.unit;

import static org.testng.Assert.assertEquals;

import org.testng.IRetryAnalyzer;
import org.testng.ITestResult;
import org.testng.annotations.Test;
import org.testng.internal.annotations.DisabledRetryAnalyzer;
import org.testng.internal.annotations.TestAnnotation;

import com.navo.qa.reporting.RetryAnalyzer;
import com.navo.qa.reporting.TestListener;

public class TestListenerTest {

	public static class OwnRetry implements IRetryAnalyzer {
		@Override
		public boolean retry(ITestResult result) {
			return false;
		}
	}

	@Test
	public void attachesRetryAnalyzerToTestsWithoutOne() {
		// @Test's retryAnalyzer attribute defaults to DisabledRetryAnalyzer, and TestNG's annotation factory
		// copies that into the annotation the transformer receives.
		TestAnnotation annotation = new TestAnnotation();
		annotation.setRetryAnalyzer(DisabledRetryAnalyzer.class);
		new TestListener().transform(annotation, null, null, null);
		assertEquals(annotation.getRetryAnalyzerClass(), RetryAnalyzer.class);
	}

	@Test
	public void attachesRetryAnalyzerWhenNoneIsSetAtAll() {
		TestAnnotation annotation = new TestAnnotation();
		new TestListener().transform(annotation, null, null, null);
		assertEquals(annotation.getRetryAnalyzerClass(), RetryAnalyzer.class);
	}

	@Test
	public void keepsATestsOwnRetryAnalyzer() {
		TestAnnotation annotation = new TestAnnotation();
		annotation.setRetryAnalyzer(OwnRetry.class);
		new TestListener().transform(annotation, null, null, null);
		assertEquals(annotation.getRetryAnalyzerClass(), OwnRetry.class);
	}
}
