package com.navo.qa.tests.orders;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.testng.SkipException;
import org.testng.annotations.Test;

import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.BottomNav.Tab;
import com.navo.qa.screens.OrderDetailScreen;
import com.navo.qa.screens.OrderDetailScreen.Status;
import com.navo.qa.screens.OrdersScreen;
import com.navo.qa.screens.OrdersScreen.OrderGroup;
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

	/**
	 * po_journey: the detail shows the status section the Orders row shows (both pick it from the order's
	 * {@code mappedStatus}: {@code OrderStatusAdapter} for the row, {@code OrderDetailFragment.setupOrderStatus} for the
	 * detail), and its payment summary line says so for delivered ("Delivered on <date>"), cancelled ("Your Order is
	 * Cancelled") and failed ("Delivery Failed!") orders ({@code OrderDetailFragment.setUi}, English texts). The row's
	 * section is compared only when it is on screen.
	 */
	@Test(groups = { "regression" }, description = "ORD-02: the first order opens its detail with the status section its row shows; Back returns to Orders")
	public void orderDetailShowsStatus() {
		LoginFlow.ensureLoggedIn().bottomNav().open(Tab.ORDERS);
		OrdersScreen orders = new OrdersScreen().waitLoaded();
		if (orders.state() == OrdersScreen.State.EMPTY) {
			throw new SkipException("Test account has no orders: ORD-02 needs at least one");
		}
		Optional<Status> rowStatus = orders.firstRowStatus();

		OrderDetailScreen detail = orders.openFirstOrder();
		assertFalse(detail.statusText().isBlank(), "Order detail shows a status text");
		if (detail.layout() == OrderDetailScreen.Layout.PO_JOURNEY) {
			assertTrue(detail.status().isPresent(), "po_journey detail shows one status section");
			Status status = detail.status().get();
			rowStatus.ifPresent(row -> assertEquals(status, row, "Detail status section matches the first Orders row"));
			// Optional: Track exists only for arriving orders and opens a Chrome Custom Tab; true means it went and came back.
			detail.openTrackingCustomTabAndBack();
			switch (status) {
			case DELIVERED -> {
				String summary = detail.summaryText();
				assertTrue(summary.startsWith("Delivered on "), "Delivered order's summary: " + summary);
			}
			case CANCELLED -> assertEquals(detail.summaryText(), "Your Order is Cancelled", "Cancelled order's summary");
			case FAILED -> assertEquals(detail.summaryText(), "Delivery Failed!", "Failed delivery's summary");
			default -> {
				// booked / awaiting payment / dispatched / arriving: the summary shows an amount, not the status
			}
			}
		}

		orders = detail.backToOrders();
		assertEquals(orders.state(), OrdersScreen.State.ROWS, "Back on the Orders list");
	}

	/**
	 * "Invoice" shows only when the order's first shipment has an invoice link (OrderDetailFragment.kt:400-407); a tap
	 * opens the link in a Chrome Custom Tab and also downloads the PDF into the app's own files folder
	 * (OrderDetailFragment.kt:773-791). Checked on the first order only.
	 */
	@Test(groups = "regression", description = "ORD-02: the order detail's Invoice button opens a Chrome Custom Tab; Back returns to the order detail")
	public void orderInvoiceOpensCustomTab() {
		LoginFlow.ensureLoggedIn().bottomNav().open(Tab.ORDERS);
		OrdersScreen orders = new OrdersScreen().waitLoaded();
		if (orders.state() == OrdersScreen.State.EMPTY) {
			throw new SkipException("Test account has no orders: ORD-02 needs at least one");
		}
		OrderDetailScreen detail = orders.openFirstOrder();
		if (!detail.hasInvoice()) {
			throw new SkipException("First order ('" + detail.statusText() + "', " + detail.layout()
					+ " layout) shows no Invoice button: its shipment has no invoice link yet");
		}

		assertTrue(detail.openInvoice(), "Invoice opens a Chrome Custom Tab");
		assertTrue(detail.backFromInvoice(), "Back closes the Custom Tab and returns to the order detail");
	}

	/** Order groups the backend returns per page ({@code getUserOrders}: limit 5). */
	private static final int ORDERS_PAGE = 5;
	/** Groups read for the paging check: into the third page. */
	private static final int PAGING_GROUPS = 12;

	/**
	 * v1 list (the debug build's {@code RemoteConfig.isMyOrdersV2Enabled()} is false): scrolling past the first page
	 * loads the next one, and no order group (date header + first order id; ids are unique) shows twice.
	 */
	@Test(groups = { "regression" }, description = "ORD-01: scrolling Orders past the first page (5 orders) loads more and repeats none")
	public void ordersPageOnWithoutRepeats() {
		LoginFlow.ensureLoggedIn().bottomNav().open(Tab.ORDERS);
		OrdersScreen orders = new OrdersScreen().waitLoaded();
		if (orders.state() == OrdersScreen.State.EMPTY) {
			throw new SkipException("Test account has no orders: ORD-01 paging needs more than " + ORDERS_PAGE);
		}
		if (orders.listsCheckouts()) {
			throw new SkipException("This build lists checkouts (rvCheckouts, My Orders v2): ORD-01 paging reads the v1 order groups");
		}

		List<OrderGroup> groups = orders.collectGroups(PAGING_GROUPS);
		if (groups.size() <= ORDERS_PAGE) {
			throw new SkipException("Test account shows " + groups.size() + " orders: ORD-01 paging needs more than "
					+ ORDERS_PAGE + " (one backend page)");
		}
		Set<OrderGroup> distinct = new HashSet<>();
		List<OrderGroup> repeated = new ArrayList<>();
		for (OrderGroup g : groups) {
			if (!distinct.add(g)) {
				repeated.add(g);
			}
		}
		assertTrue(repeated.isEmpty(), "Orders repeated across pages: " + repeated + " (of " + groups.size()
				+ " read: " + groups + ")");
	}
}
