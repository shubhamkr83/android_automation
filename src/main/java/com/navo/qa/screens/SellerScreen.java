package com.navo.qa.screens;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

/**
 * Seller profile ({@code SellerNewProfileFragment}, {@code seller_new_profile_fragment}).
 *
 * <p><b>Entry.</b> On the source build the only navigations to {@code sellerProfileFragment} are a Home banner whose
 * click type is {@code SELLER_PAGE} (data dependent), the saved-sellers and search-seller lists (not reachable from
 * the UI), and the agent web view's JS bridge. The product page has no seller row and {@code DeepLinkParser} maps
 * {@code /seller} to nothing. {@link #open()} therefore fails until a reliable entry is identified on the device.
 *
 * <p>Safety: never taps share, WhatsApp or call; the order path stops at the cart ({@link CartScreen}).
 */
public class SellerScreen extends BaseScreen {

	/** Tabs of the profile; each is a {@code MaterialTextView} that switches the content below it. */
	public enum Tab {
		VIDEOS("mtSellerVideos"), CATALOG("mtSellerCatalog"), ABOUT("mtSellerAbout");

		final By label;

		Tab(String id) {
			this.label = id(id);
		}
	}

	static final By LANDMARK = id("mtSellerCatalog");
	/** Save / follow prompt and its title; the title's text reflects the saved state. */
	private static final By SAVE_PROMPT = id("tvsavePrompt");
	private static final By SAVE_TITLE = id("mbSaveTitle");
	/** Place order of the seller's selection, or the header cart icon: both lead to the cart. */
	private static final By PLACE_ORDER = id("mbPlaceOrder");
	private static final By CART_ICON = id("ivcartIcon");

	/** Opens a seller profile. No reliable entry point exists on this build (see the class comment). */
	public static SellerScreen open() {
		throw new IllegalStateException("no seller entry point on this build: sellerProfileFragment is reached only "
				+ "from a SELLER_PAGE Home banner (data dependent), unreachable saved/search-seller lists or the agent "
				+ "web view; no product-page seller row and no /seller deep link");
	}

	public SellerScreen waitLoaded() {
		visible(LANDMARK);
		return this;
	}

	/** Taps a tab and returns its label text once it is displayed. */
	public String openTab(Tab tab) {
		tap(tab.label);
		return textOf(tab.label).trim();
	}

	/** Text of the save / follow control (e.g. "Save" vs "Saved"), from the title or else the prompt. */
	public String saveState() {
		return isPresent(SAVE_TITLE) ? textOf(SAVE_TITLE).trim() : textOf(SAVE_PROMPT).trim();
	}

	/** Taps save / follow and waits until its text differs from {@code before}; returns the new text. */
	public String toggleSave(String before) {
		tap(isPresent(SAVE_TITLE) ? SAVE_TITLE : SAVE_PROMPT);
		return waitFor().withMessage("Save state did not change from '" + before + "'").until(d -> {
			String now = saveState();
			return now.equals(before) ? null : now;
		});
	}

	/** Opens the cart from place order (or the cart icon when no selection bar shows), through the entry dialogs. */
	public CartScreen openCart() {
		By entry = isPresent(PLACE_ORDER) ? PLACE_ORDER : CART_ICON;
		return CartScreen.enter(() -> tap(entry));
	}
}
