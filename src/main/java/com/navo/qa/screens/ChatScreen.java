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
	private static final By CLOSE_DIALOG_TITLE = id("tvDialogTitle");
	private static final By CLOSE_CONFIRM = id("btnDialogPositive");

	public ChatScreen waitLoaded() {
		visible(MESSAGES);
		return this;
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
