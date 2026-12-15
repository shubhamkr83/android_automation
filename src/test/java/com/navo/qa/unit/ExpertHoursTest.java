package com.navo.qa.unit;

import static org.testng.Assert.assertEquals;

import java.time.LocalDateTime;

import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import com.navo.qa.screens.ChatScreen;

/** The expert-hours window CHAT-04 expects the chat's expert card to follow: Mon-Sat 10:00-18:59. */
public class ExpertHoursTest {

	/** 2026-11-30 is a Monday, 2026-12-05 a Saturday, 2026-12-06 a Sunday. */
	@DataProvider(name = "times")
	public Object[][] times() {
		return new Object[][] { { "2026-11-30T09:59:59", false }, { "2026-11-30T10:00:00", true },
				{ "2026-12-05T18:59:59", true }, { "2026-12-05T19:00:00", false }, { "2026-12-06T12:00:00", false } };
	}

	@Test(dataProvider = "times")
	public void mondayToSaturdayTenToSeven(String time, boolean inside) {
		assertEquals(ChatScreen.withinExpertHours(LocalDateTime.parse(time)), inside, time);
	}
}
