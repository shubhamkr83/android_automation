package com.navo.qa.flows;

import java.time.Duration;
import java.util.OptionalInt;

import com.navo.qa.core.AppControl;
import com.navo.qa.screens.HomeScreen;
import com.navo.qa.screens.ProductScreen;
import com.navo.qa.screens.SearchScreen;

/**
 * Cart set-up journeys. Adding writes to the test account's cart (allowed; items may stay there). Nothing here goes
 * past payment details: see {@code CartScreen} for the safe path.
 */
public final class CartFlow {

	private static final String FALLBACK_QUERY = "saree";
	private static final int MAX_RESULTS_TRIED = 6;

	private CartFlow() {
	}

	/**
	 * Opens a product that can be added to the cart (in stock, not already in it): the first Home feed product, else
	 * the first such "saree" search result.
	 */
	public static ProductScreen openAddableProduct(HomeScreen home) {
		ProductScreen product = home.openFirstProduct();
		if (product.canAdd()) {
			return product;
		}
		product.back();
		home.waitLoaded();
		SearchScreen search = home.openSearch().search(FALLBACK_QUERY);
		if (!search.hasResults()) {
			throw new IllegalStateException("No results for '" + FALLBACK_QUERY + "' to find an addable product");
		}
		int tries = Math.min(MAX_RESULTS_TRIED, search.visibleResultCount());
		for (int i = 0; i < tries; i++) {
			product = search.openResult(i);
			if (product.canAdd()) {
				return product;
			}
			product.back();
			search.waitLoaded();
		}
		throw new IllegalStateException("No addable product (in stock, not in cart) in the Home feed or the first "
				+ tries + " '" + FALLBACK_QUERY + "' results");
	}

	/** Returns Home with the cart bar showing, adding a product first when the cart is empty. */
	public static HomeScreen homeWithCartItem() {
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded();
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
		home = LoginFlow.ensureLoggedIn().waitLoaded();
		if (!home.hasCartPill(Duration.ofSeconds(20))) {
			throw new IllegalStateException("Home shows no cart bar after adding a product");
		}
		return home;
	}
}
