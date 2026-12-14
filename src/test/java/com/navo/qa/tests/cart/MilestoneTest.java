package com.navo.qa.tests.cart;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.TreeSet;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.testng.annotations.Test;

import com.navo.qa.reporting.KnownBug;
import com.navo.qa.core.AppControl;
import com.navo.qa.core.Bill;
import com.navo.qa.core.BillMath;
import com.navo.qa.core.Milestones;
import com.navo.qa.core.Milestones.AppliedCoupon;
import com.navo.qa.core.Milestones.Tier;
import com.navo.qa.flows.CartFlow;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.BottomNav.Tab;
import com.navo.qa.screens.CartBar;
import com.navo.qa.screens.CartBar.SheetRow;
import com.navo.qa.screens.CartScreen;
import com.navo.qa.screens.CollectionsScreen;
import com.navo.qa.screens.HomeScreen;
import com.navo.qa.screens.ProductScreen;
import com.navo.qa.tests.BaseTest;

/**
 * Milestone coupons and the bottom cart bar. The cart value the milestones use is the cart's "Total Price" (the
 * "View Parcel" amount); tiers: {@link Milestones#TIERS}. Writes to the test account's cart (adds, quantity changes,
 * removals); never taps Place Order / Pay, an Offers sheet action or a saved-address control.
 */
public class MilestoneTest extends BaseTest {

	private static final Logger log = LogManager.getLogger(MilestoneTest.class);

	/** Build-up stops at the ₹600 tier (₹50,000): reachable within {@link #MAX_BUILD_STEPS} add / quantity steps. */
	private static final BigDecimal BUILD_TARGET = BigDecimal.valueOf(50_000);
	private static final int MAX_BUILD_STEPS = 12;
	/** Coupon tiers the build-up must have seen applied for the test to count. */
	private static final List<Integer> REQUIRED_COUPONS = List.of(250, 400);
	private static final String SEARCH_QUERY = "saree";

	@Test(groups = { "regression" }, description = "CART-12: milestone coupons apply, upgrade and drop as the cart value crosses each tier")
	public void milestoneCouponsApplyAndRemoveWithCartValue() {
		LoginFlow.ensureLoggedIn();
		CartScreen cart = CartFlow.homeWithCartItem().openCart();
		cart.removeAllItems();
		assertTrue(cart.hasEmptyState(), "Cart emptied");

		TreeSet<Integer> applied = new TreeSet<>();
		cart = addProductAndOpenCart();
		BigDecimal value = checkCoupon(cart.billWithSettledCoupon(), applied, "after adding the first product");
		for (int step = 2; step <= MAX_BUILD_STEPS && value.compareTo(BUILD_TARGET) < 0; step++) {
			if (step % 2 == 0 && cart.raiseAQuantityToMax()) {
				value = checkCoupon(cart.billAfterChange(value), applied, "step " + step + ": quantity raised");
			} else {
				cart = addProductAndOpenCart();
				value = checkCoupon(cart.billWithSettledCoupon(), applied, "step " + step + ": product added");
			}
		}
		assertTrue(applied.containsAll(REQUIRED_COUPONS), "Build-up reached tiers " + REQUIRED_COUPONS
				+ " within " + MAX_BUILD_STEPS + " steps; applied " + applied + ", cart value " + value);

		BigDecimal firstThreshold = BigDecimal.valueOf(Milestones.TIERS.stream().filter(Tier::isCoupon)
				.findFirst().orElseThrow().threshold());
		List<Integer> couponsSeen = new ArrayList<>();
		couponsSeen.add(Milestones.couponFor(value).map(Tier::discount).orElse(0));
		for (int removed = 1; value.compareTo(firstThreshold) >= 0; removed++) {
			if (cart.billItemCount() == 1) {
				cart.removeFirstItem();
				assertTrue(cart.hasEmptyState(), "Cart empty after removing its last item");
				value = BigDecimal.ZERO;
				couponsSeen.add(0);
				break;
			}
			cart.removeFirstItem();
			Bill bill = cart.billAfterChange(value);
			value = checkCoupon(bill, new TreeSet<>(), "removal " + removed);
			couponsSeen.add(Milestones.appliedCoupon(bill).map(c -> c.amount().intValueExact()).orElse(0));
		}
		assertEquals(Milestones.removalProblem(couponsSeen), Optional.empty(), "Coupons seen while removing items");
		assertTrue(value.compareTo(firstThreshold) < 0, "Removals took the cart below the first coupon tier");
	}

	@Test(groups = { "regression" }, description = "CART-13: the View Parcel amount equals the cart's Total Price on Home, search results and a collection listing; the product page pill shows the cart's item count")
	public void viewParcelAmountMatchesCartOnAllPages() {
		CartReading cart = readCart();

		List<PageBar> bars = readBars();
		for (PageBar bar : bars) {
			// App bug #11: some pages show the cart's discounted total instead of the MRP Total Price.
			KnownBug.check(11, "View Parcel shows the discounted total", cart.isDiscountedTotal(bar.amount()),
					() -> assertEquals(bar.amount().compareTo(cart.value()), 0,
							bar.page() + " View Parcel " + bar.amount() + " vs cart Total Price " + cart.value()));
		}
		assertEquals(cart.pdpItems(), OptionalInt.of(cart.items()),
				"Product page View Parcel item count vs cart items " + cart.items());
	}

	@Test(groups = { "regression" }, description = "CART-14: the milestone pill beside View Parcel shows the next tier and 'Shop for ₹X more' for the cart value, identically on each page; the Offers sheet lists the tiers")
	public void milestoneDetailsShownBesideViewParcel() {
		CartReading cart = readCart();
		String title = Milestones.pillTitle(cart.value());
		String subtitle = Milestones.pillSubtitle(cart.value());

		for (PageBar bar : readBars()) {
			assertTrue(bar.milestone().isPresent(), bar.page() + " shows the milestone pill");
			// App bug #12: the pill counts from the discounted total (the bar's own lower amount), not the MRP Total.
			boolean fromDiscounted = cart.isDiscountedTotal(bar.amount()) && bar.milestone().get()
					.equals(List.of(Milestones.pillTitle(bar.amount()), Milestones.pillSubtitle(bar.amount())));
			KnownBug.check(12, "milestone pill uses the discounted total", fromDiscounted,
					() -> assertEquals(bar.milestone().get(), List.of(title, subtitle),
							bar.page() + " milestone pill at cart value " + cart.value()));
		}

		AppControl.restart();
		LoginFlow.ensureLoggedIn().waitLoaded().waitFeedLoaded();
		List<SheetRow> rows = new CartBar().readOffersSheet();
		assertTrue(rows.size() >= 3, "Offers sheet lists the tiers: " + rows);
		for (int i = 0; i < rows.size(); i++) {
			Tier tier = Milestones.TIERS.get(i);
			SheetRow row = rows.get(i);
			if (Milestones.nextTier(cart.value()).map(next -> tier.threshold() >= next.threshold()).orElse(false)) {
				assertEquals(row, new SheetRow(tier.headline(), Milestones.shopForMore(tier, cart.value())),
						"Offers sheet row " + i + " at cart value " + cart.value());
			} else {
				assertTrue(row.title().startsWith(tier.gift() + " unlocked"),
						"Offers sheet row " + i + " reads unlocked " + tier.gift() + ": " + row);
			}
		}
	}

	// ---- Helpers ----

	/**
	 * Asserts the bill adds up and shows the milestone coupon of its Total Price (none below the first tier), records
	 * the applied discount and returns the Total Price.
	 */
	private BigDecimal checkCoupon(Bill bill, TreeSet<Integer> applied, String when) {
		BigDecimal value = bill.required(Bill.Role.ITEMS_TOTAL);
		assertEquals(BillMath.mismatch(bill), Optional.empty(), "Cart bill adds up " + when);
		// Only MILESTONE250 has been seen on device, so the coupon's amount is asserted, not its code.
		Optional<Integer> expected = Milestones.couponFor(value).map(Tier::discount);
		Optional<AppliedCoupon> shown = Milestones.appliedCoupon(bill);
		assertEquals(shown.map(c -> c.amount().intValueExact()), expected,
				"Milestone coupon amount " + when + " at Total Price " + value + ": " + bill);
		expected.ifPresent(applied::add);
		log.info("Cart " + when + ": Total Price " + value + ", coupon " + shown.map(AppliedCoupon::code).orElse("none"));
		return value;
	}

	/** Restarts on Home, adds an addable product from its page and opens the cart from that page. */
	private static CartScreen addProductAndOpenCart() {
		AppControl.restart();
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded().waitFeedLoaded();
		ProductScreen product = CartFlow.openAddableProduct(home);
		int expected = product.cartCountBeforeAdd() + 1;
		assertEquals(product.addToCart().cartItemsShown(expected), OptionalInt.of(expected),
				"Product page cart pill after Add");
		return product.openCart();
	}

	/**
	 * {@code discounted}: what the cart comes to after its discount lines (Total Price plus the bill's negative
	 * adjustments, all together or one at a time). App bugs #11/#12 show one of these instead of the Total Price.
	 */
	private record CartReading(BigDecimal value, int items, OptionalInt pdpItems, java.util.Set<BigDecimal> discounted) {
		boolean isDiscountedTotal(BigDecimal amount) {
			return amount.compareTo(value) < 0 && discounted.stream().anyMatch(d -> d.compareTo(amount) == 0);
		}
	}

	private static java.util.Set<BigDecimal> discountedTotals(Bill bill) {
		BigDecimal total = bill.required(Bill.Role.ITEMS_TOTAL);
		List<BigDecimal> cuts = bill.rowsOf(Bill.Role.ADJUSTMENT).stream().map(Bill.Row::amount)
				.filter(a -> a.signum() < 0).toList();
		java.util.Set<BigDecimal> out = new java.util.HashSet<>();
		if (!cuts.isEmpty()) {
			out.add(total.add(BillMath.sum(cuts)));
			cuts.forEach(c -> out.add(total.add(c)));
		}
		return out;
	}

	/** A non-empty cart's item count and Total Price, and the item count its first item's product page pill shows. */
	private static CartReading readCart() {
		LoginFlow.ensureLoggedIn();
		CartScreen cart = CartFlow.cartWithItems(1);
		int items = cart.itemCount();
		Bill bill = cart.bill();
		BigDecimal value = bill.required(Bill.Role.ITEMS_TOTAL);
		cart.toListTop(); // reading the bill left the list at its end; the first item's image is at the top
		ProductScreen product = cart.openFirstItemProduct();
		return new CartReading(value, items, product.cartItemsShown(items), discountedTotals(bill));
	}

	private record PageBar(String page, BigDecimal amount, Optional<List<String>> milestone) {
	}

	/** The cart bar on Home, "saree" search results and the first Collections tile's listing. */
	private List<PageBar> readBars() {
		List<PageBar> bars = new ArrayList<>();
		AppControl.restart();
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded().waitFeedLoaded();
		bars.add(readBar("Home"));

		home.openSearch().search(SEARCH_QUERY).waitResults();
		bars.add(readBar("Search results"));

		AppControl.restart();
		home = LoginFlow.ensureLoggedIn().waitLoaded().waitFeedLoaded();
		home.bottomNav().open(Tab.COLLECTION);
		CollectionsScreen collections = new CollectionsScreen().waitLoaded();
		assertTrue(collections.hasTiles(), "Collection tiles shown");
		collections.openFirstTile();
		bars.add(readBar("Collection listing"));
		return bars;
	}

	private PageBar readBar(String page) {
		CartBar bar = new CartBar();
		assertTrue(bar.isShown(Duration.ofSeconds(20)), page + " shows the View Parcel pill");
		BigDecimal amount = bar.parcelAmount();
		Optional<List<String>> milestone = bar.hasMilestonePill()
				? Optional.of(List.of(bar.milestoneTitle(), bar.milestoneSubtitle()))
				: Optional.empty();
		PageBar read = new PageBar(page, amount, milestone);
		log.info("Cart bar: " + read);
		return read;
	}
}
