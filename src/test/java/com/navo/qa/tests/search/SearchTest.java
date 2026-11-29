package com.navo.qa.tests.search;

import static org.testng.Assert.assertTrue;

import org.testng.annotations.Test;

import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.HomeScreen;
import com.navo.qa.screens.ProductScreen;
import com.navo.qa.screens.SearchScreen;
import com.navo.qa.tests.BaseTest;

public class SearchTest extends BaseTest {

	@Test(groups = { "smoke", "regression" }, description = "SRCH-01: text search shows results; the first opens its product page")
	public void textSearchOpensProductPage() {
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded();
		// The icon is hidden outside the india zone and for one-day-delivery users; the test account is india zone.
		assertTrue(home.hasSearch(), "Search icon on Home (needs an india-zone, non one-day-delivery account)");

		SearchScreen search = home.openSearch().search("saree");
		assertTrue(search.hasResults(), "Results for 'saree'");

		ProductScreen product = search.openFirstResult();
		assertTrue(product.hasBuyBar(), "Product page bottom bar (Add / cart / out of stock)");
	}
}
