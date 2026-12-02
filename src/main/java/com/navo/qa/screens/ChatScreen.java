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
