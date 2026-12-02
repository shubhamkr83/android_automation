package com.navo.qa.tests.chat;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import java.time.Duration;

import org.testng.SkipException;
import org.testng.annotations.Test;

import com.navo.qa.core.AppControl;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.ChatScreen;
import com.navo.qa.screens.HomeScreen;
import com.navo.qa.screens.ReferScreen;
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

	/** "refer" gets a link card to {@code https://bizup.app/refer-earn} ({@code ChatSampleResponder.kt:58-61}). */
	@Test(groups = { "regression" }, description = "CHAT-03: 'refer' link card opens Refer & earn")
	public void referCardLinkOpensReferEarn() {
		LoginFlow.ensureLoggedIn().waitLoaded();
		AppControl.openDeepLink("https://bizup.app/chat?source=home");
		ChatScreen chat = new ChatScreen().waitLoaded();
		chat.startNewChatIfAvailable();

		int cardsBefore = chat.linkCardCount();
		chat.sendCannedKeyword("refer");
		assertTrue(chat.awaitLinkCardAbove(cardsBefore).contains("Refer"), "New link card offers Refer & earn");
		ReferScreen refer = chat.openReferLinkCard();
		assertTrue(refer.hasCountPill(), "Refer & earn shows its referral count pill");
	}

	/** Only "Call me" is tapped; the card's WhatsApp and video-call actions never are. */
	@Test(groups = { "regression" }, description = "CHAT-04: 'expert' card renders; Call me gets a local reply")
	public void expertCardShowsCallMeReply() {
		LoginFlow.ensureLoggedIn().waitLoaded();
		AppControl.openDeepLink("https://bizup.app/chat?source=home");
		ChatScreen chat = new ChatScreen().waitLoaded();
		chat.startNewChatIfAvailable();

		int expertCardsBefore = chat.expertCardCount();
		chat.sendCannedKeyword("expert");
		assertTrue(chat.showsNewExpertCard(expertCardsBefore), "New expert card with name and two actions");
		int repliesBefore = chat.callbackReplyCount();
		chat.tapExpertCallMe();
		assertTrue(chat.showsCallbackReplyAbove(repliesBefore), "New 'expert will call you' reply after Call me");
	}

	/**
	 * History is made with the canned keyword "offer" (answered locally); new chat must clear it and show the
	 * opener again. The header back arrow, not the system Back, closes the chat.
	 */
	@Test(groups = { "regression" }, description = "CHAT-05: new chat clears history after confirming; back arrow asks to close")
	public void newChatAndCloseDialogs() {
		LoginFlow.ensureLoggedIn().waitLoaded();
		AppControl.openDeepLink("https://bizup.app/chat?source=home");
		ChatScreen chat = new ChatScreen().waitLoaded();
		if (!chat.hasNewChatButton()) {
			throw new SkipException("New chat button is hidden in this build (chat_bot/newChatButton)");
		}
		chat.startNewChat();
		int before = chat.botReplyCount();
		chat.sendCannedKeyword("offer");
		assertTrue(chat.waitForBotReplyAbove(before, Duration.ofSeconds(20)), "Bot answered 'offer' (history to clear)");

		chat.startNewChat();
		assertTrue(chat.showsHomeGreeting(), "Opening line shown after new chat");
		assertEquals(chat.bubbleCount("offer"), 0, "Previous user message cleared by new chat");
		assertEquals(chat.botReplyCount(), 0, "Previous bot replies cleared by new chat");

		HomeScreen home = chat.closeWithBackButton();
		assertTrue(home.bottomNav().isShown(), "Back on Home after closing chat");
	}
}
