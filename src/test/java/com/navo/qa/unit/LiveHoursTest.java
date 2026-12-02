package com.navo.qa.unit;

import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.time.LocalDateTime;

import org.testng.annotations.Test;

import com.navo.qa.screens.HomeScreen;

/** The guard that keeps HOME-09 from tapping Live inside expert hours (a tap there joins a real call). */
public class LiveHoursTest {

	/** 2026-11-30 is a Monday. */
	private static LocalDateTime at(int dayOfMonth, int hour, int minute) {
		return LocalDateTime.of(2026, 11, dayOfMonth, hour, minute);
	}

	@Test
	public void insideMondayToSaturdayTenToSeven() {
		assertTrue(HomeScreen.withinLiveHours(at(30, 10, 0)), "Mon 10:00");
		assertTrue(HomeScreen.withinLiveHours(at(30, 14, 30)), "Mon 14:30");
		assertTrue(HomeScreen.withinLiveHours(LocalDateTime.of(2026, 12, 5, 18, 59)), "Sat 18:59");
	}

	@Test
	public void marginBeforeOpeningCountsAsInside() {
		assertTrue(HomeScreen.withinLiveHours(at(30, 9, 50)), "Mon 09:50");
		assertTrue(HomeScreen.withinLiveHours(at(30, 9, 59)), "Mon 09:59");
		assertFalse(HomeScreen.withinLiveHours(at(30, 9, 49)), "Mon 09:49");
	}

	@Test
	public void outsideEveningsNightsAndSunday() {
		assertFalse(HomeScreen.withinLiveHours(at(30, 19, 0)), "Mon 19:00");
		assertFalse(HomeScreen.withinLiveHours(at(30, 0, 30)), "Mon 00:30");
		assertFalse(HomeScreen.withinLiveHours(at(29, 12, 0)), "Sun 12:00");
		assertFalse(HomeScreen.withinLiveHours(LocalDateTime.of(2026, 12, 6, 9, 55)), "Sun 09:55");
	}

	@Test
	public void tapRefusedInsideHoursAndMargin() {
		assertFalse(HomeScreen.mayTapLive(at(30, 10, 0)), "Mon 10:00");
		assertFalse(HomeScreen.mayTapLive(LocalDateTime.of(2026, 12, 5, 18, 59)), "Sat 18:59");
		assertFalse(HomeScreen.mayTapLive(at(30, 9, 55)), "Mon 09:55 (inside the 10-minute margin)");
	}

	@Test
	public void tapAllowedOutsideHours() {
		assertTrue(HomeScreen.mayTapLive(at(29, 12, 0)), "Sun 12:00");
		assertTrue(HomeScreen.mayTapLive(at(30, 19, 0)), "Mon 19:00");
		assertTrue(HomeScreen.mayTapLive(at(30, 9, 40)), "Mon 09:40");
	}
}
