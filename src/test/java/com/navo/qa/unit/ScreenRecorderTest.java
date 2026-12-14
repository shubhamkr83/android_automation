package com.navo.qa.unit;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.testng.ITestNGMethod;
import org.testng.ITestResult;
import org.testng.annotations.Test;

import com.navo.qa.reporting.ScreenRecorderAccess;

/** A held recording is saved only for failed or retried tests, and is dropped after every outcome. */
public class ScreenRecorderTest {

	private static final byte[] VIDEO = "fake mp4 bytes".getBytes(StandardCharsets.UTF_8);

	private static ITestResult result(int status, boolean retried) {
		ITestNGMethod m = (ITestNGMethod) Proxy.newProxyInstance(ITestNGMethod.class.getClassLoader(),
				new Class<?>[] { ITestNGMethod.class },
				(p, meth, args) -> "getMethodName".equals(meth.getName()) ? "sampleTest" : null);
		return (ITestResult) Proxy.newProxyInstance(ITestResult.class.getClassLoader(),
				new Class<?>[] { ITestResult.class }, (p, meth, args) -> {
					switch (meth.getName()) {
					case "getStatus":
						return status;
					case "wasRetried":
						return retried;
					case "getMethod":
						return m;
					default:
						return null;
					}
				});
	}

	private static Path tempDir() throws IOException {
		Path dir = Files.createTempDirectory("rec");
		dir.toFile().deleteOnExit();
		return dir;
	}

	private static List<Path> videosAfter(ITestResult result) throws IOException {
		Path dir = tempDir();
		ScreenRecorderAccess.hold(Base64.getMimeEncoder().encodeToString(VIDEO));
		ScreenRecorderAccess.settle(result, dir);
		try (Stream<Path> files = Files.list(dir)) {
			List<Path> list = files.collect(Collectors.toList());
			list.forEach(f -> f.toFile().deleteOnExit()); // registered after the dir, so deleted before it
			return list;
		}
	}

	@Test
	public void failureKeepsTheDecodedVideo() throws IOException {
		List<Path> videos = videosAfter(result(ITestResult.FAILURE, false));
		assertEquals(videos.size(), 1);
		assertTrue(videos.get(0).getFileName().toString().matches("sampleTest_\\d{6}_\\d{3}_video\\.mp4"),
				videos.get(0).toString());
		assertEquals(Files.readAllBytes(videos.get(0)), VIDEO);
	}

	@Test
	public void retriedFailureKeepsTheVideo() throws IOException {
		assertEquals(videosAfter(result(ITestResult.SKIP, true)).size(), 1);
	}

	@Test
	public void passAndSkipDiscardTheVideo() throws IOException {
		assertTrue(videosAfter(result(ITestResult.SUCCESS, false)).isEmpty());
		assertTrue(videosAfter(result(ITestResult.SKIP, false)).isEmpty());
	}

	@Test
	public void videoIsDroppedAfterSettling() throws IOException {
		videosAfter(result(ITestResult.SUCCESS, false));
		Path dir = tempDir();
		ScreenRecorderAccess.settle(result(ITestResult.FAILURE, false), dir);
		try (Stream<Path> files = Files.list(dir)) {
			assertEquals(files.count(), 0L, "A pass's video must not leak into the next test's failure");
		}
	}
}
