package com.navo.qa.screens;

import java.time.Duration;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

/**
 * Visited videos ({@code VisitedVideoFragment}, {@code fragment_visited_video}), opened from Profile's "View all". A
 * video ({@code search_video_item}) opens {@code VideoPageFragment}, the TV pager, at that video.
 */
public class VisitedVideosScreen extends BaseScreen {

	/** Back button that doubles as the title ("Videos Watched", {@code @string/all_your_visited_video}). */
	private static final By TITLE = id("mbback");
	private static final By LIST = id("rvResult");
	private static final By VIDEO = children("rvResult");

	public VisitedVideosScreen waitLoaded() {
		visible(TITLE);
		visible(LIST);
		return this;
	}

	/** True when the list shows a video; the list is fetched after the screen opens, so this waits for it. */
	public boolean hasVideos() {
		return isShown(VIDEO, Duration.ofSeconds(20));
	}

	/** Opens the first video; the TV pager opens at it. */
	public TvScreen openFirstVideo() {
		tap(VIDEO);
		return new TvScreen().waitLoaded();
	}

	/** System back from the TV pager a video opened; waits for this list again. */
	public VisitedVideosScreen backFromTv() {
		back();
		return waitLoaded();
	}

	/** Leaves with the title back button; Profile shows again. */
	public ProfileScreen leave() {
		tap(TITLE);
		return new ProfileScreen().waitContent();
	}
}
