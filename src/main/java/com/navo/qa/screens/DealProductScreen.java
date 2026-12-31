package com.navo.qa.screens;

import java.math.BigDecimal;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

/**
 * Deal product page ({@code SpecialProductFragment}): the normal product page's rows at the deal price, with its own
 * bottom bar.
 */
public class DealProductScreen extends BaseScreen {

	private static final By LIST = id("rvProduct");
	private static final By ADD = id("mbApply");
	private static final By BACK = id("ivBack");

	public DealProductScreen waitLoaded() {
		visible(LIST);
		return this;
	}

	public String name() {
		return new ProductScreen().title();
	}

	public BigDecimal pricePerPiece() {
		return new ProductScreen().pricePerPiece();
	}

	/** "Add" in the bottom bar: hidden once this product is the pick. */
	public boolean hasAdd() {
		return isShown(ADD, java.time.Duration.ofSeconds(10));
	}

	public SpecialStoreScreen backToStore() {
		tap(BACK);
		return new SpecialStoreScreen().waitLoaded();
	}
}
