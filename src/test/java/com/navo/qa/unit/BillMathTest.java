package com.navo.qa.unit;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertThrows;
import static org.testng.Assert.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.testng.annotations.Test;

import com.navo.qa.core.Bill;
import com.navo.qa.core.Bill.Role;
import com.navo.qa.core.Bill.Row;
import com.navo.qa.core.BillMath;

public class BillMathTest {

	private static Row row(String label, String amount, Role role) {
		return new Row(label, new BigDecimal(amount), role);
	}

	/** The cart bill seen on the phone: 19020, delivery FREE, coupon -250, gross 18770, GST 939, final 19709. */
	private static Bill cartBill(String gross, String total) {
		return new Bill(List.of(row("Total Price", "19020", Role.ITEMS_TOTAL), row("Delivery", "0", Role.ADJUSTMENT),
				row("MILESTONE250 Coupon Applied", "-250", Role.ADJUSTMENT), row("Gross Amount", gross, Role.SUBTOTAL),
				row("GST", "939", Role.TAX), row("Final Amount", total, Role.TOTAL)));
	}

	@Test
	public void readsSignedBillValues() {
		assertEquals(BillMath.signedAmount("₹1,300"), new BigDecimal("1300"));
		assertEquals(BillMath.signedAmount("- ₹250"), new BigDecimal("-250"));
		assertEquals(BillMath.signedAmount("-₹19709"), new BigDecimal("-19709"));
		assertEquals(BillMath.signedAmount("−₹12.5"), new BigDecimal("-12.5"));
		assertEquals(BillMath.signedAmount("FREE"), BigDecimal.ZERO);
		assertEquals(BillMath.signedAmount("₹0"), BigDecimal.ZERO);
		assertEquals(BillMath.signedAmount("₹-250"), new BigDecimal("-250"));
		assertEquals(BillMath.signedAmount("₹1,00,000"), new BigDecimal("100000"));
		assertEquals(BillMath.signedAmount("- ₹1,95,860.50"), new BigDecimal("-195860.50"));
	}

	@Test
	public void rejectsTextThatIsNoAmount() {
		assertThrows(IllegalArgumentException.class, () -> BillMath.signedAmount("Apply"));
		assertThrows(IllegalArgumentException.class, () -> BillMath.signedAmount(""));
		assertThrows(IllegalArgumentException.class, () -> BillMath.signedAmount(null));
		assertThrows(IllegalArgumentException.class, () -> BillMath.signedAmount("₹130 / 10 Pcs"));
		assertThrows(IllegalArgumentException.class, () -> BillMath.signedAmount("₹100 ₹200"));
		assertThrows(IllegalArgumentException.class, () -> BillMath.signedAmount("₹"));
	}

	@Test
	public void deviceCartBillAddsUp() {
		Bill bill = cartBill("18770", "19709");
		assertEquals(BillMath.expectedSubtotal(bill), new BigDecimal("18770"));
		assertEquals(BillMath.expectedTotal(bill), new BigDecimal("19709"));
		assertEquals(BillMath.mismatch(bill), Optional.empty());
	}

	@Test
	public void negativeAdjustmentsSubtractAndPositiveOnesAdd() {
		Bill bill = new Bill(List.of(row("Total Price", "1000", Role.ITEMS_TOTAL),
				row("Delivery", "49", Role.ADJUSTMENT), row("Discount", "-100", Role.ADJUSTMENT),
				row("Coupon Applied", "-50", Role.ADJUSTMENT), row("GST", "45", Role.TAX),
				row("Final Amount", "944", Role.TOTAL)));
		assertEquals(BillMath.expectedTotal(bill), new BigDecimal("944"));
		assertEquals(BillMath.mismatch(bill), Optional.empty());
	}

	@Test
	public void allowsOneRupeeOfRoundingOnly() {
		assertEquals(BillMath.mismatch(cartBill("18770", "19710")), Optional.empty());
		assertEquals(BillMath.mismatch(cartBill("18769", "19708.5")), Optional.empty());
		assertTrue(BillMath.mismatch(cartBill("18770", "19711")).orElse("").startsWith("Total shows 19711"));
	}

	@Test
	public void wrongSubtotalIsReported() {
		Optional<String> mismatch = BillMath.mismatch(cartBill("19020", "19709"));
		assertTrue(mismatch.orElse("").startsWith("Subtotal shows 19020 but items total + adjustments = 18770"),
				mismatch.toString());
	}

	@Test
	public void billWithoutSubtotalChecksTotalOnly() {
		Bill bill = new Bill(List.of(row("Total Price", "500", Role.ITEMS_TOTAL), row("GST", "25", Role.TAX),
				row("Final Amount", "525", Role.TOTAL)));
		assertEquals(BillMath.mismatch(bill), Optional.empty());
	}

	@Test
	public void missingTotalFails() {
		Bill bill = new Bill(List.of(row("Total Price", "500", Role.ITEMS_TOTAL)));
		assertThrows(IllegalStateException.class, () -> BillMath.mismatch(bill));
	}

	@Test
	public void lineAmountIsPriceTimesPiecesTimesSets() {
		assertEquals(BillMath.lineAmount(new BigDecimal("130"), 10, 1), new BigDecimal("1300"));
		assertEquals(BillMath.lineAmount(new BigDecimal("99.5"), 8, 3), new BigDecimal("2388.0"));
	}

	@Test
	public void paymentSplitAddsUpAfterWallet() {
		BigDecimal total = new BigDecimal("19709");
		// Wallet covers everything (seen on the phone): no advance, COD 0.
		assertTrue(BillMath.splitAddsUp(total, new BigDecimal("-19709"), BigDecimal.ZERO, BigDecimal.ZERO));
		assertTrue(BillMath.splitAddsUp(total, BigDecimal.ZERO, new BigDecimal("999"), new BigDecimal("18710")));
		assertTrue(BillMath.splitAddsUp(total, new BigDecimal("-200"), new BigDecimal("999"), new BigDecimal("18510")));
		assertFalse(BillMath.splitAddsUp(total, new BigDecimal("-200"), new BigDecimal("999"), new BigDecimal("18710")));
	}
}
