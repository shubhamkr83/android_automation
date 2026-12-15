package com.navo.qa.unit;

import static org.testng.Assert.assertEquals;

import java.util.List;
import java.util.Optional;

import org.testng.annotations.Test;

import com.navo.qa.screens.OrdersScreen;
import com.navo.qa.screens.OrdersScreen.ListText;
import com.navo.qa.screens.OrdersScreen.OrderGroup;

public class OrderGroupsTest {

	private static ListText date(String text) {
		return new ListText(true, text);
	}

	private static ListText id(String text) {
		return new ListText(false, text);
	}

	@Test
	public void eachHeaderWithItsFirstOrderIdIsAGroup() {
		assertEquals(OrdersScreen.groupsFrom(List.of(date("Ordered on 12 Dec"), id("A1"), id("A2"),
				date("Ordered on 10 Dec"), id("B1"))),
				Optional.of(List.of(new OrderGroup("Ordered on 12 Dec", "A1"), new OrderGroup("Ordered on 10 Dec", "B1"))));
	}

	@Test
	public void idsAboveTheFirstHeaderAndAHeaderWithoutIdsMakeNoGroup() {
		assertEquals(OrdersScreen.groupsFrom(List.of(id("Z9"), date(" Ordered on 12 Dec "), id(" A1 "),
				date("Ordered on 10 Dec"))), Optional.of(List.of(new OrderGroup("Ordered on 12 Dec", "A1"))));
		assertEquals(OrdersScreen.groupsFrom(List.of()), Optional.of(List.of()));
	}

	@Test
	public void aBlankTextMeansReadAgain() {
		assertEquals(OrdersScreen.groupsFrom(List.of(date("Ordered on 12 Dec"), id(" "))), Optional.empty());
		assertEquals(OrdersScreen.groupsFrom(List.of(date(""), id("A1"))), Optional.empty());
	}
}
