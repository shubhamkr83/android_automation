package com.navo.qa.unit;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertSame;
import static org.testng.Assert.assertTrue;

import org.testng.annotations.Test;

import com.navo.qa.driver.DriverManager;

public class DriverManagerTest {

	@Test
	public void missingDriverNamesTheStartFailure() {
		RuntimeException cause = new RuntimeException("SessionNotCreatedException: device offline");
		IllegalStateException e = DriverManager.missingDriver(cause);
		assertTrue(e.getMessage().contains("driver start failed"), e.getMessage());
		assertTrue(e.getMessage().contains("device offline"), e.getMessage());
		assertSame(e.getCause(), cause);
	}

	@Test
	public void missingDriverWithoutStartFailurePointsAtBaseTest() {
		IllegalStateException e = DriverManager.missingDriver(null);
		assertEquals(e.getMessage(), "No driver for this thread. Is the test extending BaseTest?");
		assertNull(e.getCause());
	}

	@Test
	public void failedStartIsNamedByGetDriverOnThatThread() throws Exception {
		// A missing app.path makes DriverFactory throw before any Appium connection. Own thread: the state is per thread.
		String key = "app.path";
		String before = System.getProperty(key);
		System.setProperty(key, "no/such/dir/missing.apk");
		Throwable[] seen = new Throwable[2];
		try {
			Thread t = new Thread(() -> {
				try {
					DriverManager.start();
				} catch (Throwable e) {
					seen[0] = e;
				}
				try {
					DriverManager.getDriver();
				} catch (Throwable e) {
					seen[1] = e;
				}
			});
			t.start();
			t.join(30_000);
		} finally {
			if (before == null) {
				System.clearProperty(key);
			} else {
				System.setProperty(key, before);
			}
		}
		assertTrue(seen[0] != null && seen[0].getMessage().contains("app.path does not exist"), String.valueOf(seen[0]));
		assertTrue(seen[1] instanceof IllegalStateException, String.valueOf(seen[1]));
		assertSame(seen[1].getCause(), seen[0]);
	}
}
