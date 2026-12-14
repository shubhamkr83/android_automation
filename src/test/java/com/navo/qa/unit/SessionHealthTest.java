package com.navo.qa.unit;

import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import org.openqa.selenium.NoSuchSessionException;
import org.openqa.selenium.WebDriverException;
import org.testng.annotations.Test;

import com.navo.qa.driver.SessionHealth;

public class SessionHealthTest {

	@Test
	public void answeringSessionIsAlive() {
		assertTrue(SessionHealth.isAlive(() -> { }));
	}

	@Test
	public void noSuchSessionIsDead() {
		assertFalse(SessionHealth.isAlive(() -> {
			throw new NoSuchSessionException("A session is either terminated or not started");
		}));
	}

	@Test
	public void crashedInstrumentationIsDead() {
		assertFalse(SessionHealth.isAlive(() -> {
			throw new WebDriverException("socket hang up\ninstrumentation process is not running");
		}));
	}

	@Test(expectedExceptions = IllegalStateException.class)
	public void nonDriverErrorsPropagate() {
		SessionHealth.isAlive(() -> {
			throw new IllegalStateException("bug in the probe");
		});
	}
}
