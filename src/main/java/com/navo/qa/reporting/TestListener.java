package com.navo.qa.reporting;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.Date;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.openqa.selenium.OutputType;
import org.testng.IAnnotationTransformer;
import org.testng.IConfigurationListener;
import org.testng.IInvokedMethod;
import org.testng.IInvokedMethodListener;
import org.testng.ISuite;
import org.testng.ISuiteListener;
import org.testng.ITestListener;
import org.testng.ITestResult;
import org.testng.annotations.ITestAnnotation;

import com.aventstack.extentreports.ExtentTest;
import com.aventstack.extentreports.Status;
import com.navo.qa.driver.DriverManager;

import io.appium.java_client.android.AndroidDriver;

/**
 * Register once per suite XML. It:
 * <ul>
 *   <li>attaches {@link RetryAnalyzer} to every test that does not declare its own,</li>
 *   <li>writes the Extent HTML report with a screenshot on failure,</li>
 *   <li>logs failed set-up / tear-down methods (e.g. the driver not starting) with their stack trace and reports
 *       them, since the tests they block are only marked skipped,</li>
 *   <li>emails the summary at suite end when configured.</li>
 * </ul>
 */
public class TestListener implements ITestListener, ISuiteListener, IAnnotationTransformer, IConfigurationListener,
		IInvokedMethodListener {

	private static final Logger log = LogManager.getLogger(TestListener.class);

	@Override
	@SuppressWarnings("rawtypes")
	public void transform(ITestAnnotation annotation, Class testClass, Constructor testConstructor, Method testMethod) {
		if (annotation.getRetryAnalyzerClass() == null
				|| annotation.getRetryAnalyzerClass() == org.testng.internal.annotations.DisabledRetryAnalyzer.class) {
			annotation.setRetryAnalyzer(RetryAnalyzer.class);
		}
	}

	@Override
	public void onStart(ISuite suite) {
		log.info("Suite started: {}", suite.getName());
		try {
			ExtentManager.reports();
		} catch (RuntimeException e) {
			// TestNG does not guard suite listeners; a reporting failure must not abort the run.
			log.error("Could not initialise the Extent report: {}", e.toString());
		}
	}

	@Override
	public void onTestStart(ITestResult result) {
		String name = result.getTestClass().getRealClass().getSimpleName() + "." + result.getMethod().getMethodName();
		ExtentManager.start(name, result.getMethod().getDescription());
		log.info("START {}", name);
	}

	@Override
	public void onTestSuccess(ITestResult result) {
		log("PASS", result);
		ExtentTest test = ExtentManager.current();
		if (test != null) {
			test.pass("Passed");
		}
		ScreenRecorder.settle(test, result);
		ExtentManager.end();
	}

	@Override
	public void onTestFailure(ITestResult result) {
		log("FAIL", result);
		ExtentTest test = ExtentManager.current();
		if (test != null) {
			test.fail(result.getThrowable());
			attachScreenshot(test, result);
			FailureEvidence.attach(test, result, DriverManager.getDriverOrNull());
		}
		ScreenRecorder.settle(test, result);
		ExtentManager.end();
	}

	@Override
	public void onTestSkipped(ITestResult result) {
		ExtentTest test = ExtentManager.current();
		if (result.wasRetried()) {
			log("RETRY", result);
			if (test != null) {
				test.log(Status.WARNING, "Failed, will be retried: " + result.getThrowable());
				attachScreenshot(test, result);
				FailureEvidence.attach(test, result, DriverManager.getDriverOrNull());
			}
		} else if (result.getThrowable() instanceof KnownBug) {
			log("KNOWN_BUG", result);
			if (test != null) {
				test.skip("KNOWN BUG: " + result.getThrowable().getMessage());
			}
		} else {
			log("SKIP", result);
			if (test != null) {
				test.skip(result.getThrowable() == null ? "Skipped" : String.valueOf(result.getThrowable()));
			}
		}
		ScreenRecorder.settle(test, result);
		ExtentManager.end();
	}

	@Override
	public void beforeInvocation(IInvokedMethod method, ITestResult result) {
		if (method.isTestMethod()) {
			KnownBug.clearPending();
			ScreenRecorder.start(DriverManager.getDriverOrNull());
		}
	}

	/** Turns a test that only hit known app bugs into KNOWN_BUG (see {@link KnownBug}); runs before onTest*. */
	@Override
	public void afterInvocation(IInvokedMethod method, ITestResult result) {
		if (method.isTestMethod()) {
			ScreenRecorder.stop(DriverManager.getDriverOrNull());
			KnownBug.settle(result);
		}
	}

	@Override
	public void onConfigurationFailure(ITestResult result) {
		String name = "Setup " + result.getTestClass().getRealClass().getSimpleName() + "."
				+ result.getMethod().getMethodName();
		Throwable t = result.getThrowable();
		if (t instanceof IllegalStateException && t.getCause() != null
				&& String.valueOf(t.getMessage()).startsWith("No driver: driver start failed")) {
			// Knock-on of a failed driver start, whose stack trace is already logged once: one line is enough.
			log.error("SETUP FAILED {}: {}", name, t.getMessage());
		} else {
			log.error("SETUP FAILED {}", name, t);
		}
		try {
			ExtentTest test = ExtentManager.start(name, "Set-up / tear-down method; tests that depend on it are skipped");
			test.fail(result.getThrowable());
			attachScreenshot(test, result);
			FailureEvidence.attach(test, result, DriverManager.getDriverOrNull());
		} catch (RuntimeException e) {
			log.warn("Could not report the set-up failure: {}", e.toString());
		} finally {
			ExtentManager.end();
		}
	}

	@Override
	public void onFinish(ISuite suite) {
		try {
			ExtentManager.flush();
			RunSummary summary = RunSummary.of(suite);
			log.info("Suite finished: {} total, {} passed, {} failed, {} skipped, {} known bugs, {} setup failures. "
					+ "Report: {}", summary.total(), summary.count(RunSummary.Outcome.PASSED),
					summary.count(RunSummary.Outcome.FAILED), summary.count(RunSummary.Outcome.SKIPPED),
					summary.count(RunSummary.Outcome.KNOWN_BUG), summary.setupFailures().size(), ExtentManager.reportFile());
			for (RunSummary.Row r : summary.passedOnRetry()) {
				log.warn("Passed only on retry (flaky): {}.{}", r.className, r.method);
			}
			for (RunSummary.Row r : summary.setupFailures()) {
				log.error("Setup failure: {}.{}: {}", r.className, r.method, r.error);
			}
			EmailReporter.sendIfConfigured(suite.getName(), summary, ExtentManager.reportFile());
		} catch (RuntimeException e) {
			log.error("Suite reporting failed: {}", e.toString());
		}
	}

	private static void log(String what, ITestResult r) {
		Throwable t = r.getThrowable();
		if (t == null) {
			log.info("{} {}", what, r.getMethod().getMethodName());
		} else {
			log.info("{} {}: {}", what, r.getMethod().getMethodName(), t.toString());
		}
	}

	private static void attachScreenshot(ExtentTest test, ITestResult result) {
		AndroidDriver driver = DriverManager.getDriverOrNull();
		if (driver == null) {
			return;
		}
		try {
			File src = driver.getScreenshotAs(OutputType.FILE);
			String file = result.getMethod().getMethodName() + "_"
					+ new SimpleDateFormat("HHmmss_SSS").format(new Date()) + ".png";
			Path target = ExtentManager.SCREENSHOT_DIR.resolve(file);
			Files.createDirectories(target.getParent());
			Files.copy(src.toPath(), target, StandardCopyOption.REPLACE_EXISTING);
			// Path relative to the report file so the reports/ folder stays portable.
			test.addScreenCaptureFromPath("screenshots/" + file);
		} catch (IOException | RuntimeException e) {
			// The test outcome is already recorded; a missing screenshot must not mask it.
			log.warn("Could not capture screenshot: {}", e.toString());
		}
	}
}
