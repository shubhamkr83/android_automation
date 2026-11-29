package com.navo.qa.screens;

import java.time.Duration;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

/**
 * Product listing: a collection ({@code NewCollectionFragment}, {@code fragment_new_catalog}) or a product's listing
 * ({@code NewProductFragment}, {@code fragment_new_product}). Both layouts share these ids.
 */
public class ProductListingScreen extends BaseScreen {

	/** Sort button row; only these two listing layouts have it. */
	static final By LANDMARK = id("llSort");
	/** Product cards ({@code new_catalog_item_view}) of {@code CatalogPageAdapter}. */
	private static final By PRODUCT = child("rvCatalog", "clItem");
	private static final By EMPTY = id("emptyStateContainer");

	public ProductListingScreen waitLoaded() {
		visible(LANDMARK);
		return this;
	}

	/** True once the listing shows a product card or its empty state (it has no error view). */
	public boolean hasContent() {
		return waitForAny(Duration.ofSeconds(20), PRODUCT, EMPTY).isPresent();
	}
}
