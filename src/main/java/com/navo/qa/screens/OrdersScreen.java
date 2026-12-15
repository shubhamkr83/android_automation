package com.navo.qa.screens;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;

import com.navo.qa.core.BaseScreen;
import com.navo.qa.core.Ordering;
import com.navo.qa.core.Waits;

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

	/**
	 * po_journey: every order id ({@code tv_order_id}) and status text in the list, in screen order. A row
	 * ({@code order_tab_layout}) shows its order id above its one visible status section ({@code OrderStatusAdapter}
	 * by the row's status), and its root is dropped from the UI tree, so the first row's status is the first status
	 * text after the first order id and before the second. Found in Java: a {@code count(preceding::…)} XPath broke
	 * UiAutomator2's XPath 2 engine on device (ClassCastException, 2026-12-14).
	 */
	private static final By IDS_AND_STATUSES = By.xpath("//*[@resource-id='" + PKG + ":id/postOrderRecyclerView']//*[@resource-id='"
			+ PKG + ":id/tv_order_id' or " + OrderDetailScreen.anyStatusIdPredicate() + "]");

	/** v1 order list ({@code MyPaymentFragment}); {@code rvCheckouts} is the My Orders v2 list. */
	private static final By GROUP_LIST = id("postOrderRecyclerView");
	private static final By CHECKOUT_LIST = id("rvCheckouts");
	/**
	 * v1: each order group ({@code group_order}) shows its date header {@code tv_order_date} above its status rows
	 * ({@code order_tab_layout}), each with an order id {@code tv_order_id}; read in screen (document) order.
	 */
	private static final By GROUP_TEXTS = By.xpath("//*[@resource-id='" + PKG + ":id/postOrderRecyclerView']//*[@resource-id='"
			+ PKG + ":id/tv_order_date' or @resource-id='" + PKG + ":id/tv_order_id']");
	private static final String DATE_ID = PKG + ":id/tv_order_date";
	/**
	 * Scroll step for {@link #collectGroups}: under half the list, so every group's header and first order id (a header
	 * enters at the bottom and moves up by one step per drag) are on one screen together at least once.
	 */
	private static final double GROUP_STEP = 0.45;
	private static final int MAX_GROUP_SCROLLS = 30;
	/** How long the list may show nothing new before it is taken to have ended: v1 shows no spinner for a next page. */
	private static final Duration NEXT_PAGE_WAIT = Duration.ofSeconds(12);

	/** One v1 order group as shown: its date header and its first order id (order ids are unique). */
	public record OrderGroup(String date, String firstOrderId) {
		@Override
		public String toString() {
			return "'" + date + "' / " + firstOrderId;
		}
	}

	/** A date header ({@code isDate}) or an order id text of the v1 list, in screen order. */
	public record ListText(boolean isDate, String text) {
	}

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
	 * po_journey: the status section the first order row shows; empty when none is on screen (newer build, or the
	 * row's section is below the fold). Call after {@link #state()} has seen rows.
	 */
	public Optional<OrderDetailScreen.Status> firstRowStatus() {
		String orderId = PKG + ":id/tv_order_id";
		int idsSeen = 0;
		for (WebElement el : all(IDS_AND_STATUSES)) {
			String rid = el.getAttribute("resource-id");
			if (orderId.equals(rid)) {
				if (++idsSeen > 1) {
					break;
				}
			} else if (idsSeen == 1 && el.isDisplayed()) {
				return OrderDetailScreen.Status.ofResourceId(rid);
			}
		}
		return Optional.empty();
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

	/** True when the list is the My Orders v2 checkout list ({@code rvCheckouts}). Call after {@link #state()} saw rows. */
	public boolean listsCheckouts() {
		return isPresent(CHECKOUT_LIST);
	}

	/**
	 * v1: reads the order groups from the top of the list down, scrolling, until {@code target} are read or the list
	 * ends (the first {@code target} are returned). The list loads its next page (5 groups) while scrolling, with no
	 * spinner, so a scroll that shows nothing new is followed by more scrolls for up to {@link #NEXT_PAGE_WAIT} before
	 * the list is taken to have ended. Screens are merged at their overlap ({@link Ordering#appendAfterOverlap}), so a
	 * group a later page repeats is kept twice.
	 */
	public List<OrderGroup> collectGroups(int target) {
		List<OrderGroup> seen = new ArrayList<>();
		Ordering.appendAfterOverlap(seen, readGroups(), Function.identity());
		for (int i = 0; i < MAX_GROUP_SCROLLS && seen.size() < target; i++) {
			if (scrollAndMerge(seen) == 0 && !somethingNewWithin(seen, NEXT_PAGE_WAIT)) {
				break;
			}
		}
		return seen.size() > target ? new ArrayList<>(seen.subList(0, target)) : seen;
	}

	/** Keeps scrolling until a scroll shows a group not read yet (true) or {@code within} has passed (false). */
	private boolean somethingNewWithin(List<OrderGroup> seen, Duration within) {
		long deadline = Waits.deadline(within);
		while (System.nanoTime() < deadline) {
			if (scrollAndMerge(seen) > 0) {
				return true;
			}
		}
		return false;
	}

	private int scrollAndMerge(List<OrderGroup> seen) {
		dragListForward(GROUP_LIST, GROUP_STEP);
		return Ordering.appendAfterOverlap(seen, readGroups(), Function.identity());
	}

	/** The groups on screen; read again while the list is hidden or a text is still blank (rows mid-bind). */
	private List<OrderGroup> readGroups() {
		return waitFor().withMessage("Orders list did not show readable order groups").until(d -> {
			if (all(GROUP_LIST).isEmpty()) {
				// The in-app rating sheet can pop up over the list (as on the listing pages).
				new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1));
				return null;
			}
			List<ListText> texts = new ArrayList<>();
			for (WebElement e : all(GROUP_TEXTS)) {
				texts.add(new ListText(DATE_ID.equals(e.getAttribute("resource-id")), e.getText()));
			}
			return groupsFrom(texts).orElse(null);
		});
	}

	/**
	 * The groups shown by {@code texts} (headers and order ids in screen order): each header followed by an order id
	 * makes a group keyed by the header and that first id. Ids before the first header (a group whose header is
	 * scrolled off) and a header with no id after it (its rows below the fold) make none. Empty when a text is blank:
	 * the rows are still binding, read again.
	 */
	public static Optional<List<OrderGroup>> groupsFrom(List<ListText> texts) {
		List<OrderGroup> groups = new ArrayList<>();
		String date = null;
		for (ListText t : texts) {
			String text = t.text() == null ? "" : t.text().trim();
			if (text.isEmpty()) {
				return Optional.empty();
			}
			if (t.isDate()) {
				date = text;
			} else if (date != null) {
				groups.add(new OrderGroup(date, text));
				date = null;
			}
		}
		return Optional.of(groups);
	}
}
