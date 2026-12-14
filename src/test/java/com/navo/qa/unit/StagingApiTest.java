package com.navo.qa.unit;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertThrows;

import java.net.URI;
import java.util.Map;

import org.testng.annotations.Test;

import com.navo.qa.seed.StagingApiAccess;

/** Seeding must never write to production: only https on the staging host is accepted. */
public class StagingApiTest {

	@Test
	public void acceptsStagingAndAddsTrailingSlash() {
		assertEquals(StagingApiAccess.checkHost(URI.create("https://sapi.navofashion.in")).toString(),
				"https://sapi.navofashion.in/");
	}

	@Test
	public void refusesProduction() {
		assertThrows(IllegalStateException.class,
				() -> StagingApiAccess.checkHost(URI.create("https://api.navofashion.in/")));
	}

	@Test
	public void refusesLookalikeAndPlainHttp() {
		assertThrows(IllegalStateException.class,
				() -> StagingApiAccess.checkHost(URI.create("https://sapi.navofashion.in.evil.com/")));
		assertThrows(IllegalStateException.class,
				() -> StagingApiAccess.checkHost(URI.create("http://sapi.navofashion.in/")));
	}

	@Test
	public void refusesProductionEvenWhenConstructed() {
		assertThrows(IllegalStateException.class, () -> StagingApiAccess.create("https://api.navofashion.in/", "k"));
	}

	@Test
	public void grantBodyIsAShortFlatServiceCouponWithNoMinimum() {
		Map<String, Object> body = StagingApiAccess.grantBody("u1", 50, 1);
		assertEquals(body.get("couponType"), "SERVICE");
		assertEquals(body.get("amountRupees"), 50);
		assertEquals(body.get("validityDays"), 1);
		assertEquals(body.get("minOrderValueRupees"), 0);
		assertEquals(body.get("buyerId"), "u1");
	}

	@Test
	public void unwrapReadsDataEnvelopeOrBareBody() {
		assertEquals(StagingApiAccess.unwrap(Map.of("data", Map.of("_id", "x"))), Map.of("_id", "x"));
		assertEquals(StagingApiAccess.unwrap(Map.of("_id", "y")), Map.of("_id", "y"));
	}
}
