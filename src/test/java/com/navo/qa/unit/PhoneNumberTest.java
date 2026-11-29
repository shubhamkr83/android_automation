package com.navo.qa.unit;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertThrows;

import org.testng.annotations.Test;

import com.navo.qa.flows.LoginFlow;

public class PhoneNumberTest {

	@Test
	public void acceptsCommonIndianFormats() {
		for (String raw : new String[] { "9876543210", "+919876543210", "919876543210", "09876543210",
				"+91 98765 43210", "98765-43210" }) {
			assertEquals(LoginFlow.normalizeIndianMobile(raw), "9876543210", raw);
		}
	}

	@Test
	public void rejectsWrongLengths() {
		assertThrows(IllegalStateException.class, () -> LoginFlow.normalizeIndianMobile("12345"));
		assertThrows(IllegalStateException.class, () -> LoginFlow.normalizeIndianMobile("+4498765432101"));
	}
}
