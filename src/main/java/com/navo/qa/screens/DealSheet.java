package com.navo.qa.screens;

import java.math.BigDecimal;
import java.util.List;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

/**
 * Sheet a store card's "Add" opens when the deal cannot be taken ({@code dialog_special_store_sheet},
 * {@code SpecialStoreActions}): locked (cart below the threshold) or "only 1 item" (another deal is picked).
 */
public class DealSheet extends BaseScreen {

	private static final By TITLE = id("tvSheetTitle");
	private static final By CART_AMOUNT = id("tvCartAmount");
	private static final By THRESHOLD = id("tvThreshold");
	private static final By PRIMARY = id("tvPrimary");
	private static final By SECONDARY = id("tvSecondary");
	private static final By SWAP_PRICE = id("tvSwapDeal");
	private static final By ROW_NAME = id("tvName");
	private static final By ROW_PRICE = id("tvPrice");

	/** The locked sheet's figures: rupees to go (title), cart value, threshold, and the tapped product. */
	public record Locked(BigDecimal remaining, BigDecimal cartValue, BigDecimal threshold, String product,
			BigDecimal price) {
	}

	/** Reads the locked sheet; fails when the sheet shown is not the locked one. */
	public Locked readLocked() {
		return new Locked(rupees(TITLE), rupees(CART_AMOUNT), rupees(THRESHOLD), textOf(ROW_NAME).trim(),
				rupees(ROW_PRICE));
	}

	/** "Continue shopping" on the locked sheet: only closes it. */
	public void continueShopping() {
		tap(PRIMARY);
		waitGone(TITLE);
	}

	/** Per-piece prices on the "only 1 item" sheet: the current pick, then the tapped product. */
	public List<BigDecimal> swapPrices() {
		visible(SECONDARY);
		visible(SWAP_PRICE);
		return all(SWAP_PRICE).stream().map(e -> CartScreen.parseRupees(e.getText()).orElseThrow()).toList();
	}

	public void keep() {
		tap(SECONDARY);
		waitGone(TITLE);
	}

	/** "Replace" on the "only 1 item" sheet (visible only there together with "Keep"): swaps the picked deal. */
	public void replace() {
		visible(SECONDARY);
		tap(PRIMARY);
		waitGone(TITLE);
	}

	private BigDecimal rupees(By field) {
		String text = textOf(field);
		return CartScreen.parseRupees(text)
				.orElseThrow(() -> new IllegalStateException("No amount in the deal sheet's '" + text + "'"));
	}
}
