package com.navo.qa.tests.orders;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import org.testng.annotations.Test;

import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.BottomNav.Tab;
import com.navo.qa.screens.OrdersScreen;
import com.navo.qa.tests.BaseTest;

public class OrdersTest extends BaseTest {

	@Test(groups = { "smoke", "regression" }, description = "ORD-01: Orders shows 'My Orders' with rows or the empty state")
	public void ordersShowRowsOrEmptyState() {
		LoginFlow.ensureLoggedIn().bottomNav().open(Tab.ORDERS);

		OrdersScreen orders = new OrdersScreen().waitLoaded();
		assertEquals(orders.title(), "My Orders", "Orders title");
		// Which one depends on the account's order history; either is a pass.
		if (orders.state() == OrdersScreen.State.ROWS) {
			assertTrue(orders.hasRows(), "Order rows shown");
		} else {
			assertTrue(orders.hasEmptyState(), "Empty state shown");
		}
	}
}
