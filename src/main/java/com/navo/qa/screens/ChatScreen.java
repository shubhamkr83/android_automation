package com.navo.qa.screens;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;

import com.navo.qa.core.BaseScreen;

/**
 * Neha chat ({@code ChatFragment}, {@code chat_bot}). Sends only canned keywords answered locally. Back opens the
 * close-chat confirm dialog ({@code dialog_neha_confirm}).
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
	/**
	 * Negative button of the Neha confirm dialog: "No" on close chat, "Cancel" on new chat. It only dismisses the dialog
	 * ({@code ChatFragment.kt:239}).
	 */
	private static final By DIALOG_NEGATIVE = id("btnDialogNegative");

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
	 * Keywords {@code ChatSampleResponder} answers locally in debug builds ({@code ChatSampleResponder.kt:48-69}; it
	 * lower-cases the text first, so any letter case is local too). Anything else goes to the chatbot backend (logged
	 * server-side), so it is never sent from a test.
	 */
	private static final Set<String> CANNED_KEYWORDS = Set.of("offer", "coupon", "chhoot", "refer", "expert", "trust",
			"video", "collection", "reorder", "setting", "profile");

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

	/**
	 * Text of a user bubble only: in {@code item_user_message} {@code textMessage} is a direct child of {@code bubble};
	 * in {@code item_bot_message} it sits one id-less LinearLayout deeper (item_bot_message.xml:12-39).
	 */
	private static final By USER_BUBBLE_TEXT = child("bubble", "textMessage");
	/**
	 * Quick-reply chips: id-less TextViews ({@code item_chat_suggestion}) in the horizontal {@code suggestionsBar}
	 * ({@code ChatSuggestionAdapter}); only the chips scrolled into view are listed.
	 */
	private static final By SUGGESTIONS_BAR = id("suggestionsBar");
	private static final By SUGGESTION_CHIPS = children("suggestionsBar");

	/** Header back arrow: opens the same close-chat confirm dialog as the system Back. */
	private static final By BACK_BUTTON = id("backButton");

	public ChatScreen waitLoaded() {
		visible(MESSAGES);
		return this;
	}

	public boolean isLoaded(Duration within) {
		return isShown(MESSAGES, within);
	}

	/**
	 * Starts a fresh session when the header's new-chat button is shown, so the history of earlier runs does not
	 * hide the opening line. Returns whether a new chat was started.
	 */
	public boolean startNewChatIfAvailable() {
		if (!hasNewChatButton()) {
			return false;
		}
		startNewChat();
		return true;
	}

	/** True when the header shows the new-chat button (debug builds only, {@code NehaChat.ENABLED}). */
	public boolean hasNewChatButton() {
		return isShown(NEW_CHAT, Duration.ofSeconds(3));
	}

	/** New chat → confirm dialog → confirm; waits until the dialog is gone ({@code ChatViewModel.newChat()}). */
	public ChatScreen startNewChat() {
		tap(NEW_CHAT);
		visible(CLOSE_DIALOG_TITLE);
		tap(CLOSE_CONFIRM);
		waitGone(CLOSE_CONFIRM);
		return this;
	}

	/** User or bot bubbles whose whole text is {@code text}, e.g. a sent canned keyword. */
	public int bubbleCount(String text) {
		return (int) all(BUBBLE_TEXT).stream().filter(e -> text.equals(e.getText())).count();
	}

	public boolean showsHomeGreeting() {
		return isShown(HOME_GREETING, Duration.ofSeconds(10));
	}

	/** Back, then confirms "close chat"; returns to Home. */
	public HomeScreen close() {
		closeChat();
		return new HomeScreen().waitLoaded();
	}

	/** Back, then confirms "close chat" and waits until the dialog is gone; the caller waits for the screen behind. */
	public void closeChat() {
		back();
		confirmClose();
	}

	/** Header back arrow ({@code backButton}), then confirms "close chat"; returns to Home. */
	public HomeScreen closeWithBackButton() {
		tap(BACK_BUTTON);
		confirmClose();
		return new HomeScreen().waitLoaded();
	}

	/**
	 * Back (keyboard hidden first, or Back would only close it), then "No" on the close-chat dialog; waits until the
	 * dialog is gone. The chat stays open ({@code ChatFragment.kt:436-450}).
	 */
	public ChatScreen answerNoToClose() {
		hideKeyboard();
		back();
		visible(CLOSE_DIALOG_TITLE);
		tap(DIALOG_NEGATIVE);
		waitGone(DIALOG_NEGATIVE);
		return this;
	}

	/** New chat, then "Cancel" on its confirm dialog; waits until the dialog is gone ({@code ChatFragment.kt:295-308}). */
	public ChatScreen cancelNewChat() {
		tap(NEW_CHAT);
		visible(CLOSE_DIALOG_TITLE);
		tap(DIALOG_NEGATIVE);
		waitGone(DIALOG_NEGATIVE);
		return this;
	}

	/** True while the chat list shows and no Neha confirm dialog is open. */
	public boolean isOpenWithoutDialog() {
		return isShown(MESSAGES, Duration.ofSeconds(5)) && !isPresent(DIALOG_NEGATIVE);
	}

	private void confirmClose() {
		visible(CLOSE_DIALOG_TITLE);
		tap(CLOSE_CONFIRM);
		waitGone(CLOSE_CONFIRM);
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
		if (!CANNED_KEYWORDS.contains(keyword.toLowerCase(Locale.ROOT))) {
			throw new IllegalArgumentException("Not a canned keyword: " + keyword + " (allowed: " + CANNED_KEYWORDS + ")");
		}
		type(MESSAGE_INPUT, keyword);
		tap(SEND);
		waitFor().until(d -> !keyword.equals(visible(MESSAGE_INPUT).getText().trim()));
		waitFor().until(d -> d.findElements(BUBBLE_TEXT).stream().anyMatch(e -> keyword.equals(e.getText())));
	}

	/** Link cards on screen; count before sending, so history cannot satisfy {@link #awaitLinkCardAbove}. */
	public int linkCardCount() {
		return all(LINK_CARD).size();
	}

	/** Waits for more than {@code before} link cards, then returns the label of the newest one (the last shown). */
	public String awaitLinkCardAbove(int before) {
		waitFor(REPLY_TIMEOUT).withMessage("No new link card after the keyword").until(d -> linkCardCount() > before);
		return lastOf(LINK_LABEL).getText();
	}

	/** Taps the newest link card (CTA: the Refer &amp; earn page for the "refer" keyword) and waits for that screen. */
	public ReferScreen openReferLinkCard() {
		lastOf(LINK_CARD).click();
		return new ReferScreen().waitLoaded();
	}

	/** Taps the newest link card (CTA {@code https://bizup.app/my-profile/settings} for "setting") and waits for Settings. */
	public SettingsScreen openSettingsLinkCard() {
		lastOf(LINK_CARD).click();
		return new SettingsScreen().waitLoaded();
	}

	/** Taps the newest link card (CTA {@code https://bizup.app/my-profile} for "profile") and waits for Profile. */
	public ProfileScreen openProfileLinkCard() {
		lastOf(LINK_CARD).click();
		return new ProfileScreen().waitLoaded();
	}

	/** Bot blocks on screen whose title ({@code tvBlockTitle}) is exactly {@code title}, e.g. "Aaj ke offers". */
	public int blockCount(String title) {
		return (int) all(BOT_BLOCK).stream().filter(e -> title.equals(e.getText())).count();
	}

	/** Waits up to {@code within} for more than {@code before} blocks titled {@code title}; false if none appears. */
	public boolean waitForBlockAbove(String title, int before, Duration within) {
		try {
			waitFor(within).until(d -> blockCount(title) > before);
			return true;
		} catch (TimeoutException e) {
			return false;
		}
	}

	private WebElement lastOf(By locator) {
		List<WebElement> found = all(locator);
		if (found.isEmpty()) {
			throw new IllegalStateException("Nothing on screen matches " + locator);
		}
		return found.get(found.size() - 1);
	}

	/** Expert cards on screen; count before sending, so history cannot satisfy {@link #showsNewExpertCard}. */
	public int expertCardCount() {
		return all(EXPERT_NAME).size();
	}

	/** True when a new expert card (more than {@code before}) shows with its name and both action buttons (nothing is tapped). */
	public boolean showsNewExpertCard(int before) {
		try {
			waitFor(REPLY_TIMEOUT).until(d -> expertCardCount() > before);
		} catch (TimeoutException e) {
			return false;
		}
		return isShown(EXPERT_PRIMARY, Duration.ofSeconds(3)) && isShown(EXPERT_SECONDARY, Duration.ofSeconds(3));
	}

	/**
	 * Taps the expert card's "Call me" action. Refuses (throws without tapping) when the secondary action is not
	 * "Call me": in a video-call window the buttons are video call and WhatsApp, which must never be tapped.
	 */
	public void tapExpertCallMe() {
		String label = lastOf(EXPERT_SECONDARY_LABEL).getText().trim();
		if (!CALL_ME_LABEL.equals(label)) {
			throw new IllegalStateException("Expert card's second action reads '" + label + "', not '" + CALL_ME_LABEL
					+ "'; not tapping (video call / WhatsApp actions are off limits)");
		}
		lastOf(EXPERT_SECONDARY).click();
	}

	/** Callback replies on screen; count before tapping Call me, so history cannot satisfy {@link #showsCallbackReplyAbove}. */
	public int callbackReplyCount() {
		return all(CALLBACK_REPLY).size();
	}

	/** True once a new local "expert will call you" reply (more than {@code before}) shows. */
	public boolean showsCallbackReplyAbove(int before) {
		try {
			waitFor(REPLY_TIMEOUT).until(d -> callbackReplyCount() > before);
			return true;
		} catch (TimeoutException e) {
			return false;
		}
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

	/** True once a bubble (user or bot) whose whole text is {@code text} shows within {@code within}. */
	public boolean showsBubble(String text, Duration within) {
		try {
			waitFor(within).until(d -> d.findElements(BUBBLE_TEXT).stream().anyMatch(e -> text.equals(e.getText())));
			return true;
		} catch (TimeoutException e) {
			return false;
		}
	}

	/** Texts of the user and bot bubbles on screen, for failure messages. */
	public List<String> bubbleTexts() {
		return all(BUBBLE_TEXT).stream().map(WebElement::getText).toList();
	}

	/** Labels of the quick-reply chips in view, left to right. Waits until the bar shows at least one chip. */
	public List<String> suggestionChips() {
		visible(SUGGESTIONS_BAR);
		waitFor().withMessage("No quick-reply chip in the suggestions bar").until(d -> !all(SUGGESTION_CHIPS).isEmpty());
		return all(SUGGESTION_CHIPS).stream().map(WebElement::getText).toList();
	}

	/** User bubbles on screen; count before sending, so {@link #waitForUserBubbleAbove} only sees new ones. */
	public int userBubbleCount() {
		return all(USER_BUBBLE_TEXT).size();
	}

	/**
	 * Replaces the input with {@code text} and taps Send. Only for input the app must turn away: blank or
	 * whitespace-only ({@code ChatFragment.kt:311-314} sends nothing then), so no text can reach the chatbot backend.
	 */
	public void tapSendWithBlankInput(String text) {
		if (!text.isBlank()) {
			throw new IllegalArgumentException("Only blank input may be sent this way, got '" + text + "'");
		}
		if (text.isEmpty()) {
			visible(MESSAGE_INPUT).clear();
		} else {
			type(MESSAGE_INPUT, text);
		}
		tap(SEND);
	}

	/**
	 * Waits up to {@code within} for more than {@code before} user bubbles; false if none appears in that window. A sent
	 * message is added to the list synchronously on Send ({@code ChatViewModel.kt:117-121}), so a short window is enough.
	 */
	public boolean waitForUserBubbleAbove(int before, Duration within) {
		try {
			waitFor(within).until(d -> userBubbleCount() > before);
			return true;
		} catch (TimeoutException e) {
			return false;
		}
	}

	/** Line under the expert's name: the expert's title in expert hours, the calling hours outside them. */
	private static final By EXPERT_TITLE = id("tvExpertTitle");
	/** "Online" badge of the expert card; gone outside expert hours ({@code ChatAdapter.kt:538-544}). */
	private static final By EXPERT_ONLINE = id("tvExpertOnline");
	private static final By EXPERT_PRIMARY_LABEL = id("tvExpertPrimary");
	/** {@code @string/neha_video_call}; defined only in the default {@code values}. NEVER tapped. */
	private static final String VIDEO_CALL_LABEL = "Video call shuru karein";

	/** What the expert card shows (read only). */
	public record ExpertCard(boolean online, String title, boolean videoCallAction) {
	}

	/**
	 * Reads the expert card; call after {@link #showsNewExpertCard} in a fresh chat, so it is the only one. The video
	 * call, when offered, is the primary action ({@code ChatAdapter.kt:551-558}).
	 */
	public ExpertCard expertCard() {
		return new ExpertCard(isPresent(EXPERT_ONLINE), textOf(EXPERT_TITLE).trim(),
				VIDEO_CALL_LABEL.equals(textOf(EXPERT_PRIMARY_LABEL).trim()));
	}

	/** The app's expert hours, Mon-Sat 10:00-18:59 ({@code ChatSource.isExpertHours}, {@code MainActivity.isInTime}). */
	public static boolean withinExpertHours(LocalDateTime time) {
		return time.getDayOfWeek() != DayOfWeek.SUNDAY && time.getHour() >= 10 && time.getHour() <= 18;
	}
}
