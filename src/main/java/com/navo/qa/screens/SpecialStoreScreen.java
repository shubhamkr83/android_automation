package com.navo.qa.screens;

import java.util.List;
import java.util.Optional;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;

import com.navo.qa.core.BaseScreen;

/**
 * Special Price Store page ({@code SpecialStoreFragment}), opened by "See all" on the Home row: a two-column grid of
 * deals. Its scrolling text strip never lets the UI go idle (fine here: the idle wait is off).
 */
public class SpecialStoreScreen extends BaseScreen {

	private static final By LIST = id("rvStore");
	private static final By TITLE = id("tvTitle");
	private static final By BACK = id("ivBack");
	private static final By CARD = descendant("rvStore", "clItem");
	private static final By CARD_IMAGE = id("ivItem");

	public SpecialStoreScreen waitLoaded() {
		visible(LIST);
		visible(CARD);
		return this;
	}

	public String title() {
		return textOf(TITLE).trim();
	}

	/** Complete cards on screen, in reading order. */
	public List<DealCard> cards() {
		return waitFor().withMessage("Store page shows no complete card").until(d -> {
			List<DealCard> cards = all(CARD).stream().map(DealCard::read).flatMap(Optional::stream).toList();
			return cards.isEmpty() ? null : cards;
		});
	}

	public void scrollDown() {
		dragListForward(LIST, 0.6);
	}

	/** Opens the deal product page of the card named {@code name} by its image. */
	public DealProductScreen open(String name) {
		WebElement card = all(CARD).stream()
				.filter(c -> DealCard.read(c).filter(d -> d.name().equals(name)).isPresent()).findFirst()
				.orElseThrow(() -> new IllegalStateException("No store card '" + name + "' on screen"));
		card.findElement(CARD_IMAGE).click();
		return new DealProductScreen().waitLoaded();
	}

	/** Back arrow to where the store was opened from. */
	public void close() {
		tap(BACK);
		waitGone(LIST);
	}
}
