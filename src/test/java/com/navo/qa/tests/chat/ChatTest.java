package com.navo.qa.tests.chat;

import static org.testng.Assert.assertTrue;

import org.testng.annotations.Test;

import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.ChatScreen;
import com.navo.qa.screens.HomeScreen;
import com.navo.qa.tests.BaseTest;

public class ChatTest extends BaseTest {

	@Test(groups = { "smoke", "regression" }, description = "CHAT-01: Home chat entry opens Neha with the Home greeting; Back asks to close")
	public void homeChatShowsGreetingAndCloses() {
		// The Home entry needs Remote Config bot_allowed; openChat fails if the icon is not shown.
		ChatScreen chat = LoginFlow.ensureLoggedIn().waitLoaded().openChat();
		assertTrue(chat.showsHomeGreeting(), "Neha greeting for source home");

		HomeScreen home = chat.close();
		assertTrue(home.bottomNav().isShown(), "Back on Home after closing chat");
	}
}
