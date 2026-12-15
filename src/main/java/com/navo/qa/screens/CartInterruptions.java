package com.navo.qa.screens;

import java.time.Duration;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

import io.appium.java_client.AppiumBy;

/**
 * Dialogs the app puts between a cart entry point (Home {@code cvCartPill}, product page {@code clCart}) and the
 * cart, or between the cart's "Place Order" and payment details. None of them can cover Home on their own, so they
 * are not in {@link SystemDialogs#BLOCKERS}.
 *
 * <ul>
 *   <li>{@code PreEnquiryDialogFragment} ({@code pre_enquire_dialog_fragment}): shown on cart entry while the account
 *   has not answered the shop-name question (local {@code isPreEnquiry} false and server {@code preEnquiryQue2} not
 *   true). Its close {@code ivCross} only dismisses it and the cart never opens, so the only way forward is to answer.
 *   We answer "I have a shop" ({@code mbSubmit}, with the saved shop name or {@link #QA_SHOP_NAME}): it records the
 *   answer once per account and keeps {@code notSeller=false}. The other answer, "dukaan nahi hai"
 *   ({@code mbPositive}), sets {@code notSeller=true}, which puts the cart behind the WhatsApp KYC dialog: never tap it.
 *   A follow-up message ({@code mbMessage}) only dismisses; the entry is then tapped again.</li>
 *   <li>{@code AdBottomSheetFragment} ({@code fragment_ad}): ad video at cart session 0, 4 and 9. Back cancels it
 *   without opening the cart; {@code btnSkip} (enabled before the first frame and again 5 s after it) finishes the
 *   ad and opens the cart.</li>
 *   <li>{@code LowOrderBottomSheetFragment} ({@code low_order_bottomsheet_fragment}): after the cart's "Place Order"
 *   when the total is below the minimum order. Its own {@code mbPay} ("continue") calls
 *   {@code PaymentWebviewFragment.doPayment()}, which only navigates to payment details; it is located inside
 *   {@code clBottomSheetRoot} so it can never match the payment-details {@code mbPay}.</li>
 *   <li>{@code AddressFormDialogFragment} ({@code address_form_layout}): instead of payment details when the account has
 *   no saved address. Never filled or saved ({@code btnSaveContinue} is only used to recognise it).</li>
 *   <li>WhatsApp KYC AlertDialog ({@code Utils.showEnquiryDialog}): replaces the cart when RC {@code payment_allowed}
 *   is false and the user is {@code notSeller}. Not dismissed: the test fails naming the gate.</li>
 * </ul>
 */
public class CartInterruptions extends BaseScreen {

	/** Shop name typed only when the pre-enquiry field is empty; marks the account as a QA account. */
	static final String QA_SHOP_NAME = "Navo QA Test Shop";

	static final By PRE_ENQUIRY_SHOP = id("etCity");
	private static final By PRE_ENQUIRY_SUBMIT = id("mbSubmit");
	/** Segment-5 variant of the pre-enquiry dialog (asks for a price instead of a shop name). */
	static final By PRE_ENQUIRY_PRICE = id("etPreEnquiryPrice");
	static final By PRE_ENQUIRY_MESSAGE = id("mbMessage");
	static final By AD_SKIP = id("btnSkip");
	/** Message of the WhatsApp KYC AlertDialog ({@code R.string.do_kyc}, same text in every language). */
	static final By KYC_GATE = AppiumBy.androidUIAutomator(
			"new UiSelector().resourceId(\"android:id/message\").textContains(\"KYC\")");

	/** "Continue" of the low-order sheet: that sheet's own {@code mbPay}, scoped to its root. */
	static final By LOW_ORDER_CONTINUE = descendant("clBottomSheetRoot", "mbPay");
	static final By LOW_ORDER_SHEET = id("clBottomSheetRoot");
	static final By ADDRESS_FORM = id("btnSaveContinue");
	private static final By ADDRESS_FORM_TOP = id("btnUseLocation");

	/** Back sheets after the cart's {@code tvBack} (every 6th time): both close with {@code ivClose}. */
	static final By BACK_SHEET_CLOSE = id("ivClose");
	/** "Not right now" link, only in {@code CartNegativeBottomDialogFragment} ({@code layout_leave_parcel_bottomsheet}). */
	static final By LEAVE_PARCEL_SHEET = id("tv_go_back");
	/** Call slider, only in {@code BizupOrderBookBottomSheetFragment} (live hours with RC {@code live_allowed}). */
	static final By ORDER_BOOK_SHEET = id("sliderContainer");

	private static final Duration AD_SKIP_WAIT = Duration.ofSeconds(40);

	/** What can show between a cart entry tap and the cart. */
	static final By[] ON_ENTRY = { PRE_ENQUIRY_SHOP, PRE_ENQUIRY_PRICE, PRE_ENQUIRY_MESSAGE, AD_SKIP, KYC_GATE };
	/** What can show between the cart's "Place Order" and payment details. */
	static final By[] ON_PLACE_ORDER = { LOW_ORDER_CONTINUE, ADDRESS_FORM, ADDRESS_FORM_TOP };

	/**
	 * Deals with one of {@link #ON_ENTRY}. Returns true when the dialog closed without opening the cart, so the entry
	 * must be tapped again.
	 */
	boolean handleOnEntry(By seen) {
		if (seen == KYC_GATE) {
			throw new IllegalStateException("Cart entry shows the WhatsApp KYC dialog instead of the cart: gate "
					+ "RC payment_allowed=false with a notSeller user. Use a retailer test account (pre-enquiry "
					+ "answered with a shop name) or turn payment_allowed on.");
		}
		if (seen == PRE_ENQUIRY_PRICE) {
			throw new IllegalStateException("Cart entry shows the segment-5 pre-enquiry (price question), which the "
					+ "tests do not answer. Answer it once by hand on the test account.");
		}
		if (seen == PRE_ENQUIRY_SHOP) {
			if (visible(PRE_ENQUIRY_SHOP).getText().trim().isEmpty()) {
				type(PRE_ENQUIRY_SHOP, QA_SHOP_NAME);
				hideKeyboard();
			}
			tap(PRE_ENQUIRY_SUBMIT);
			log.info("Answered the pre-enquiry with a shop name");
			// Never poll the targets again while the dialog is closing: a second tap would land on the cart behind it.
			waitGone(PRE_ENQUIRY_SHOP);
			return false;
		}
		if (seen == PRE_ENQUIRY_MESSAGE) {
			tap(PRE_ENQUIRY_MESSAGE);
			log.info("Dismissed the pre-enquiry follow-up message; re-opening the cart");
			waitGone(PRE_ENQUIRY_MESSAGE);
			return true;
		}
		// AD_SKIP: disabled during the 5 s countdown, so wait until it is enabled.
		waitFor(AD_SKIP_WAIT).until(d -> !isPresent(AD_SKIP) || d.findElement(AD_SKIP).isEnabled());
		if (isPresent(AD_SKIP)) {
			driver.findElement(AD_SKIP).click();
			log.info("Skipped the cart ad video");
			waitGone(AD_SKIP);
		}
		return false;
	}

	/** Deals with one of {@link #ON_PLACE_ORDER}: continues past the low-order sheet, fails on the address form. */
	void handleOnPlaceOrder(By seen) {
		if (seen == ADDRESS_FORM || seen == ADDRESS_FORM_TOP) {
			throw new IllegalStateException("Place Order opened the delivery address form: test account has no saved "
					+ "address. Save one by hand; the tests never fill or save the form.");
		}
		tap(LOW_ORDER_CONTINUE);
		log.info("Continued past the low-order sheet");
		// SAFETY: the app navigates to payment details before dismissing this sheet. Never poll for the sheet again
		// until it is gone: a second tap at the same position would land on payment details' "Pay now".
		waitGone(LOW_ORDER_SHEET);
	}

	/** Closes a cart back sheet if one shows up within {@code within}. Returns whether one was closed. */
	boolean closeBackSheet(Duration within) {
		return tapIfShown(BACK_SHEET_CLOSE, within);
	}
}
