package com.navo.qa.screens;

import java.time.Duration;
import java.util.Set;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

/**
 * Neha chat ({@code ChatFragment}, {@code chat_bot}). Read-only: never sends a message. Back opens the close-chat
 * confirm dialog ({@code dialog_neha_confirm}).
 */
public class ChatScreen extends BaseScreen {

	private static final By MESSAGES = id("chatRecyclerView");
	/**
	 * Opening line for source {@code home} (and every source without its own opener), from {@code ChatSource.openerFor}.
	 * Hard-coded Hinglish, the same in both app languages; it has no id of its own.
	 */
	private static final By HOME_GREETING = textContains("main Neha hoon");
	/** Debug "new chat" icon of the header ({@code NehaChat.ENABLED}); asks to confirm in the Neha confirm dialog. */
	private static final By NEW_CHAT = id("newChatButton");
	private static final By CLOSE_DIALOG_TITLE = id("tvDialogTitle");
	/** Positive button of the Neha confirm dialog (both "close chat" and "new chat"). */
	private static final By CLOSE_CONFIRM = id("btnDialogPositive");

	private static final By MESSAGE_INPUT = id("messageInput");
	private static final By SEND = id("sendButton");
	/** Bot replies: a block ({@code item_chat_block}: offers, collections, trust...) or a card ({@code item_bot_card}). */
	private static final By BOT_BLOCK = id("tvBlockTitle");
	private static final By BOT_CARD = id("card");
	/**
	 * Thumbs up/down row under each bot text answer (seen on build 4.1.4: "offer" gets a text bubble with this row,
	 * then the offers block). The opening line has none, so a fresh chat starts at zero.
	 */
	private static final By BOT_FEEDBACK = id("feedbackRow");
	/** Text of a user or bot bubble ({@code item_user_message} and {@code item_bot_message} share this id). */
	private static final By BUBBLE_TEXT = id("textMessage");
	/**
	 * Keywords {@code ChatSampleResponder} answers locally in debug builds. Anything else goes to the chatbot backend
	 * (logged server-side), so it is never sent from a test.
	 */
	private static final Set<String> CANNED_KEYWORDS = Set.of("offer", "refer", "expert", "trust", "video", "collection", "reorder");

	/** Link card ({@code item_chat_navigate}): the whole row opens the CTA link through {@code ChatLinkRouter}. */
	private static final By LINK_CARD = id("navRow");
	private static final By LINK_LABEL = id("tvNavLabel");
	/**
	 * Expert hand-off card ({@code item_chat_expert}). Outside a video-call window (the sample expert has no
	 * {@code videoCallLink}) the primary action is WhatsApp and the secondary one "Call me" ({@code ChatAdapter.kt:550-566}).
	 * Only the secondary action is ever tapped, and only after its label reads {@link #CALL_ME_LABEL}.
	 */
	private static final By EXPERT_NAME = id("tvExpertName");
	private static final By EXPERT_PRIMARY = id("btnExpertPrimary");
	private static final By EXPERT_SECONDARY = id("btnExpertSecondary");
	private static final By EXPERT_SECONDARY_LABEL = id("tvExpertSecondary");
	/** {@code @string/neha_call_me}; defined only in the default {@code values}, so the same in both languages. */
	private static final String CALL_ME_LABEL = "Mujhe call karein";
	/** Local reply of {@code ChatViewModel.requestCallback()} ("Theek hai! Hamare expert aapko jaldi call karenge."). */
	private static final By CALLBACK_REPLY = textContains("aapko jaldi call");
	private static final Duration REPLY_TIMEOUT = Duration.ofSeconds(20);

	public ChatScreen waitLoaded() {
		visible(MESSAGES);
		return this;
	}

	/**
	 * Starts a fresh session when the header's new-chat button is shown, so the history of earlier runs does not
	 * hide the opening line. Returns whether a new chat was started.
	 */
	public boolean startNewChatIfAvailable() {
		if (!isShown(NEW_CHAT, Duration.ofSeconds(3))) {
			return false;
		}
		tap(NEW_CHAT);
		tap(CLOSE_CONFIRM);
		waitGone(CLOSE_CONFIRM);
		return true;
	}

	public boolean showsHomeGreeting() {
		return isShown(HOME_GREETING, Duration.ofSeconds(10));
	}

	/** Back, then confirms "close chat"; returns to Home. */
	public HomeScreen close() {
		back();
		visible(CLOSE_DIALOG_TITLE);
		tap(CLOSE_CONFIRM);
		return new HomeScreen().waitLoaded();
	}

	/**
	 * Bot answers, blocks and cards currently on screen (the list is virtualised, so this is the visible part). After
	 * a new chat only the opener is listed, so anything counted after sending appeared after the user's bubble.
	 */
	public int botReplyCount() {
		return all(BOT_FEEDBACK).size() + all(BOT_BLOCK).size() + all(BOT_CARD).size();
	}

	/**
	 * Sends one of the debug canned keywords and waits until the input is cleared and the user's bubble shows it.
	 * Anything outside the allow-list is rejected so free text can never reach the chatbot backend. "Cleared" means
	 * the field no longer holds the keyword: an empty field reports its hint as text, and the hint differs by build
	 * ("Message likhein…" on 4.1.4).
	 */
	public void sendCannedKeyword(String keyword) {
		if (!CANNED_KEYWORDS.contains(keyword)) {
			throw new IllegalArgumentException("Not a canned keyword: " + keyword + " (allowed: " + CANNED_KEYWORDS + ")");
		}
		type(MESSAGE_INPUT, keyword);
		tap(SEND);
		waitFor().until(d -> !keyword.equals(visible(MESSAGE_INPUT).getText().trim()));
		waitFor().until(d -> d.findElements(BUBBLE_TEXT).stream().anyMatch(e -> keyword.equals(e.getText())));
	}

	/** Label of the link card that appeared after the last canned keyword; waits for the card. */
	public String linkCardLabel() {
		visible(LINK_CARD);
		return textOf(LINK_LABEL);
	}

	/** Taps the link card whose CTA is the Refer &amp; earn page ("refer" keyword) and waits for that screen. */
	public ReferScreen openReferLinkCard() {
		tap(LINK_CARD);
		return new ReferScreen().waitLoaded();
	}

	/** True when the expert card shows with its name and both action buttons (nothing is tapped). */
	public boolean showsExpertCard() {
		return isShown(EXPERT_NAME, REPLY_TIMEOUT) && isShown(EXPERT_PRIMARY, Duration.ofSeconds(3))
				&& isShown(EXPERT_SECONDARY, Duration.ofSeconds(3));
	}

	/**
	 * Taps the expert card's "Call me" action. Refuses (throws without tapping) when the secondary action is not
	 * "Call me": in a video-call window the buttons are video call and WhatsApp, which must never be tapped.
	 */
	public void tapExpertCallMe() {
		String label = textOf(EXPERT_SECONDARY_LABEL).trim();
		if (!CALL_ME_LABEL.equals(label)) {
			throw new IllegalStateException("Expert card's second action reads '" + label + "', not '" + CALL_ME_LABEL
					+ "'; not tapping (video call / WhatsApp actions are off limits)");
		}
		tap(EXPERT_SECONDARY);
	}

	/** True once the local "expert will call you" reply shows. */
	public boolean showsCallbackReply() {
		return isShown(CALLBACK_REPLY, REPLY_TIMEOUT);
	}

	/** Waits up to {@code within} for the bot reply count to exceed {@code before}; false if it does not. */
	public boolean waitForBotReplyAbove(int before, Duration within) {
		try {
			waitFor(within).until(d -> botReplyCount() > before);
			return true;
		} catch (org.openqa.selenium.TimeoutException e) {
			return false;
		}
	}
}
