package com.navo.qa.screens;

import java.time.Duration;

import org.openqa.selenium.By;

import com.navo.qa.core.BaseScreen;

/**
 * Story viewer ({@code StoriesFragment}, {@code stories_fragment}): a horizontal pager of collection stories, each a
 * {@code StoryItemFragment} ({@code fragment_story_item}) with progress bars on top and a video ({@code playerView})
 * or an image ({@code imageView}). The pager id {@code view_pager_stories} is shared with TV, so the landmark is the
 * story progress bar row, which only this layout has.
 */
public class StoriesScreen extends BaseScreen {

	static final By LANDMARK = id("progressContainer");
	private static final By VIDEO = descendant("view_pager_stories", "playerView");
	private static final By IMAGE = descendant("view_pager_stories", "imageView");

	public StoriesScreen waitLoaded() {
		visible(LANDMARK);
		return this;
	}

	/** True when the current story shows its video or its image. */
	public boolean showsStoryMedia() {
		return waitForAny(Duration.ofSeconds(15), VIDEO, IMAGE).isPresent();
	}
}
