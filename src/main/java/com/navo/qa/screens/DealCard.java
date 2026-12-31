package com.navo.qa.screens;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;

import com.navo.qa.core.BaseScreen;

/**
 * One Special Price Store card as shown, on the Home / cart rail or the store page. {@code tag} is the blue "₹99
 * Store" label on the image; {@code offPercent} shows on the store page only.
 */
public record DealCard(String name, BigDecimal price, BigDecimal normalPrice, String tag, OptionalInt offPercent) {

	private static final By NAME = BaseScreen.idOf("mtProductName");
	private static final By PRICE = BaseScreen.idOf("mtPrice");
	private static final By NORMAL_PRICE = BaseScreen.idOf("mtOldPrice");
	private static final By OFF = BaseScreen.idOf("tvOffer");
	private static final By TEXT_VIEWS = By.className("android.widget.TextView");

	/** Reads {@code card}; empty while part of it is off screen or not bound yet. */
	static Optional<DealCard> read(WebElement card) {
		Optional<String> name = text(card, NAME);
		Optional<BigDecimal> price = text(card, PRICE).flatMap(CartScreen::parseRupees);
		Optional<BigDecimal> normal = text(card, NORMAL_PRICE).flatMap(CartScreen::parseRupees);
		Optional<String> tag = tag(card);
		if (name.isEmpty() || price.isEmpty() || normal.isEmpty() || tag.isEmpty()) {
			return Optional.empty();
		}
		OptionalInt off = text(card, OFF).map(t -> OptionalInt.of(Integer.parseInt(t.replaceAll("\\D", ""))))
				.orElse(OptionalInt.empty());
		return Optional.of(new DealCard(name.get().trim(), price.get(), normal.get(), tag.get().trim(), off));
	}

	/** The tag is added in code ({@code item_special_store_deal_tag}) and has no resource-id. */
	private static Optional<String> tag(WebElement card) {
		return card.findElements(TEXT_VIEWS).stream().filter(v -> {
			String id = v.getAttribute("resource-id");
			return id == null || id.isEmpty() || "null".equals(id);
		}).map(WebElement::getText).filter(t -> t.contains("₹")).findFirst();
	}

	private static Optional<String> text(WebElement card, By field) {
		List<WebElement> found = card.findElements(field);
		return found.isEmpty() ? Optional.empty() : Optional.of(found.get(0).getText());
	}
}
