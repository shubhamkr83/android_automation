package com.navo.qa.reporting;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.util.Date;

import com.aventstack.extentreports.ExtentReports;
import com.aventstack.extentreports.ExtentTest;
import com.aventstack.extentreports.reporter.ExtentSparkReporter;
import com.navo.qa.config.Config;

/** One Extent HTML report per run, one ExtentTest per test attempt (thread-local). */
public final class ExtentManager {

	public static final Path REPORT_DIR = Paths.get("reports");
	public static final Path SCREENSHOT_DIR = REPORT_DIR.resolve("screenshots");

	private static ExtentReports extent;
	private static Path reportFile;
	private static final ThreadLocal<ExtentTest> CURRENT = new ThreadLocal<>();

	private ExtentManager() {
	}

	public static synchronized ExtentReports reports() {
		if (extent == null) {
			String stamp = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss").format(new Date());
			reportFile = REPORT_DIR.resolve("TestReport_" + stamp + ".html").toAbsolutePath();
			ExtentSparkReporter spark = new ExtentSparkReporter(reportFile.toString());
			spark.config().setDocumentTitle("Navo Buyer App - Test Report");
			spark.config().setReportName("Navo Buyer App Automation");
			extent = new ExtentReports();
			extent.attachReporter(spark);
			Config cfg = Config.get();
			extent.setSystemInfo("Platform", cfg.platform().name());
			extent.setSystemInfo("App package", cfg.get("app.package", "-"));
		}
		return extent;
	}

	public static synchronized Path reportFile() {
		reports();
		return reportFile;
	}

	public static ExtentTest start(String name, String description) {
		ExtentTest test = reports().createTest(name, description);
		CURRENT.set(test);
		return test;
	}

	public static ExtentTest current() {
		return CURRENT.get();
	}

	public static void end() {
		CURRENT.remove();
	}

	public static synchronized void flush() {
		if (extent != null) {
			extent.flush();
		}
	}
}
