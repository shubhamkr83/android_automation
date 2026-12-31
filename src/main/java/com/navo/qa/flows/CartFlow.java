package com.navo.qa.flows;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.OptionalInt;

import com.navo.qa.core.AppControl;
import com.navo.qa.core.Bill;
import com.navo.qa.screens.CartScreen;
import com.navo.qa.screens.HomeScreen;
import com.navo.qa.screens.ProductScreen;
import com.navo.qa.screens.SearchScreen;
import com.navo.qa.seed.StagingApi;

/**
 * Cart set-up journeys. Adding writes to the test account's cart (allowed; items may stay there). Nothing here goes
 * past payment details: see {@code CartScreen} for the safe path.
 */
public final class CartFlow {

	private static final String FALLBACK_QUERY = "saree";
	/** Search results opened at most; each run adds products to the cart, so the first few fill up over time. */
	private static final int MAX_RESULTS_TRIED = 30;
	private static final int MAX_RESULT_SCROLLS = 15;

	private CartFlow() {
	}

	/**
	 * Opens a product that can be added to the cart (in stock, not already in it): the first Home feed product, else
	 * the first such "saree" search result (scrolling the results, up to {@value #MAX_RESULTS_TRIED} opened).
	 */
	public static ProductScreen openAddableProduct(HomeScreen home) {
		ProductScreen product = home.waitFeedLoaded().openFirstProduct();
		if (product.canAdd()) {
			return product;
		}
		product.back();
		home.waitLoaded();
		SearchScreen search = home.openSearch().search(FALLBACK_QUERY);
		if (!search.hasResults()) {
			throw new IllegalStateException("No results for '" + FALLBACK_QUERY + "' to find an addable product");
		}
		int opened = 0;
		int scrolls = 0;
		int index = 0; // position among the results on screen; reset after each scroll (cards overlap, so some repeat)
		while (opened < MAX_RESULTS_TRIED) {
			if (index >= search.visibleResultCount()) {
				if (scrolls == MAX_RESULT_SCROLLS) {
					break;
				}
				search.scrollResults();
				scrolls++;
				index = 0;
				continue;
			}
			product = search.openResult(index++);
			opened++;
			if (product.canAdd()) {
				return product;
			}
			product.back();
			search.waitLoaded().waitResults();
		}
		throw new IllegalStateException("No addable product (in stock, not in cart) in the Home feed or the first "
				+ opened + " '" + FALLBACK_QUERY + "' results (" + scrolls + " scrolls)");
	}

	private static final java.util.concurrent.atomic.AtomicBoolean TRIMMED = new java.util.concurrent.atomic.AtomicBoolean();

	/**
	 * Removes items from the test account's cart until it holds at most {@code test.cart.max.items} (default 3).
	 * Cart tests add products and never check out, so without this the shared account's cart grows every run,
	 * making bill reads (which scroll the whole list) slower and the milestone tiers start already unlocked.
	 */
	public static void trimCart() {
		if (!TRIMMED.compareAndSet(false, true)) {
			return; // once per run is enough, and each trim costs ~45 s on device
		}
		int max = com.navo.qa.config.Config.get().getInt("test.cart.max.items", 3);
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded().waitFeedLoaded();
		if (!home.hasCartPill(Duration.ofSeconds(10))) {
			return;
		}
		CartScreen cart = home.openCart();
		int before = cart.itemCount();
		for (int count = before; count > max; ) {
			cart.removeFirstItem();
			int was = count;
			count = cart.waitItemCountBelow(was);
		}
		if (before > max) {
			org.apache.logging.log4j.LogManager.getLogger(CartFlow.class).info("Trimmed the cart from {} to {} items",
					before, cart.itemCount());
		}
		cart.close();
	}

	/** Returns Home with the cart bar showing, adding a product first when the cart is empty. */
	public static HomeScreen homeWithCartItem() {
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded().waitFeedLoaded();
		if (home.hasCartPill(Duration.ofSeconds(10))) {
			return home;
		}
		ProductScreen product = openAddableProduct(home);
		int expected = product.cartCountBeforeAdd() + 1;
		// Waiting for the pill's count lets the add reach the server before the relaunch.
		if (!product.addToCart().cartItemsShown(expected).equals(OptionalInt.of(expected))) {
			throw new IllegalStateException("Product page cart pill did not reach " + expected + " items after Add");
		}
		// Relaunch rather than walking back through search: Home re-reads the server cart on load.
		AppControl.restart();
		home = LoginFlow.ensureLoggedIn().waitLoaded().waitFeedLoaded();
		if (!home.hasCartPill(Duration.ofSeconds(20))) {
			throw new IllegalStateException("Home shows no cart bar after adding a product");
		}
		return home;
	}

	/** Amount and validity of the SERVICE coupon seeded on staging when the test account has none. */
	static final int SEED_COUPON_RUPEES = 50;
	static final int SEED_COUPON_DAYS = 1;

	/**
	 * Returns the open cart whose coupon strip offers APPLY or shows APPLIED. When the account has no applicable coupon,
	 * grants it a small SERVICE coupon on staging ({@link StagingApi}; skips the test when seeding is not configured)
	 * and reopens the cart so the app re-reads its coupons.
	 */
	public static CartScreen cartWithCoupon() {
		CartScreen cart = homeWithCartItem().openCart();
		if (cart.couponStrip() != CartScreen.CouponStrip.NONE) {
			return cart;
		}
		StagingApi api = StagingApi.fromConfig();
		api.grantServiceCoupon(api.userId(LoginFlow.testPhone()), SEED_COUPON_RUPEES, SEED_COUPON_DAYS);
		AppControl.restart();
		cart = homeWithCartItem().openCart();
		if (cart.couponStrip() == CartScreen.CouponStrip.NONE) {
			throw new IllegalStateException("Cart offers no coupon even after seeding one on staging: is the APK built "
					+ "against staging (-PapiEnv=sapi)?");
		}
		return cart;
	}

	/**
	 * Returns the open cart holding at least {@code minItems} items (each row is a different product), adding addable
	 * products from Home until it does.
	 */
	public static CartScreen cartWithItems(int minItems) {
		HomeScreen home = homeWithCartItem();
		CartScreen cart = home.openCart();
		for (int added = 0; cart.itemCount() < minItems; added++) {
			if (added == minItems) {
				throw new IllegalStateException("Cart still below " + minItems + " items after adding " + added);
			}
			cart.close();
			home.waitLoaded().waitFeedLoaded();
			ProductScreen product = openAddableProduct(home);
			int expected = product.cartCountBeforeAdd() + 1;
			if (!product.addToCart().cartItemsShown(expected).equals(OptionalInt.of(expected))) {
				throw new IllegalStateException("Product page cart pill did not reach " + expected + " items after Add");
			}
			cart = product.openCart();
		}
		return cart;
	}

	private static final int MAX_RAISES = 15;

	/** Empties the test account's cart (nothing to do when Home shows no cart bar). */
	public static void emptyCart() {
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded().waitFeedLoaded();
		if (home.hasCartPill(Duration.ofSeconds(10)) && !home.openCart().removeAllItems().hasEmptyState()) {
			throw new IllegalStateException("Cart not empty after removing its items");
		}
		AppControl.restart();
	}

	/**
	 * Returns the open cart holding one product, its quantity raised until the bill's Total Price reaches {@code value}.
	 * Call with an empty cart. Fails when the product's highest quantity stays below {@code value}.
	 */
	public static CartScreen oneItemCartWorth(BigDecimal value) {
		CartScreen cart = homeWithCartItem().openCart();
		BigDecimal total = cart.bill().required(Bill.Role.ITEMS_TOTAL);
		for (int raised = 0; total.compareTo(value) < 0; raised++) {
			if (raised == MAX_RAISES || !cart.raiseAQuantityOneOption()) {
				throw new IllegalStateException("Cart stops at " + total + ", below " + value + ", after " + raised
						+ " quantity raises");
			}
			total = cart.billOnceItemsTotalChangedFrom(total).required(Bill.Role.ITEMS_TOTAL);
		}
		return cart;
	}
}
