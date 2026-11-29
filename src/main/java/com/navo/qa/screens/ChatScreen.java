package com.navo.qa.screens;

import java.time.Duration;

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
}
