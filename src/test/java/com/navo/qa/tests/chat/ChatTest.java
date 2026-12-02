package com.navo.qa.tests.chat;

import static org.testng.Assert.assertTrue;

import java.time.Duration;

import org.testng.annotations.Test;

import com.navo.qa.core.AppControl;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.ChatScreen;
import com.navo.qa.screens.HomeScreen;
import com.navo.qa.tests.BaseTest;

public class ChatTest extends BaseTest {

	/**
	 * Opened through the chat deep link rather than the Home header icon: the icon needs Remote Config
	 * {@code bot_allowed}, which is off for the test account. The header entry is covered by HOME-07.
	 */
	@Test(groups = { "smoke", "regression" }, description = "CHAT-01: Neha chat opens with the Home greeting; Back asks to close")
	public void homeChatShowsGreetingAndCloses() {
		LoginFlow.ensureLoggedIn().waitLoaded();
		AppControl.openDeepLink("https://bizup.app/chat?source=home");
		ChatScreen chat = new ChatScreen().waitLoaded();
		// The conversation is kept between runs; the opening line is only at the top of a fresh session.
		chat.startNewChatIfAvailable();
		assertTrue(chat.showsHomeGreeting(), "Neha greeting for source home");

		HomeScreen home = chat.close();
		assertTrue(home.bottomNav().isShown(), "Back on Home after closing chat");
	}

	/** Debug builds answer canned keywords locally (no backend); "offer" returns the offers block. */
	@Test(groups = { "regression" }, description = "CHAT-02: canned keyword 'offer' gets a new bot reply after the user's message")
	public void cannedKeywordGetsBotReply() {
		LoginFlow.ensureLoggedIn().waitLoaded();
		AppControl.openDeepLink("https://bizup.app/chat?source=home");
		ChatScreen chat = new ChatScreen().waitLoaded();
		chat.startNewChatIfAvailable();
		int before = chat.botReplyCount();

		chat.sendCannedKeyword("offer");
		assertTrue(chat.waitForBotReplyAbove(before, Duration.ofSeconds(20)),
				"New bot reply after sending 'offer' (replies before: " + before + ")");

		HomeScreen home = chat.close();
		assertTrue(home.bottomNav().isShown(), "Back on Home after closing chat");
	}
}
