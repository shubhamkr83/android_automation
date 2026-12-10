package com.navo.qa.unit;

import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.util.Arrays;

import org.testng.annotations.Test;

import com.navo.qa.screens.SystemDialogs;

/** The server-sent campaign popup is cleared like other blockers, and only by its dismiss button. */
public class CampaignPopupTest {

	@Test
	public void campaignDismissIsAKnownBlocker() {
		assertTrue(Arrays.asList(SystemDialogs.BLOCKERS).contains(SystemDialogs.CAMPAIGN_DISMISS));
		assertTrue(SystemDialogs.isBlocker(SystemDialogs.CAMPAIGN_DISMISS));
	}

	@Test
	public void matchesDismissButtonOnly() {
		String xpath = SystemDialogs.CAMPAIGN_DISMISS.toString();
		assertTrue(xpath.contains("'हटाएं'"), xpath); // "हटाएं" = dismiss
		// Never the app's own cart "Remove" button, never "लाइव देखें" (watch live).
		assertFalse(xpath.contains("Remove"), xpath);
		assertFalse(xpath.contains("लाइव"), xpath);
	}
}
