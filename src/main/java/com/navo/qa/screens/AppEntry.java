package com.navo.qa.screens;

import java.time.Duration;
import java.util.Optional;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

/** Works out where the app landed after launch: logged in (Home) or logged out (language picker). */
public class AppEntry extends BaseScreen {

	public enum Landing {
		HOME, LANGUAGE
	}

	/** Splash takes about a second; Home can be covered by a permission prompt, which is accepted here. */
	public Optional<Landing> detect(Duration within) {
		long deadline = System.nanoTime() + within.toNanos();
		while (System.nanoTime() < deadline) {
			Duration left = Duration.ofNanos(deadline - System.nanoTime());
			By seen = waitForAny(left, HomeScreen.FEED, LanguageScreen.TITLE, SystemDialogs.PERMISSION_ALLOW)
					.orElse(null);
			if (seen == null) {
				break;
			}
			if (seen == HomeScreen.FEED) {
				return Optional.of(Landing.HOME);
			}
			if (seen == LanguageScreen.TITLE) {
				return Optional.of(Landing.LANGUAGE);
			}
			new SystemDialogs().allowPermissionIfShown(Duration.ofSeconds(2));
		}
		return Optional.empty();
	}
}
