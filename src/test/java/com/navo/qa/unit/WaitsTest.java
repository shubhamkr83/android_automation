package com.navo.qa.unit;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertSame;

import java.time.Duration;

import org.testng.annotations.Test;

import com.navo.qa.core.Waits;

public class WaitsTest {

	@Test
	public void unsetScaleIsOne() {
		assertEquals(Waits.parseScale(null), 1.0);
	}

	@Test
	public void scaleMultipliesTimeouts() {
		assertEquals(Waits.scaled(Duration.ofSeconds(20), Waits.parseScale("1.5")), Duration.ofSeconds(30));
		assertEquals(Waits.scaled(Duration.ofSeconds(20), Waits.parseScale(" 0.5 ")), Duration.ofSeconds(10));
	}

	@Test
	public void scaleOfOneLeavesTimeoutsAlone() {
		Duration d = Duration.ofMillis(1234);
		assertSame(Waits.scaled(d, 1.0), d);
	}

	@Test(expectedExceptions = IllegalStateException.class, expectedExceptionsMessageRegExp = ".*positive.*")
	public void zeroScaleIsRejected() {
		Waits.parseScale("0");
	}

	@Test(expectedExceptions = IllegalStateException.class, expectedExceptionsMessageRegExp = ".*number.*")
	public void textScaleIsRejected() {
		Waits.parseScale("fast");
	}
}
