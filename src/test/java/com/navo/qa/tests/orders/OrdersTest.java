package com.navo.qa.tests.orders;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import org.testng.annotations.Test;

import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.BottomNav.Tab;
import com.navo.qa.screens.OrderDetailScreen;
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

	@Test(groups = { "regression" }, description = "ORD-02: the first order opens its detail with a status section; Back returns to Orders")
	public void orderDetailShowsStatus() {
		LoginFlow.ensureLoggedIn().bottomNav().open(Tab.ORDERS);
		OrdersScreen orders = new OrdersScreen().waitLoaded();

		OrderDetailScreen detail = orders.openFirstOrder();
		assertFalse(detail.statusText().isBlank(), "Order detail shows a status text");
		if (detail.layout() == OrderDetailScreen.Layout.PO_JOURNEY) {
			assertTrue(detail.status().isPresent(), "po_journey detail shows one status section");
			// Optional: Track exists only for arriving orders and opens a Chrome Custom Tab; true means it went and came back.
			detail.openTrackingCustomTabAndBack();
		}

		orders = detail.backToOrders();
		assertEquals(orders.state(), OrdersScreen.State.ROWS, "Back on the Orders list");
	}
}
