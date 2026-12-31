package com.navo.qa.tests.specialstore;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.OptionalInt;

import org.testng.SkipException;
import org.testng.annotations.Test;

import com.navo.qa.core.AppControl;
import com.navo.qa.core.Bill;
import com.navo.qa.core.DealPricing;
import com.navo.qa.flows.CartFlow;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.CartScreen;
import com.navo.qa.screens.CartScreen.DealLine;
import com.navo.qa.screens.DealCard;
import com.navo.qa.screens.DealProductScreen;
import com.navo.qa.screens.DealSheet;
import com.navo.qa.screens.HomeScreen;
import com.navo.qa.screens.SpecialStoreRail;
import com.navo.qa.screens.SpecialStoreScreen;
import com.navo.qa.tests.BaseTest;

/**
 * Special Price Store (app 4.1.6): one product at a special price once the cart's regular value reaches the threshold
 * (Remote Config {@code special_store_threshold}, default ₹10,000). STORE-03..05 empty and refill the test account's
 * cart and leave no deal in it; nothing here opens payment.
 */
public class SpecialStoreTest extends BaseTest {

	/** Relaunches (Home re-reads the server cart) and brings the store row into view; skips when Home has none. */
	private static SpecialStoreRail homeRail() {
		AppControl.restart();
		LoginFlow.ensureLoggedIn().waitLoaded().waitFeedLoaded();
		SpecialStoreRail rail = new SpecialStoreRail();
		if (!rail.bringIntoView()) {
			throw new SkipException("Home feed has no Special Price Store row (backend slot 'special_store')");
		}
		return rail;
	}

	private static void assertDealPrice(DealCard card) {
		assertTrue(card.normalPrice().compareTo(card.price()) > 0, "Deal price below the normal price: " + card);
		assertEquals(CartScreen.parseRupees(card.tag()).orElseThrow().compareTo(card.price()), 0,
				"Tag names the deal price: " + card);
	}

	@Test(groups = { "regression" }, description = "STORE-01: each price tab on Home shows deals at that price; See all opens the store with correct prices and discounts")
	public void tabsAndStorePageShowDealPrices() {
		SpecialStoreRail rail = homeRail();
		String title = rail.title();
		List<BigDecimal> tabs = rail.tabPrices();
		for (int i = tabs.size() - 1; i >= 0; i--) {
			for (DealCard card : rail.selectTab(i).cards()) {
				assertEquals(card.price().compareTo(tabs.get(i)), 0, "Card price on the " + tabs.get(i) + " tab: " + card);
				assertDealPrice(card);
			}
		}

		SpecialStoreScreen store = rail.seeAll();
		assertEquals(store.title(), title, "Store page title is the Home row's");
		for (int page = 0; page < 2; page++) {
			for (DealCard card : store.cards()) {
				assertDealPrice(card);
				assertEquals(card.offPercent(), OptionalInt.of(DealPricing.offPercent(card.normalPrice(), card.price())),
						"Discount shown: " + card);
			}
			store.scrollDown();
		}
		store.close();
		assertTrue(new HomeScreen().isLoaded(java.time.Duration.ofSeconds(20)), "Back from the store shows Home");
	}

	@Test(groups = { "regression" }, description = "STORE-02: a store card opens its product page at the deal price")
	public void cardOpensProductAtDealPrice() {
		SpecialStoreScreen store = homeRail().seeAll();
		DealCard card = store.cards().get(0);
		DealProductScreen product = store.open(card.name());
		assertEquals(product.name(), card.name(), "Product page name");
		assertEquals(product.pricePerPiece().compareTo(card.price()), 0,
				"Product page price " + product.pricePerPiece() + " vs card " + card);
		assertTrue(product.hasAdd(), "Product page offers Add");
		product.backToStore();
	}

	@Test(groups = { "regression" }, description = "STORE-03: below the threshold Add opens the locked sheet with the right cart value and amount to go, and adds nothing")
	public void lockedBelowThreshold() {
		CartFlow.emptyCart();
		assertLocked(BigDecimal.ZERO);

		CartScreen cart = CartFlow.homeWithCartItem().openCart();
		BigDecimal value = cart.bill().required(Bill.Role.ITEMS_TOTAL);
		assertLocked(value);
		assertEquals(new HomeScreen().openCart().dealLines(), List.of(), "Locked store added no deal to the cart");
	}

	/** Taps Add on the first card, checks the locked sheet against {@code cartValue}, closes it; returns the threshold. */
	private static BigDecimal assertLocked(BigDecimal cartValue) {
		SpecialStoreRail rail = homeRail();
		DealCard card = rail.cards().get(0);
		rail.tapButton(card.name());
		DealSheet sheet = new DealSheet();
		DealSheet.Locked locked = sheet.readLocked();
		sheet.continueShopping();
		assertEquals(locked.cartValue().compareTo(cartValue), 0, "Sheet's cart value vs cart " + cartValue + ": " + locked);
		assertEquals(locked.remaining().compareTo(DealPricing.remaining(locked.threshold(), cartValue)), 0,
				"Amount to go: " + locked);
		assertEquals(locked.product(), card.name(), "Sheet names the tapped product");
		assertEquals(locked.price().compareTo(card.price()), 0, "Sheet price: " + locked);
		assertTrue(rail.becomesPicked(card.name(), false), "Card still offers Add");
		return locked.threshold();
	}

	/** Two cards of the row whose names tell them apart. */
	private static List<DealCard> twoCards(SpecialStoreRail rail) {
		List<DealCard> cards = rail.cards();
		DealCard first = cards.get(0);
		return List.of(first, cards.stream().filter(c -> !c.name().equals(first.name())).findFirst()
				.orElseThrow(() -> new SkipException("Store row shows one product only: " + cards)));
	}

	/** Fills an emptied cart up to the store's threshold and returns the row, unlocked. */
	private static SpecialStoreRail unlockedRail() {
		CartFlow.emptyCart();
		BigDecimal threshold = assertLocked(BigDecimal.ZERO);
		CartFlow.oneItemCartWorth(threshold);
		return homeRail();
	}

	private static void assertOnlyDealInCart(CartScreen cart, DealCard card) {
		List<DealLine> deals = cart.dealLines();
		assertEquals(deals.size(), 1, "One special-price line in the cart: " + deals);
		DealLine deal = deals.get(0);
		assertEquals(deal.item().name(), card.name(), "Special-price line's product");
		assertEquals(deal.item().pricePerPiece().compareTo(card.price()), 0, "Charged the deal price: " + deal);
		assertEquals(deal.item().quantity(), 1, "One set only: " + deal);
		assertEquals(CartScreen.parseRupees(deal.badge()).orElseThrow().compareTo(card.price()), 0, "Badge: " + deal);
		assertEquals(deal.item().lineAmount().compareTo(card.price().multiply(
				BigDecimal.valueOf(deal.item().piecesPerSet()))), 0, "Line amount = deal price x pieces: " + deal);
	}

	@Test(groups = { "regression" }, description = "STORE-04: past the threshold one deal can be added; a second asks to keep or replace; the cart charges the deal price; the deal can be removed")
	public void pickKeepReplaceAndRemoveDeal() {
		SpecialStoreRail rail = unlockedRail();
		List<DealCard> cards = twoCards(rail);
		DealCard first = cards.get(0);
		DealCard second = cards.get(1);

		rail.tapButton(first.name());
		assertTrue(rail.becomesPicked(first.name(), true), "Deal added: " + first);

		DealSheet sheet = new DealSheet();
		rail.tapButton(second.name());
		assertEquals(sheet.swapPrices(), List.of(first.price(), second.price()), "Only-one sheet's prices");
		sheet.keep();
		assertTrue(rail.becomesPicked(first.name(), true), "Keep leaves the first deal picked");

		rail.tapButton(second.name());
		sheet.replace();
		assertTrue(rail.becomesPicked(second.name(), true), "Replace picks the second deal");
		assertTrue(rail.becomesPicked(first.name(), false), "Replace drops the first deal");

		assertOnlyDealInCart(new HomeScreen().openCart(), second);

		rail = homeRail();
		rail.tapButton(second.name());
		assertTrue(rail.becomesPicked(second.name(), false), "Tapping Added removes the deal");
		assertEquals(new HomeScreen().openCart().dealLines(), List.of(), "No special-price line left in the cart");
	}

	@Test(groups = { "regression" }, description = "STORE-05: when the regular items go, the special-price product leaves the cart too")
	public void dealLeavesCartBelowThreshold() {
		SpecialStoreRail rail = unlockedRail();
		DealCard card = rail.cards().get(0);
		rail.tapButton(card.name());
		assertTrue(rail.becomesPicked(card.name(), true), "Deal added: " + card);
		CartScreen cart = new HomeScreen().openCart();
		assertOnlyDealInCart(cart, card);

		cart.removeFirstRegularItem();
		boolean empty = cart.hasEmptyState();
		if (!empty) {
			cart.removeAllItems(); // never leave a deal behind in the shared cart
		}
		assertTrue(empty, "Special-price product left the cart with the last regular item");
		assertFalse(new HomeScreen().hasCartPill(java.time.Duration.ofSeconds(1)), "No cart bar over an empty cart");
	}
}
