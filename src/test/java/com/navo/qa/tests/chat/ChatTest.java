package com.navo.qa.tests.chat;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import org.testng.SkipException;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import com.navo.qa.core.AppControl;
import com.navo.qa.flows.LoginFlow;
import com.navo.qa.screens.ChatScreen;
import com.navo.qa.screens.ChatScreen.ExpertCard;
import com.navo.qa.screens.HomeScreen;
import com.navo.qa.screens.ProfileScreen;
import com.navo.qa.screens.ReferScreen;
import com.navo.qa.screens.SettingsScreen;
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

	/** "setting" gets a link card to {@code https://bizup.app/my-profile/settings} ({@code ChatSampleResponder.kt:62-64}). */
	@Test(groups = { "regression" }, description = "CHAT-03: 'setting' link card opens Settings")
	public void settingCardLinkOpensSettings() {
		LoginFlow.ensureLoggedIn().waitLoaded();
		AppControl.openDeepLink("https://bizup.app/chat?source=home");
		ChatScreen chat = new ChatScreen().waitLoaded();
		chat.startNewChatIfAvailable();

		int cardsBefore = chat.linkCardCount();
		chat.sendCannedKeyword("setting");
		assertTrue(chat.awaitLinkCardAbove(cardsBefore).contains("Settings"), "New link card offers Settings");
		SettingsScreen settings = chat.openSettingsLinkCard();
		assertFalse(settings.versionText().isBlank(), "Settings shows the app version");
	}

	/** "profile" gets a link card to {@code https://bizup.app/my-profile} ({@code ChatSampleResponder.kt:65-67}). */
	@Test(groups = { "regression" }, description = "CHAT-03: 'profile' link card opens Profile")
	public void profileCardLinkOpensProfile() {
		LoginFlow.ensureLoggedIn().waitLoaded();
		AppControl.openDeepLink("https://bizup.app/chat?source=home");
		ChatScreen chat = new ChatScreen().waitLoaded();
		chat.startNewChatIfAvailable();

		int cardsBefore = chat.linkCardCount();
		chat.sendCannedKeyword("profile");
		assertTrue(chat.awaitLinkCardAbove(cardsBefore).contains("Profile"), "New link card offers Profile");
		ProfileScreen profile = chat.openProfileLinkCard().waitContent();
		assertFalse(profile.fieldText(ProfileScreen.Field.MOBILE).isBlank(), "Profile shows the mobile number");
	}

	/** Offers block title and the text answer before it ({@code ChatSampleResponder.offers}). */
	private static final String OFFERS_TITLE = "Aaj ke offers";
	private static final String OFFERS_TEXT = "Abhi ye offers chal rahe hain. Code cart mein lagaiye.";

	/**
	 * The responder lower-cases the message and matches "offer", "coupon", "discount" or "chhoot" to the same offers
	 * answer ({@code ChatSampleResponder.kt:50,54}). "offer" is the control.
	 */
	@DataProvider(name = "offerSynonyms")
	public Object[][] offerSynonyms() {
		return new Object[][] { { "offer" }, { "COUPON" }, { "chhoot" } };
	}

	/** Needs a fresh chat: the list is virtualised, so with old history the counts could not see a new block. */
	@Test(groups = { "regression" }, dataProvider = "offerSynonyms",
			description = "CHAT-02: upper-case and Hinglish synonyms get the same offers reply as 'offer'")
	public void offerSynonymsGetOffersReply(String keyword) {
		LoginFlow.ensureLoggedIn().waitLoaded();
		AppControl.openDeepLink("https://bizup.app/chat?source=home");
		ChatScreen chat = new ChatScreen().waitLoaded();
		if (!chat.startNewChatIfAvailable()) {
			throw new SkipException("New chat button is hidden in this build (chat_bot/newChatButton)");
		}
		int before = chat.blockCount(OFFERS_TITLE);

		chat.sendCannedKeyword(keyword);
		assertTrue(chat.waitForBlockAbove(OFFERS_TITLE, before, Duration.ofSeconds(20)),
				"New '" + OFFERS_TITLE + "' block after '" + keyword + "'; bubbles shown: " + chat.bubbleTexts());
		assertTrue(chat.showsBubble(OFFERS_TEXT, Duration.ofSeconds(5)),
				"Offers text answer after '" + keyword + "'; bubbles shown: " + chat.bubbleTexts());
	}

	/** "No" on the close-chat dialog only dismisses it ({@code ChatFragment.kt:436-450}): chat and history stay. */
	@Test(groups = { "regression" }, description = "CHAT-01: No on the close-chat dialog keeps the chat and its history")
	public void closeDialogNoKeepsChat() {
		LoginFlow.ensureLoggedIn().waitLoaded();
		AppControl.openDeepLink("https://bizup.app/chat?source=home");
		ChatScreen chat = new ChatScreen().waitLoaded();
		chat.startNewChatIfAvailable();
		int repliesBefore = chat.botReplyCount();
		int offersBefore = chat.bubbleCount("offer");
		chat.sendCannedKeyword("offer");
		assertTrue(chat.waitForBotReplyAbove(repliesBefore, Duration.ofSeconds(20)), "Bot answered 'offer' (history to keep)");
		int replies = chat.botReplyCount();

		chat.answerNoToClose();
		assertTrue(chat.isOpenWithoutDialog(), "Chat still open, dialog gone, after No");
		assertEquals(chat.bubbleCount("offer"), offersBefore + 1, "User message 'offer' still shown after No");
		assertEquals(chat.botReplyCount(), replies, "Bot replies still shown after No");

		HomeScreen home = chat.close();
		assertTrue(home.bottomNav().isShown(), "Back on Home after closing chat");
	}

	/** "Cancel" on the new-chat dialog only dismisses it ({@code ChatFragment.kt:239,295-308}): history stays. */
	@Test(groups = { "regression" }, description = "CHAT-05: Cancel on the new-chat dialog keeps the history")
	public void newChatCancelKeepsHistory() {
		LoginFlow.ensureLoggedIn().waitLoaded();
		AppControl.openDeepLink("https://bizup.app/chat?source=home");
		ChatScreen chat = new ChatScreen().waitLoaded();
		if (!chat.hasNewChatButton()) {
			throw new SkipException("New chat button is hidden in this build (chat_bot/newChatButton)");
		}
		chat.startNewChat();
		int before = chat.botReplyCount();
		chat.sendCannedKeyword("offer");
		assertTrue(chat.waitForBotReplyAbove(before, Duration.ofSeconds(20)), "Bot answered 'offer' (history to keep)");
		int replies = chat.botReplyCount();

		chat.cancelNewChat();
		assertTrue(chat.isOpenWithoutDialog(), "Chat still open, dialog gone, after Cancel");
		assertEquals(chat.bubbleCount("offer"), 1, "User message 'offer' still shown after Cancel");
		assertEquals(chat.botReplyCount(), replies, "Bot replies still shown after Cancel");

		HomeScreen home = chat.close();
		assertTrue(home.bottomNav().isShown(), "Back on Home after closing chat");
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

	/**
	 * Opener line and quick-reply chips per source, copied from {@code ChatSource.openerFor}
	 * ({@code chat/presentation/ChatSource.kt:36-74}; hard-coded Hinglish, not string resources, so the same in both
	 * app languages). A link without {@code source} opens as {@code notification} ({@code MainActivity.kt:487-491}),
	 * which falls to the default opener. Columns: link query ("" = no source), opener, chips in order.
	 */
	@DataProvider(name = "sourceOpeners")
	public Object[][] sourceOpeners() {
		return new Object[][] {
				{ "?source=orders", "Aapke order ke baare mein kya jaanna hai?",
						List.of("Mera order kahan hai?", "Delivery kab hogi?", "Return kaise karein?", "Pichla order dobara") },
				{ "?source=cart", "Cart mein koi sawaal hai? Delivery, COD ya minimum order - main abhi bata deti hoon.",
						List.of("Delivery kab hogi?", "COD hai kya?", "Minimum kitna lena padega?", "Koi offer hai?",
								"Expert se baat karni hai") },
				{ "?source=product", "Is product ke baare mein kuch poochna hai? Size, price ya delivery - poochiye.",
						List.of("Minimum kitna lena padega?", "Delivery kab hogi?", "COD hai kya?", "Bharosa kaise karein?") },
				{ "?source=payment", "Payment mein koi dikkat aa rahi hai? Main madad karti hoon.",
						List.of("Payment fail ho gaya", "COD hai kya?", "Paisa kat gaya par order nahi hua",
								"Expert se baat karni hai") },
				{ "?source=collections", "Kaunsa collection dhoondh rahe hain? Main best wale dikha sakti hoon.",
						List.of("Best collections", "Saree collections", "Kurti collections", "Trending products dikhao") },
				{ "?source=cart_reminder",
						"Aapke cart mein products aapka intezaar kar rahe hain. Koi sawaal ho toh poochiye!",
						List.of("Mera cart dikhao", "Koi offer hai?", "Delivery kab hogi?") },
				{ "", "Hi, main Neha hoon \uD83D\uDC4B main aapki kaise help kar sakti hoon.",
						List.of("Trending products dikhao", "Best collections", "Mera cart dikhao", "Mera order kahan hai?",
								"Koi offer hai?", "Bharosa kaise karein?") },
		};
	}

	/**
	 * A fresh chat ({@code ChatViewModel.newChat}) shows only the source's opener and its chips. The chip bar scrolls
	 * sideways, so the chips in view must be the source's list from its first chip on (each source's first chip is
	 * different, so a wrong source cannot pass).
	 */
	@Test(groups = { "regression" }, dataProvider = "sourceOpeners",
			description = "CHAT-01: each chat source shows its own opener and quick-reply chips")
	public void chatSourceShowsItsOpenerAndChips(String query, String opener, List<String> chips) {
		LoginFlow.ensureLoggedIn().waitLoaded();
		AppControl.openDeepLink("https://bizup.app/chat" + query);
		ChatScreen chat = new ChatScreen().waitLoaded();
		chat.startNewChatIfAvailable();

		assertTrue(chat.showsBubble(opener, Duration.ofSeconds(10)),
				"Opener for link 'chat" + query + "'; bubbles shown: " + chat.bubbleTexts());
		List<String> shown = chat.suggestionChips();
		assertTrue(shown.size() <= chips.size() && shown.equals(chips.subList(0, shown.size())),
				"Chips in view " + shown + " start the list for link 'chat" + query + "' " + chips);

		HomeScreen home = chat.close();
		assertTrue(home.bottomNav().isShown(), "Back on Home after closing chat");
	}

	/**
	 * Send trims the input and does nothing when it is empty ({@code ChatFragment.kt:311-314},
	 * {@code ChatViewModel.kt:117-119}). The canned keyword "offer" (answered locally) is the control: it proves the
	 * user-bubble count sees a sent message.
	 */
	@Test(groups = { "regression" }, description = "CHAT-02: Send with empty or whitespace-only input adds no message")
	public void blankInputSendsNothing() {
		LoginFlow.ensureLoggedIn().waitLoaded();
		AppControl.openDeepLink("https://bizup.app/chat?source=home");
		ChatScreen chat = new ChatScreen().waitLoaded();
		chat.startNewChatIfAvailable();
		int before = chat.userBubbleCount();

		chat.tapSendWithBlankInput("");
		assertFalse(chat.waitForUserBubbleAbove(before, Duration.ofSeconds(3)), "No user message after Send with empty input");
		chat.tapSendWithBlankInput("   ");
		assertFalse(chat.waitForUserBubbleAbove(before, Duration.ofSeconds(3)),
				"No user message after Send with whitespace-only input");

		chat.sendCannedKeyword("offer");
		assertTrue(chat.waitForUserBubbleAbove(before, Duration.ofSeconds(5)), "Control: a real message adds a user bubble");
	}

	/** Title of the sample expert ({@code ChatSampleResponder.expert}) and {@code @string/neha_expert_hours}. */
	private static final String EXPERT_TITLE = "Order, payment aur product mein madad";
	private static final String EXPERT_HOURS_NOTE = "Video calls Mon\u2013Sat, 10 AM\u20137 PM";

	/**
	 * Expert hours are Mon-Sat 10:00-18:59 on the phone's clock ({@code ChatSource.kt:84-88}; the card asks the same
	 * window, {@code ChatAdapter.kt:536-566}). In hours the card is online with the expert's title; outside them it
	 * says when calls open and offers no video call. The sample expert has no {@code videoCallLink}, so the video-call
	 * action cannot show in hours either and its presence there is not asserted. No card action is tapped.
	 */
	@Test(groups = { "regression" }, description = "CHAT-04: the expert card is online only Mon-Sat 10:00-18:59; no video-call action outside those hours")
	public void expertCardFollowsExpertHours() {
		HomeScreen home = LoginFlow.ensureLoggedIn().waitLoaded();
		AppControl.openDeepLink("https://bizup.app/chat?source=home");
		ChatScreen chat = new ChatScreen().waitLoaded();
		if (!chat.startNewChatIfAvailable()) {
			throw new SkipException("New chat button is hidden in this build (chat_bot/newChatButton)");
		}

		int before = chat.expertCardCount();
		LocalDateTime sentAt = home.deviceTime();
		chat.sendCannedKeyword("expert");
		assertTrue(chat.showsNewExpertCard(before), "New expert card with name and two actions");
		ExpertCard card = chat.expertCard();
		LocalDateTime readAt = home.deviceTime();
		boolean inHours = ChatScreen.withinExpertHours(sentAt);
		if (inHours != ChatScreen.withinExpertHours(readAt)) {
			throw new SkipException("Expert hours opened or closed while the card was read (" + sentAt + " to " + readAt + ")");
		}

		String at = " at device time " + sentAt + " (" + sentAt.getDayOfWeek() + ")";
		assertEquals(card.online(), inHours, "Expert online badge" + at);
		assertEquals(card.title(), inHours ? EXPERT_TITLE : EXPERT_HOURS_NOTE, "Line under the expert's name" + at);
		if (!inHours) {
			assertFalse(card.videoCallAction(), "Video-call action" + at);
		}
	}
}
