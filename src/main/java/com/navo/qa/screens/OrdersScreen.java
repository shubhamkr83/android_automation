package com.navo.qa.screens;

import java.time.Duration;
import java.util.Optional;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

/** Orders tab ({@code MyPaymentFragment}, {@code fragment_post_order}): order rows, or the empty state. */
public class OrdersScreen extends BaseScreen {

	private static final String PKG = com.navo.qa.config.Config.get().appPackage();

	public enum State {
		ROWS, EMPTY
	}

	/** "My Orders", hard-coded in the layout (not translated). */
	private static final By TITLE = id("tvTitle");
	/** Order row root ({@code group_order}) of {@code PostOrderAdapter}; the optional top banner is not a row. */
	/**
	 * An order row. Card layouts differ between builds: {@code group_order} (root {@code clSeller}) and the shipment
	 * card {@code order_tab_layout} (its root LinearLayout is dropped from the UI tree, so its order id text is used)
	 * in po_journey; a newer build seen on device lists checkouts in {@code rvCheckouts} ({@code checkoutHeaderRoot}).
	 */
	private static final By ROW = By.xpath("//*[@resource-id='" + PKG + ":id/postOrderRecyclerView']//*[@resource-id='"
			+ PKG + ":id/clSeller' or @resource-id='" + PKG + ":id/tv_order_id'] | //*[@resource-id='" + PKG
			+ ":id/rvCheckouts']//*[@resource-id='" + PKG + ":id/checkoutHeaderRoot']");
	private static final By EMPTY = id("clEmptystate");

	/** po_journey: the order id text of a shipment card; a tap reaches the card's {@code llOrder} click handler. */
	private static final By PO_ORDER_OPEN = descendant("postOrderRecyclerView", "tv_order_id");
	/** Newer build (ids from the device, not in source): first shipment row's chevron and status headline. */
	private static final String FIRST_SHIPMENT = "(//*[@resource-id='" + PKG + ":id/rvCheckouts']//*[@resource-id='"
			+ PKG + ":id/shipmentRoot'])[1]";
	private static final By SHIPMENT_CHEVRON = By
			.xpath(FIRST_SHIPMENT + "//*[@resource-id='" + PKG + ":id/shipmentChevronButton']");
	private static final By SHIPMENT_HEADLINE = By
			.xpath(FIRST_SHIPMENT + "//*[@resource-id='" + PKG + ":id/shipmentHeadline']");

	public OrdersScreen waitLoaded() {
		visible(TITLE);
		return this;
	}

	public String title() {
		return textOf(TITLE);
	}

	public boolean hasRows() {
		return isShown(ROW, Duration.ofSeconds(5));
	}

	public boolean hasEmptyState() {
		return isShown(EMPTY, Duration.ofSeconds(5));
	}

	/** Waits for the first page: rows or the empty state. Fails if neither shows (the app has no error view). */
	public State state() {
		By seen = waitForAny(Duration.ofSeconds(20), ROW, EMPTY)
				.orElseThrow(() -> new IllegalStateException("Orders showed neither rows nor the empty state"));
		return seen == ROW ? State.ROWS : State.EMPTY;
	}

	/**
	 * Opens the first order and waits for its detail. Never taps a row's {@code btn_pay}, stars or exchange button:
	 * po_journey rows open from the order id text, newer-build rows from their chevron. Fails when there are no orders.
	 */
	public OrderDetailScreen openFirstOrder() {
		if (state() == State.EMPTY) {
			throw new IllegalStateException("Test account has no orders: ORD-02 needs at least one");
		}
		SystemDialogs dialogs = new SystemDialogs();
		for (int i = 0; i < 3; i++) {
			By seen = waitForAny(Duration.ofSeconds(20), PO_ORDER_OPEN, SHIPMENT_CHEVRON, SystemDialogs.RATING_NOT_NOW)
					.orElseThrow(() -> new IllegalStateException("Orders list shows no order to open"));
			if (seen == SystemDialogs.RATING_NOT_NOW) {
				dialogs.dismissRatingIfShown(Duration.ofSeconds(1));
				continue;
			}
			if (seen == PO_ORDER_OPEN) {
				tap(PO_ORDER_OPEN);
				return new OrderDetailScreen().waitOpened(Optional.empty());
			}
			Optional<String> headline = isShown(SHIPMENT_HEADLINE, Duration.ofSeconds(2))
					? Optional.of(textOf(SHIPMENT_HEADLINE).trim()).filter(h -> !h.isEmpty())
					: Optional.empty();
			tap(SHIPMENT_CHEVRON);
			return new OrderDetailScreen().waitOpened(headline);
		}
		throw new IllegalStateException("Rating sheet kept covering the Orders list");
	}
}
