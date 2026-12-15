package com.navo.qa.screens;

import java.time.Duration;
import java.util.Optional;

import org.openqa.selenium.By;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

import com.navo.qa.config.Config;
import com.navo.qa.core.BaseScreen;

import io.appium.java_client.AppiumBy;

/**
 * Order detail, opened from an Orders row. Read-only: nothing here taps {@code btn_pay} (confirms the order or opens
 * the gateway), the rating stars ({@code ivStar1..5}), {@code mbCall}, {@code mbWhatsapp} or {@code btn_exchange_item}.
 * {@link #openInvoice()} also makes the app download the invoice PDF into its own files folder.
 *
 * <p>Two builds:
 * <ul>
 *   <li><b>po_journey</b> ({@code OrderDetailFragment}, {@code fragment_order_detail}): content ({@code scrollContent})
 *   shows once loaded, with "Ordered on ..." ({@code tvOrderedDate}, only in this layout) and one status section per
 *   {@code mappedStatus} (booked, advance pending, ready for dispatch, arriving, delivered, cancelled, delivery failed),
 *   each with its own status text id. The Orders rows ({@code order_tab_layout}) reuse those ids, but the list is not
 *   on screen while the detail is.</li>
 *   <li><b>Newer build</b> seen on device (Orders list {@code rvCheckouts}), not in the source we have: its detail
 *   screen is unknown. Narrow fallback, to be tuned on device: the checkouts list is gone, a back control is shown,
 *   and a text containing the status headline of the opened row ({@code shipmentHeadline}) is shown.</li>
 * </ul>
 */
public class OrderDetailScreen extends BaseScreen {

	private static final String PKG = Config.get().appPackage();
	private static final String CHROME = "com.android.chrome";

	/** Which detail screen opened. */
	public enum Layout {
		PO_JOURNEY, CHECKOUTS
	}

	/** Status section of the po_journey detail, by its status text id. */
	public enum Status {
		BOOKED("tv_booked_status"), AWAITING_PAYMENT("tv_payment_status"), DISPATCHED("tv_dispatched_status"),
		ARRIVING("tv_arriving_status"), DELIVERED("tv_delivered_status"), CANCELLED("tv_cancel_badge"),
		FAILED("tv_failed_badge");

		final String textId;

		Status(String textId) {
			this.textId = textId;
		}

		/** The status whose text has this full resource id ({@code <package>:id/<textId>}). */
		static Optional<Status> ofResourceId(String rid) {
			for (Status s : values()) {
				if (rid.endsWith(":id/" + s.textId)) {
					return Optional.of(s);
				}
			}
			return Optional.empty();
		}
	}

	/** Status text ids of every section, as an XPath predicate on {@code @resource-id}. */
	static String anyStatusIdPredicate() {
		StringBuilder or = new StringBuilder();
		for (Status s : Status.values()) {
			or.append(or.length() == 0 ? "" : " or ").append("@resource-id='").append(PKG).append(":id/")
					.append(s.textId).append("'");
		}
		return or.toString();
	}

	private static final By LANDMARK = id("tvOrderedDate");
	/** Scrolls the detail until a status text is in view (the sections sit below the order's photos). */
	private static final By ANY_STATUS = AppiumBy.androidUIAutomator(
			"new UiScrollable(new UiSelector().scrollable(true)).scrollIntoView(new UiSelector().resourceIdMatches(\".*:id/("
					+ "tv_booked_status|tv_payment_status|tv_dispatched_status|tv_arriving_status|tv_delivered_status"
					+ "|tv_cancel_badge|tv_failed_badge)\"))");
	/**
	 * Payment summary line ({@code tvPendingAmount}, {@code OrderDetailFragment.setUi}): "Delivered on <date>",
	 * "Your Order is Cancelled", "Delivery Failed!", else the pay-on-delivery amount. Scrolled into view.
	 */
	private static final By SUMMARY = AppiumBy.androidUIAutomator(
			"new UiScrollable(new UiSelector().scrollable(true)).scrollIntoView(new UiSelector().resourceIdMatches(\".*:id/tvPendingAmount\"))");
	/** "Track" (arriving only): a Chrome Custom Tab with the tracking link. */
	private static final By TRACK = descendant("scrollContent", "btn_track_order");

	/** "Invoice" (only in {@code fragment_order_detail}): gone unless the order's first shipment has an invoice link. */
	private static final By INVOICE = id("tvInvoice");

	/** Newer build: the Orders checkouts list, and the back controls a detail screen may use. */
	private static final By CHECKOUTS_LIST = id("rvCheckouts");
	private static final By[] BACK_CONTROLS = { id("ivBack"), id("tvBack"), accessibilityId("Navigate up") };

	private enum Landing {
		PO_JOURNEY, CHECKOUTS, RATING
	}

	private Layout layout;
	private String statusText;
	private Status status;

	/**
	 * Waits for the detail opened from a row: the po_journey landmark or, only when {@code rowHeadline} is known, the
	 * newer-build fallback. Dismisses the rating sheet if it covers the screen first.
	 */
	OrderDetailScreen waitOpened(Optional<String> rowHeadline) {
		SystemDialogs dialogs = new SystemDialogs();
		for (int i = 0; i < 3; i++) {
			Landing seen = landing(rowHeadline).orElseThrow(() -> new IllegalStateException(
					"Order detail did not open: no 'Ordered on' (tvOrderedDate)" + rowHeadline
							.map(h -> ", and no screen with a back control showing '" + h + "'").orElse("")));
			if (seen == Landing.RATING) {
				dialogs.dismissRatingIfShown(Duration.ofSeconds(1));
				continue;
			}
			if (seen == Landing.PO_JOURNEY) {
				layout = Layout.PO_JOURNEY;
				status = statusSection();
				statusText = textOf(descendant("scrollContent", status.textId));
			} else {
				layout = Layout.CHECKOUTS;
				statusText = textOf(textContains(rowHeadline.get()));
			}
			return this;
		}
		throw new IllegalStateException("Rating sheet kept covering the order detail");
	}

	public Layout layout() {
		return layout;
	}

	/** Status text shown on the detail, e.g. "Delivered" or "Arriving on 19-01-2026". */
	public String statusText() {
		return statusText;
	}

	/** The po_journey status section shown; empty on the newer build. */
	public Optional<Status> status() {
		return Optional.ofNullable(status);
	}

	/**
	 * po_journey only: the payment summary line (see {@link #SUMMARY}), scrolled into view. Call it last on the
	 * detail: the scroll can take the "Ordered on" landmark off screen.
	 */
	public String summaryText() {
		return waitFor().until(d -> d.findElement(SUMMARY)).getText();
	}

	/**
	 * po_journey only: when "Track" is shown (arriving orders), taps it and, if a Chrome Custom Tab opens, goes back to
	 * the detail. Returns whether a Custom Tab was opened and closed. Track only ever launches a Custom Tab
	 * ({@code OrderDetailFragment.openCustomTab}); with an empty tracking link nothing opens.
	 */
	public boolean openTrackingCustomTabAndBack() {
		if (layout != Layout.PO_JOURNEY || !isShown(TRACK, Duration.ofSeconds(2))) {
			return false;
		}
		tap(TRACK);
		if (!customTabOpened()) {
			log.info("Track opened no Custom Tab (foreground: {})", driver.getCurrentPackage());
			visible(LANDMARK);
			return false;
		}
		back();
		waitFor().until(d -> PKG.equals(driver.getCurrentPackage()));
		visible(LANDMARK);
		return true;
	}

	private boolean customTabOpened() {
		try {
			return waitFor(Duration.ofSeconds(15)).until(d -> CHROME.equals(driver.getCurrentPackage()));
		} catch (TimeoutException e) {
			return false;
		}
	}

	/** po_journey only: scrolls to the "Invoice" button; false when the order has none (or on the newer build). */
	public boolean hasInvoice() {
		if (layout != Layout.PO_JOURNEY) {
			return false;
		}
		new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1));
		try {
			return scrollToId("tvInvoice").isDisplayed();
		} catch (NoSuchElementException e) {
			return false;
		}
	}

	/** Taps "Invoice" (after {@link #hasInvoice()}) and reports whether Chrome came to the front with a Custom Tab. */
	public boolean openInvoice() {
		tap(INVOICE);
		return customTabOpened();
	}

	/** Presses Back once on the invoice's Custom Tab and reports whether the detail, still at "Invoice", is back. */
	public boolean backFromInvoice() {
		back();
		return isShown(INVOICE, Duration.ofSeconds(20));
	}

	/** Back to the Orders list. */
	public OrdersScreen backToOrders() {
		back();
		return new OrdersScreen();
	}

	private Optional<Landing> landing(Optional<String> rowHeadline) {
		try {
			return Optional.of(waitFor(Duration.ofSeconds(30)).until(d -> {
				if (shown(d, SystemDialogs.RATING_NOT_NOW)) {
					return Landing.RATING;
				}
				if (shown(d, LANDMARK)) {
					return Landing.PO_JOURNEY;
				}
				if (rowHeadline.isPresent() && !shown(d, CHECKOUTS_LIST) && anyShown(d, BACK_CONTROLS)
						&& shown(d, textContains(rowHeadline.get()))) {
					return Landing.CHECKOUTS;
				}
				return null;
			}));
		} catch (TimeoutException e) {
			return Optional.empty();
		}
	}

	/** The po_journey status section; exactly one is visible once the detail has loaded. */
	private Status statusSection() {
		WebElement text = waitFor().until(d -> d.findElement(ANY_STATUS));
		String rid = text.getAttribute("resource-id");
		return Status.ofResourceId(rid).orElseThrow(() -> new IllegalStateException("Unknown status text id " + rid));
	}

	private static boolean shown(WebDriver d, By by) {
		return d.findElements(by).stream().anyMatch(WebElement::isDisplayed);
	}

	private static boolean anyShown(WebDriver d, By... candidates) {
		for (By by : candidates) {
			if (shown(d, by)) {
				return true;
			}
		}
		return false;
	}
}
