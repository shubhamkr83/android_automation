package com.navo.qa.screens;

import java.time.Duration;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

/** Home tab ({@code HomePageFragment} inside {@code MainActivity}). */
public class HomeScreen extends BaseScreen {

	static final By FEED = id("rvHome");
	private static final By SEARCH = id("ivSearch");
	private static final By PROFILE = id("ivProfile");

	public HomeScreen waitLoaded() {
		visible(FEED);
		return this;
	}

	/**
	 * Waits for Home after login or launch, clearing dialogs that can cover it on first load (POST_NOTIFICATIONS
	 * prompt on Android 13+, optional update dialog). Fails if Home does not appear within {@code within}.
	 */
	public HomeScreen waitLoadedAcceptingPrompts(Duration within) {
		long deadline = System.nanoTime() + within.toNanos();
		SystemDialogs dialogs = new SystemDialogs();
		while (System.nanoTime() < deadline) {
			Duration left = Duration.ofNanos(deadline - System.nanoTime());
			By seen = waitForAny(left, withBlockers(FEED)).orElse(null);
			if (seen == null) {
				break;
			}
			if (seen == FEED) {
				return this;
			}
			dialogs.handle(seen);
		}
		throw new IllegalStateException("Home did not load within " + within.getSeconds() + "s");
	}

	static By[] withBlockers(By... targets) {
		By[] all = java.util.Arrays.copyOf(targets, targets.length + SystemDialogs.BLOCKERS.length);
		System.arraycopy(SystemDialogs.BLOCKERS, 0, all, targets.length, SystemDialogs.BLOCKERS.length);
		return all;
	}

	public boolean isLoaded(Duration within) {
		return isShown(FEED, within);
	}

	public boolean hasSearch() {
		return isShown(SEARCH, Duration.ofSeconds(5));
	}

	public boolean hasProfile() {
		return isShown(PROFILE, Duration.ofSeconds(5));
	}

	public BottomNav bottomNav() {
		return new BottomNav();
	}

	public ProfileScreen openProfile() {
		tap(PROFILE);
		return new ProfileScreen().waitLoaded();
	}
}
