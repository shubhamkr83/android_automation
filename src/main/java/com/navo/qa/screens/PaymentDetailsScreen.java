package com.navo.qa.screens;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;

import com.navo.qa.core.BaseScreen;
import com.navo.qa.core.Bill;
import com.navo.qa.core.BillMath;

/**
 * Payment details ({@code PaymentDetailsFragment}, {@code payment_details_fragment}): the last safe screen before
 * paying. Read-only except {@link #editItems()}.
 *
 * <p>⛔ Its {@code mbPay} ("Pay now" / "Confirm Order") places the order or opens the payment gateway: it is only
 * ever checked for visibility, never tapped.
 */
public class PaymentDetailsScreen extends BaseScreen {

	/** "Change" address link near the top; only this layout has it. */
	static final By LANDMARK = id("tvChangeAddress");
	/** Pay now / Confirm Order. Visibility check only. */
	private static final By PAY_NOW_DO_NOT_TAP = id("mbPay");
	private static final By EDIT_ITEMS = id("tvEditItems");
	private static final By BILL_HEADER = id("billHeaderRow");

	public PaymentDetailsScreen waitLoaded() {
		visible(LANDMARK);
		return this;
	}

	public boolean hasChangeAddress() {
		return isShown(LANDMARK, Duration.ofSeconds(5));
	}

	public boolean hasPayButton() {
		return isShown(PAY_NOW_DO_NOT_TAP, Duration.ofSeconds(10));
	}

	public boolean hasEditItems() {
		return isShown(EDIT_ITEMS, Duration.ofSeconds(3)) || scrollToId("tvEditItems").isDisplayed();
	}

	/** The bill sits below the item list, so it may need a scroll. */
	public boolean hasBillHeader() {
		return isShown(BILL_HEADER, Duration.ofSeconds(3)) || scrollToId("billHeaderRow").isDisplayed();
	}

	// ---- Bill (CART-11). Read-only: the header row only expands / collapses the bill. ----

	/** Header amount beside "Bill Details" ({@code tvBillAmount} = the cart's total payable). */
	private static final By BILL_AMOUNT = id("tvBillAmount");
	private static final String BILL_AMOUNT_LABEL = "Bill Details";
	/** Expanded bill: one row container per line (label view without id, value view last). */
	private static final By BILL_SECTION = id("billExpandableSection");
	private static final By BILL_LINES = children("billExpandableSection");
	private static final By LINE_TEXTS = By.className("android.widget.TextView");
	/** Row containers whose line is not an adjustment; every other shown row adds by its sign. */
	private static final Map<String, Bill.Role> LINE_ROLES = Map.of("rowTotalPrice", Bill.Role.ITEMS_TOTAL,
			"rowGrossAmount", Bill.Role.SUBTOTAL, "rowGst", Bill.Role.TAX);
	/** Last row of the bill card, below the payment split: scrolling it in brings the whole card on screen. */
	private static final String BILL_CARD_END_ID = "rowCod";
	/** "NCash Applied" ("-₹19709"): wallet money used; row hidden when none. */
	private static final By WALLET_USED = descendant("rowWallet", "tvWalletAmount");
	/** "Advance Payment"; row hidden when there is no advance. */
	private static final By ADVANCE = descendant("rowAdvance", "tvAdvanceAmount");
	/** "Pay on Delivery (COD)". */
	private static final By PAY_ON_DELIVERY = descendant("rowCod", "tvCodAmount");
	/** "To Pay" beside the pay button; the whole column is hidden when the wallet covers the advance. */
	private static final By PAY_NOW_AMOUNT = descendant("llPriceInfo", "tvFinalPrice");

	/** How the bill total is paid, as shown; an amount the page does not show is empty (wallet: zero). */
	public record PaymentSplit(BigDecimal walletUsed, Optional<BigDecimal> advance, Optional<BigDecimal> payOnDelivery,
			Optional<BigDecimal> payNow) {
	}

	/**
	 * The bill as shown: expands it when collapsed (header tap), brings the card on screen and reads every line, then
	 * the header amount as the total.
	 */
	public Bill bill() {
		scrollToId("billHeaderRow");
		if (!isShown(BILL_SECTION, Duration.ofSeconds(2))) {
			tap(BILL_HEADER);
			visible(BILL_SECTION);
		}
		scrollToId(BILL_CARD_END_ID);
		if (!isPresent(BILL_HEADER)) {
			throw new IllegalStateException("Payment bill card does not fit on the screen");
		}
		List<Bill.Row> rows = new ArrayList<>();
		for (WebElement line : all(BILL_LINES)) {
			List<WebElement> texts = line.findElements(LINE_TEXTS);
			if (texts.isEmpty()) {
				continue; // divider
			}
			if (texts.size() < 2) {
				throw new IllegalStateException("Payment bill row without label and amount: "
						+ line.getAttribute("resource-id"));
			}
			String rowId = line.getAttribute("resource-id");
			Bill.Role role = LINE_ROLES.getOrDefault(rowId.substring(rowId.indexOf(":id/") + 4), Bill.Role.ADJUSTMENT);
			rows.add(new Bill.Row(texts.get(0).getText().trim(),
					BillMath.signedAmount(texts.get(texts.size() - 1).getText()), role));
		}
		rows.add(new Bill.Row(BILL_AMOUNT_LABEL, BillMath.signedAmount(textOf(BILL_AMOUNT)), Bill.Role.TOTAL));
		return new Bill(rows);
	}

	/** The payment split under the bill; call after {@link #bill()} (the card is then on screen). */
	public PaymentSplit paymentSplit() {
		return new PaymentSplit(shownAmount(WALLET_USED).orElse(BigDecimal.ZERO), shownAmount(ADVANCE),
				shownAmount(PAY_ON_DELIVERY), shownAmount(PAY_NOW_AMOUNT));
	}

	private Optional<BigDecimal> shownAmount(By locator) {
		return all(locator).stream().filter(WebElement::isDisplayed).findFirst()
				.map(e -> BillMath.signedAmount(e.getText()));
	}

	/** "Edit items" opens the cart again. */
	public CartScreen editItems() {
		scrollToId("tvEditItems").click();
		return new CartScreen().waitLoaded();
	}
}
