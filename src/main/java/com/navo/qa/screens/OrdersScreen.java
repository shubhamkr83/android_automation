package com.navo.qa.screens;

import java.time.Duration;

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
}
