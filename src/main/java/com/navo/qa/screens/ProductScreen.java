package com.navo.qa.screens;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;

import org.openqa.selenium.By;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;

import com.navo.qa.config.Config;
import com.navo.qa.core.BaseScreen;
import com.navo.qa.core.BillMath;

/**
 * Product page ({@code ProductDescriptionPage}, {@code product_discription_page}). Bottom bar: "Add"
 * ({@code mbApply}), the cart pill ({@code clCart}, holding the place-order icon {@code mbPlaceOrder}, the cart's
 * thumbnails and {@code mtShortlistNumber} "0N items") and its badge {@code tvParcelCount}, or "Out of stock".
 *
 * <p>Add writes to the cart (first add: a buy-intent record). After an add, "Add" is hidden and the pill fills the
 * row. The cart pill opens the cart through {@link CartScreen#enter(Runnable)} (pre-enquiry, ad video, KYC gate).
 */
public class ProductScreen extends BaseScreen {

	/** Share button background: only this layout has it, and the app never hides it. */
	static final By LANDMARK = id("ivShareBg");
	/** "Add" ({@code mbApply}) is hidden when the product is already in the cart and disabled when out of stock. */
	private static final By ADD = id("mbApply");
	private static final By PLACE_ORDER = id("mbPlaceOrder");
	private static final By OUT_OF_STOCK = id("mbOutOfStock");
	private static final By CART_PILL = id("clCart");
	/** Cart badge: number of products in the cart; shown beside a visible "Add" only. */
	private static final By CART_BADGE = id("tvParcelCount");
	/** "0N items" inside the pill once the product is in the cart. */
	private static final By CART_ITEMS_TEXT = id("mtShortlistNumber");
	/** Shimmer stopped by the cart response (handleCartWithItems / handleEmptyCart): the bottom bar is settled. */
	private static final By SHIMMER = id("profileShimmerLayout");

	public ProductScreen waitLoaded() {
		visible(LANDMARK);
		return this;
	}

	public boolean isLoaded(Duration within) {
		return isShown(LANDMARK, within);
	}

	/** True when the bottom bar shows one of its states: Add, the cart's place-order icon, or Out of stock. */
	public boolean hasBuyBar() {
		return waitForAny(Duration.ofSeconds(10), ADD, PLACE_ORDER, OUT_OF_STOCK).isPresent();
	}

	/** True when the product can be added: in stock and not already in the cart (waits for the cart response). */
	public boolean canAdd() {
		isGoneWithin(SHIMMER, Duration.ofSeconds(20));
		if (!hasBuyBar() || isShown(OUT_OF_STOCK, Duration.ofSeconds(1))) {
			return false;
		}
		return all(ADD).stream().anyMatch(e -> e.isDisplayed() && e.isEnabled());
	}

	/** Products in the cart per the badge; 0 when the badge is hidden (empty cart). Read before {@link #addToCart()}. */
	public int cartCountBeforeAdd() {
		return all(CART_BADGE).stream().filter(WebElement::isDisplayed).findFirst()
				.map(e -> parseCount(e.getText()).orElse(0)).orElse(0);
	}

	/** Taps "Add" (writes to the cart). */
	public ProductScreen addToCart() {
		tap(ADD);
		return this;
	}

	public boolean hasCartPill() {
		return isShown(CART_PILL, Duration.ofSeconds(15));
	}

	/**
	 * Whether the cart pill shows within {@code within}. With an empty cart {@code handleEmptyCart} keeps it GONE
	 * (ProductDescriptionPage.kt:1464-1486) until the first Add reveals it; call after {@link #canAdd()}, which waits
	 * for that cart response.
	 */
	public boolean isCartPillShown(Duration within) {
		return isShown(CART_PILL, within);
	}

	/**
	 * Waits up to 20 s for "Add" to be gone and the pill to read {@code expected} items, then returns the count the
	 * pill shows (empty when it shows none).
	 */
	public OptionalInt cartItemsShown(int expected) {
		try {
			waitFor(Duration.ofSeconds(20)).until(d -> all(ADD).stream().noneMatch(WebElement::isDisplayed)
					&& pillCount().equals(OptionalInt.of(expected)));
		} catch (TimeoutException e) {
			// Not there in time: the caller asserts on the value returned below.
		}
		return pillCount();
	}

	private OptionalInt pillCount() {
		return all(CART_ITEMS_TEXT).stream().filter(WebElement::isDisplayed).findFirst()
				.map(e -> parseCount(e.getText())).orElse(OptionalInt.empty());
	}

	/** Opens the cart from the pill. The app does nothing when the cart is empty. */
	public CartScreen openCart() {
		return CartScreen.enter(() -> tap(CART_PILL));
	}

	/**
	 * Whether the place-order icon {@code mbPlaceOrder} shows. It sits inside the pill, so it is hidden with it while
	 * the cart is empty; beside a visible "Add" the pill shrinks to this icon ({@code syncCartWidth}).
	 */
	public boolean isPlaceOrderIconShown(Duration within) {
		return isShown(PLACE_ORDER, within);
	}

	/** Opens the cart from the place-order icon, which has its own click listener beside the pill's. */
	public CartScreen openCartFromPlaceOrderIcon() {
		return CartScreen.enter(() -> tap(PLACE_ORDER));
	}

	// ---- Images and similar products (PDP-03, PDP-04) ----

	/**
	 * Carousel image ({@code product_image_item} inside {@code rvBanner}); a tap on the row opens
	 * {@code ProductImageFullViewPage}. A video row's centre play badge plays instead, so images come first in practice.
	 */
	private static final By CAROUSEL_IMAGE = descendant("rvBanner", "ivProductImage");
	/** Close cross of the full-screen viewer ({@code product_full_view_page}); only that layout has it. */
	private static final By FULL_VIEW = id("ivBackSign");
	/** Product name in the description block ({@code product_description_page}). */
	private static final By TITLE = descendant("llProductDetails", "tvTitle");
	/**
	 * Image of a similar-product card ({@code new_catalog_item_view}) listed under the product; a tap navigates the
	 * product page to that product ({@code similarProductItemClicked}).
	 */
	private static final By SIMILAR_CARD_IMAGE = descendant("rvCatalog", "ivItem");
	/** "View similar": shown only for an out-of-stock product; opens {@code ViewSimilarBottomSheetFragment}. */
	private static final By VIEW_SIMILAR = id("mbViewSimilar");
	/**
	 * Item of the similar sheet ({@code similar_bottomsheet_item}). Its image only navigates from the cart and its
	 * "Add" writes to the cart, so the sheet is only checked for items and closed.
	 */
	private static final By SIMILAR_SHEET_ITEM = descendant("rvCatalog", "mbAddItem");
	private static final By SIMILAR_SHEET_CLOSE = id("ivClose");
	private static final int MAX_SIMILAR_SCROLLS = 10;

	/** Taps the first carousel image and waits for the full-screen viewer. */
	public ProductScreen openImageFullScreen() {
		tap(CAROUSEL_IMAGE);
		visible(FULL_VIEW);
		return this;
	}

	public boolean isFullScreenImageShown(Duration within) {
		return isShown(FULL_VIEW, within);
	}

	/** Leaves the full-screen viewer with Back and waits for the product page. */
	public ProductScreen closeFullScreen() {
		back();
		waitGone(FULL_VIEW);
		return waitLoaded();
	}

	/**
	 * "Out of Stock" tag under the images. An out-of-stock product's page shows it where the description block goes:
	 * the page then has no title, price or "Product Details" (seen on device, 4.1.4 debug).
	 */
	private static final By OUT_OF_STOCK_TAG = id("ivOutOfStock");

	/** True when the page shows the "Out of Stock" tag in place of its description block; false once the title shows. */
	public boolean isOutOfStock() {
		return waitForAny(Duration.ofSeconds(20), TITLE, OUT_OF_STOCK_TAG)
				.orElseThrow(() -> new IllegalStateException("Product page shows neither its title nor Out of Stock"))
				.equals(OUT_OF_STOCK_TAG);
	}

	/** The product's name as shown in the description block. */
	public String title() {
		return waitFor().until(d -> {
			String t = textOf(TITLE).trim();
			return t.isEmpty() ? null : t;
		});
	}

	/** Price per piece of the deal line ("₹130" beside "/ Piece"). */
	private static final By PRICE_PER_PIECE = descendant("llPriceDeal", "tvPrice");
	/** "SET SIZE" of the set ledger, "10 Pcs". */
	private static final By SET_PIECES = descendant("llSetLedger", "tvSetText");

	/** Price per piece as shown ("₹130"). */
	public BigDecimal pricePerPiece() {
		scrollToId("llPriceDeal"); // below the fold when the image carousel is tall
		return BillMath.signedAmount(textOf(PRICE_PER_PIECE));
	}

	/** Pieces per set as shown ("10 Pcs"). */
	public int piecesPerSet() {
		scrollToId("llSetLedger");
		String text = textOf(SET_PIECES);
		String digits = text.replaceAll("[^0-9]", "");
		if (digits.isEmpty()) {
			throw new IllegalStateException("No number in the set size: '" + text + "'");
		}
		return Integer.parseInt(digits);
	}

	/** "Product Details" heading, above its rows ({@code tvSpecLabel} / {@code tvSpecValue}: Fabric / Georgette). */
	private static final By SPEC_HEADER = id("tvProductDetails");
	private static final By SPEC_LABEL = id("tvSpecLabel");
	private static final By SPEC_VALUE = id("tvSpecValue");
	/** "Products you may like" heading, right after the spec rows and the trust row. */
	private static final By SIMILAR_HEADING = id("tvSimilar");
	private static final int MAX_SPEC_SCROLLS = 4;

	/**
	 * The "Product Details" rows, label to value in page order ({@code Neckline -> V-neck}), read while scrolling
	 * down to "Products you may like". Fails if the page has no "Product Details".
	 */
	public Map<String, String> specs() {
		Map<String, String> specs = new LinkedHashMap<>();
		if (!isPresentWithin(SPEC_HEADER, Duration.ofSeconds(1))) {
			scrollToId("tvProductDetails");
		}
		for (int i = 0; i <= MAX_SPEC_SCROLLS; i++) {
			List<WebElement> labels = all(SPEC_LABEL);
			List<WebElement> values = all(SPEC_VALUE);
			for (int k = 0; k < Math.min(labels.size(), values.size()); k++) {
				specs.putIfAbsent(labels.get(k).getText(), values.get(k).getText());
			}
			if (isPresent(SIMILAR_HEADING)) {
				break;
			}
			swipe(Direction.UP);
		}
		return specs;
	}
	/** True when the out-of-stock "View similar" button shows. */
	public boolean hasViewSimilar() {
		return isShown(VIEW_SIMILAR, Duration.ofSeconds(3));
	}

	/** Opens the "View similar" sheet, returns whether it lists an item, and closes it without adding anything. */
	public boolean similarSheetListsItems() {
		tap(VIEW_SIMILAR);
		boolean listed = isShown(SIMILAR_SHEET_ITEM, Duration.ofSeconds(20));
		tap(SIMILAR_SHEET_CLOSE);
		waitGone(SIMILAR_SHEET_CLOSE);
		return listed;
	}

	/**
	 * Scrolls down the product page to the first similar-product card sitting well inside the screen, taps it and
	 * waits until the page shows a product named differently from {@code currentTitle}; returns the new name.
	 */
	public String openSimilarProduct(String currentTitle) {
		Dimension screen = driver.manage().window().getSize();
		for (int i = 0; i <= MAX_SIMILAR_SCROLLS; i++) {
			for (WebElement card : all(SIMILAR_CARD_IMAGE)) {
				Rectangle r = card.getRect();
				int centerY = r.y + r.height / 2;
				if (card.isDisplayed() && centerY > screen.height * 0.2 && centerY < screen.height * 0.7
						&& r.equals(card.getRect())) {
					card.click();
					waitLoaded();
					return waitFor(Duration.ofSeconds(30))
							.withMessage("Product page still shows '" + currentTitle + "' after tapping a similar product")
							.until(d -> {
								String t = all(TITLE).stream().filter(WebElement::isDisplayed).map(WebElement::getText)
										.map(String::trim).findFirst().orElse("");
								return !t.isEmpty() && !t.equals(currentTitle) ? t : null;
							});
				}
			}
			swipe(Direction.UP);
		}
		throw new IllegalStateException("No similar product on the product page after " + MAX_SIMILAR_SCROLLS
				+ " scrolls");
	}

	// ---- Share (PDP-05). Never taps an app in the chooser. ----

	/**
	 * Share icon: downloads the first product image, then starts {@code Intent.createChooser} ("Share via",
	 * {@code ProductDescriptionPage.kt:394-414} and {@code :269-276}).
	 */
	private static final By SHARE = id("ivShare");
	/**
	 * Packages that host Android's share chooser: {@code android} (ChooserActivity up to Android 13),
	 * {@code com.android.intentresolver} / {@code com.google.android.intentresolver} (Android 14+) and Samsung's
	 * {@code com.samsung.android.app.sharelive}.
	 */
	public static final Set<String> SHARE_CHOOSER_PACKAGES = Set.of("android", "com.android.intentresolver",
			"com.google.android.intentresolver", "com.samsung.android.app.sharelive");
	/** The image is downloaded before the chooser opens. */
	private static final Duration SHARE_TIMEOUT = Duration.ofSeconds(30);

	/**
	 * Taps share and waits until another package is in the foreground; returns that package (the chooser's, or
	 * whatever else took over, for the caller to check). Fails if the app stays in front.
	 */
	public String openShareChooser() {
		String app = Config.get().appPackage();
		tap(SHARE);
		return waitFor(SHARE_TIMEOUT).withMessage("Share chooser did not open over the product page").until(d -> {
			String pkg = driver.getCurrentPackage();
			return app.equals(pkg) ? null : pkg;
		});
	}

	/**
	 * Dismisses the share chooser with Back (a second Back only if the first left the chooser up, e.g. an expanded
	 * sheet) and waits for the product page. Nothing in the chooser is tapped.
	 */
	public ProductScreen closeShareChooser() {
		for (int i = 0; i < 2; i++) {
			back();
			if (isLoaded(Duration.ofSeconds(5))) {
				return this;
			}
		}
		throw new IllegalStateException("Share chooser still in front after two Backs: " + driver.getCurrentPackage());
	}

	// ---- Coupon strip (PDP-06). Never applies a coupon: opened from here the coupon page is read-only. ----

	/**
	 * Coupon strip title ({@code pdp_coupon_strip_layout}). The strip is gone unless RC {@code pdp_coupons} is on and
	 * the coupon lookup (made only once the account has a cart) returns a best coupon.
	 */
	private static final By COUPON_STRIP_TITLE = id("tvPdpCouponTitle");
	/** The strip card: the {@code <include>} id in {@code product_description_page} replaces its root id. */
	private static final By COUPON_STRIP = id("pdpCouponStrip");
	/** "View all coupons": shown only with more than one coupon; the whole card opens the page either way. */
	private static final By COUPON_VIEW_ALL = id("tvPdpCouponViewAll");
	private static final Duration COUPON_STRIP_TIMEOUT = Duration.ofSeconds(20);

	/**
	 * True when the coupon strip can be scrolled into view. Waits for the cart response first (the coupon lookup
	 * needs its cart id), then keeps scrolling for the strip while the lookup lands.
	 */
	public boolean hasCouponStrip() {
		isGoneWithin(SHIMMER, Duration.ofSeconds(20));
		try {
			// WebDriverWait ignores NoSuchElementException, so a scroll that does not find the strip is retried.
			waitFor(COUPON_STRIP_TIMEOUT).until(d -> scrollToId("tvPdpCouponTitle").isDisplayed());
			return true;
		} catch (TimeoutException e) {
			return false;
		}
	}

	/** Opens the coupon page from the strip's "View all coupons", or from the card when that line is hidden. */
	public CouponPageScreen openCouponPage() {
		visible(COUPON_STRIP_TITLE);
		if (!tapIfShown(COUPON_VIEW_ALL, Duration.ofSeconds(1))) {
			tap(COUPON_STRIP);
		}
		return new CouponPageScreen().waitLoaded();
	}

	/** Digits of a count label such as "03 items" or "1"; empty when it has none. */
	public static OptionalInt parseCount(String text) {
		String digits = text == null ? "" : text.replaceAll("\\D", "");
		return digits.isEmpty() ? OptionalInt.empty() : OptionalInt.of(Integer.parseInt(digits));
	}
}
