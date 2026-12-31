package com.navo.qa.screens;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import org.openqa.selenium.By;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.WebElement;

import com.navo.qa.core.BaseScreen;

/**
 * Special Price Store row of the Home feed ({@code item_special_store_section}, {@code SpecialStoreSectionView}): price
 * tabs, up to ten deal cards of the selected tab and "See all". The row shows only when the backend sends a
 * {@code special_store} slot with deals. One deal per cart: a card's button reads "Add", or "Added" for the pick.
 */
public class SpecialStoreRail extends BaseScreen {

	private static final By FEED = HomeScreen.FEED;
	private static final By TITLE = id("tvSectionTitle");
	private static final By SEE_ALL = id("tvSectionSeeAll");
	private static final By TAB = id("flPriceTab");
	private static final By TAB_PRICE = id("tvTabPrice");
	private static final By CARDS = id("rvSectionCards");
	private static final By CARD = children("rvSectionCards");
	private static final By BUTTON = id("mbAddItem");
	private static final String ADDED = "Added";
	private static final int MAX_SCROLLS = 12;
	private static final Duration CART_UPDATE = Duration.ofSeconds(30);

	/**
	 * Drags the feed until the whole row (header to card buttons) sits above the bottom cart bar. False when the feed
	 * has no such row within {@value #MAX_SCROLLS} drags.
	 */
	public boolean bringIntoView() {
		int height = driver.manage().window().getSize().height;
		for (int i = 0; i <= MAX_SCROLLS; i++) {
			new SystemDialogs().dismissRatingIfShown(Duration.ofSeconds(1));
			if (isPresent(SEE_ALL) && isPresent(CARDS)) {
				Rectangle cards = visible(CARDS).getRect();
				if (cards.y + cards.height < height * 0.8) {
					return true;
				}
			}
			dragListForward(FEED, 0.3);
		}
		return false;
	}

	public String title() {
		return textOf(TITLE).trim();
	}

	/** Prices of the tabs, left to right. */
	public List<BigDecimal> tabPrices() {
		visible(TAB_PRICE);
		return all(TAB_PRICE).stream().map(e -> CartScreen.parseRupees(e.getText()).orElseThrow()).toList();
	}

	/** Taps the tab at {@code index} and waits until the cards on screen carry its price. */
	public SpecialStoreRail selectTab(int index) {
		BigDecimal price = tabPrices().get(index);
		all(TAB).get(index).click();
		waitFor().withMessage("Store row shows no cards for the " + price + " tab").until(d -> {
			List<DealCard> cards = readCards();
			return !cards.isEmpty() && cards.stream().allMatch(c -> c.price().compareTo(price) == 0);
		});
		return this;
	}

	/** Complete cards on screen, left to right. */
	public List<DealCard> cards() {
		return waitFor().withMessage("Store row shows no complete card").until(d -> {
			List<DealCard> cards = readCards();
			return cards.isEmpty() ? null : cards;
		});
	}

	private List<DealCard> readCards() {
		return all(CARD).stream().map(DealCard::read).flatMap(Optional::stream).toList();
	}

	public SpecialStoreScreen seeAll() {
		tap(SEE_ALL);
		return new SpecialStoreScreen().waitLoaded();
	}

	/** Taps the "Add" / "Added" button of the card named {@code name}. */
	public void tapButton(String name) {
		button(name).orElseThrow(() -> new IllegalStateException("No store card '" + name + "' on screen")).click();
	}

	/** Whether the card named {@code name} becomes the pick ("Added"), or stops being it, within the cart update time. */
	public boolean becomesPicked(String name, boolean picked) {
		try {
			waitFor(CART_UPDATE).until(d -> button(name).filter(b -> picked == ADDED.equals(b.getText())).isPresent());
			return true;
		} catch (org.openqa.selenium.TimeoutException e) {
			return false;
		}
	}

	private Optional<WebElement> button(String name) {
		return all(CARD).stream().filter(c -> DealCard.read(c).filter(d -> d.name().equals(name)).isPresent())
				.flatMap(c -> c.findElements(BUTTON).stream()).findFirst();
	}
}
