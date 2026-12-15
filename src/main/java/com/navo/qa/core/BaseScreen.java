package com.navo.qa.core;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.openqa.selenium.By;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.interactions.PointerInput;
import org.openqa.selenium.interactions.Sequence;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import com.navo.qa.config.Config;
import com.navo.qa.driver.DriverManager;

import io.appium.java_client.AppiumBy;
import io.appium.java_client.android.AndroidDriver;
import io.appium.java_client.android.nativekey.AndroidKey;
import io.appium.java_client.android.nativekey.KeyEvent;

/**
 * Base for every screen object.
 *
 * <p>Rules for screens built on this:
 * <ul>
 *   <li>Locators live only in screen classes, as {@code By} fields built with {@link #id(String)}.</li>
 *   <li>No {@code Thread.sleep}: wait for a condition with the helpers below.</li>
 *   <li>No catch-and-log: let failures throw so the test fails with a real cause.</li>
 *   <li>Screens extend this class directly, never each other. An action that navigates returns the next screen.</li>
 * </ul>
 */
public abstract class BaseScreen {

	protected final Logger log = LogManager.getLogger(getClass());
	protected final AndroidDriver driver;
	private final Duration timeout;

	protected BaseScreen() {
		this(DriverManager.getDriver());
	}

	protected BaseScreen(AndroidDriver driver) {
		this.driver = driver;
		this.timeout = Duration.ofSeconds(Config.get().getInt("wait.explicit.seconds", 20));
	}

	// ---- Locators ----

	/** Resource-id locator for an app view, e.g. {@code id("mbContinue")}. Works for debug and release packages. */
	protected static By id(String resourceName) {
		return idOf(resourceName);
	}

	/** Same as {@link #id(String)}, usable as a method reference (e.g. {@code map(BaseScreen::idOf)}). */
	public static By idOf(String resourceName) {
		return By.id(Config.get().appPackage() + ":id/" + resourceName);
	}

	protected static By text(String visibleText) {
		return AppiumBy.androidUIAutomator("new UiSelector().text(\"" + escape(visibleText) + "\")");
	}

	protected static By textContains(String part) {
		return AppiumBy.androidUIAutomator("new UiSelector().textContains(\"" + escape(part) + "\")");
	}

	/** Views with id {@code childId} anywhere inside the view with id {@code parentId}, e.g. items of one list. */
	protected static By descendant(String parentId, String childId) {
		return By.xpath("//*[@resource-id='" + rid(parentId) + "']//*[@resource-id='" + rid(childId) + "']");
	}

	/** Direct children with id {@code childId} of the view with id {@code parentId}, e.g. one item type of a list. */
	protected static By child(String parentId, String childId) {
		return By.xpath("//*[@resource-id='" + rid(parentId) + "']/*[@resource-id='" + rid(childId) + "']");
	}

	/** Every direct child of the view with id {@code parentId}, e.g. any item of a list. */
	protected static By children(String parentId) {
		return By.xpath("//*[@resource-id='" + rid(parentId) + "']/*");
	}

	protected static String rid(String resourceName) {
		return Config.get().appPackage() + ":id/" + resourceName;
	}

	protected static By accessibilityId(String contentDesc) {
		return AppiumBy.accessibilityId(contentDesc);
	}

	// ---- Waits ----

	protected WebDriverWait waitFor() {
		return waitFor(timeout);
	}

	/**
	 * Waits ignore stale elements: lists and shimmers re-render while we poll, and a view removed between
	 * findElements and isDisplayed must mean "try again", not fail the test (seen on device in the feed wait).
	 */
	protected WebDriverWait waitFor(Duration custom) {
		return unscaledWait(Waits.scaled(custom));
	}

	private WebDriverWait unscaledWait(Duration custom) {
		WebDriverWait wait = new WebDriverWait(driver, custom);
		wait.ignoring(org.openqa.selenium.StaleElementReferenceException.class);
		return wait;
	}

	protected WebElement visible(By locator) {
		return waitFor().until(ExpectedConditions.visibilityOfElementLocated(locator));
	}

	protected WebElement clickable(By locator) {
		return waitFor().until(ExpectedConditions.elementToBeClickable(locator));
	}

	protected void waitGone(By locator) {
		waitFor().until(ExpectedConditions.invisibilityOfElementLocated(locator));
	}

	/** True if the element becomes visible within {@code within}; false otherwise. For optional UI (dialogs, sheets). */
	protected boolean isShown(By locator, Duration within) {
		try {
			waitFor(within).until(ExpectedConditions.visibilityOfElementLocated(locator));
			return true;
		} catch (TimeoutException e) {
			return false;
		}
	}

	/**
	 * Waits until any one of {@code candidates} is visible and returns it, or empty after {@code within}. Use it where
	 * the app can legitimately land on different screens (e.g. Home vs a system permission dialog).
	 */
	protected Optional<By> waitForAny(Duration within, By... candidates) {
		return waitForAny(waitFor(within), candidates);
	}

	/**
	 * {@link #waitForAny} until a {@link Waits#deadline} (already scaled), for loops that clear dialogs and wait again
	 * for the time left.
	 */
	protected Optional<By> waitForAnyUntil(long deadlineNanos, By... candidates) {
		return waitForAny(unscaledWait(Duration.ofNanos(Math.max(0, deadlineNanos - System.nanoTime()))), candidates);
	}

	private static Optional<By> waitForAny(WebDriverWait wait, By... candidates) {
		try {
			return Optional.of(wait.until(d -> {
				for (By by : candidates) {
					if (d.findElements(by).stream().anyMatch(WebElement::isDisplayed)) {
						return by;
					}
				}
				return null;
			}));
		} catch (TimeoutException e) {
			return Optional.empty();
		}
	}

	/** True if the element disappears (or was never there) within {@code within}; false if it is still visible. */
	protected boolean isGoneWithin(By locator, Duration within) {
		try {
			waitFor(within).until(ExpectedConditions.invisibilityOfElementLocated(locator));
			return true;
		} catch (TimeoutException e) {
			return false;
		}
	}

	/**
	 * True if a node matching {@code locator} exists within {@code within}, displayed or not. For nodes that cannot be
	 * read once found, e.g. UiAutomator2's toast nodes: put the expected text in the locator.
	 */
	protected boolean isPresentWithin(By locator, Duration within) {
		try {
			waitFor(within).until(d -> !d.findElements(locator).isEmpty());
			return true;
		} catch (TimeoutException e) {
			return false;
		}
	}

	/** Immediate check, no waiting. */
	protected boolean isPresent(By locator) {
		return !driver.findElements(locator).isEmpty();
	}

	// ---- Actions ----

	protected void tap(By locator) {
		clickable(locator).click();
	}

	/** Taps the element only if it shows up within {@code within}. Returns whether it tapped. */
	protected boolean tapIfShown(By locator, Duration within) {
		if (isShown(locator, within)) {
			tap(locator);
			return true;
		}
		return false;
	}

	protected void type(By locator, String value) {
		WebElement field = visible(locator);
		field.clear();
		field.sendKeys(value);
	}

	protected String textOf(By locator) {
		return visible(locator).getText();
	}

	protected List<WebElement> all(By locator) {
		return driver.findElements(locator);
	}

	public void back() {
		driver.pressKey(new KeyEvent(AndroidKey.BACK));
	}

	public void hideKeyboard() {
		if (driver.isKeyboardShown()) {
			driver.hideKeyboard();
		}
	}

	// ---- Scrolling and gestures ----

	/** Scrolls the first scrollable container until a view with exactly this text is visible. */
	protected WebElement scrollToText(String visibleText) {
		return driver.findElement(AppiumBy.androidUIAutomator(
				"new UiScrollable(new UiSelector().scrollable(true)).scrollIntoView(new UiSelector().text(\""
						+ escape(visibleText) + "\"))"));
	}

	/** Scrolls the first scrollable container until the view with this resource-id is visible. */
	protected WebElement scrollToId(String resourceName) {
		return driver.findElement(AppiumBy.androidUIAutomator(
				"new UiScrollable(new UiSelector().scrollable(true)).scrollIntoView(new UiSelector().resourceId(\""
						+ escape(rid(resourceName)) + "\"))"));
	}

	/** Taps a screen point; only for a control UiAutomator reports with empty bounds (say why at the call). */
	protected void tapAt(int x, int y) {
		PointerInput finger = new PointerInput(PointerInput.Kind.TOUCH, "finger");
		Sequence tap = new Sequence(finger, 1)
				.addAction(finger.createPointerMove(Duration.ZERO, PointerInput.Origin.viewport(), x, y))
				.addAction(finger.createPointerDown(PointerInput.MouseButton.LEFT.asArg()))
				.addAction(finger.createPointerUp(PointerInput.MouseButton.LEFT.asArg()));
		driver.perform(Collections.singletonList(tap));
	}

	public enum Direction {
		UP, DOWN, LEFT, RIGHT
	}

	/**
	 * Swipes across the screen. {@code DOWN} moves the content down (finger travels top to bottom), e.g. pull to
	 * refresh; {@code UP} scrolls a feed forward.
	 */
	public void swipe(Direction direction) {
		Dimension size = driver.manage().window().getSize();
		int midX = size.width / 2;
		int midY = size.height / 2;
		int fromX = midX, fromY = midY, toX = midX, toY = midY;
		switch (direction) {
		case UP:
			fromY = (int) (size.height * 0.75);
			toY = (int) (size.height * 0.25);
			break;
		case DOWN:
			fromY = (int) (size.height * 0.25);
			toY = (int) (size.height * 0.75);
			break;
		case LEFT:
			fromX = (int) (size.width * 0.85);
			toX = (int) (size.width * 0.15);
			break;
		case RIGHT:
			fromX = (int) (size.width * 0.15);
			toX = (int) (size.width * 0.85);
			break;
		default:
			throw new IllegalArgumentException(String.valueOf(direction));
		}
		PointerInput finger = new PointerInput(PointerInput.Kind.TOUCH, "finger");
		Sequence swipe = new Sequence(finger, 1)
				.addAction(finger.createPointerMove(Duration.ZERO, PointerInput.Origin.viewport(), fromX, fromY))
				.addAction(finger.createPointerDown(PointerInput.MouseButton.LEFT.asArg()))
				.addAction(finger.createPointerMove(Duration.ofMillis(600), PointerInput.Origin.viewport(), toX, toY))
				.addAction(finger.createPointerUp(PointerInput.MouseButton.LEFT.asArg()));
		driver.perform(Collections.singletonList(swipe));
	}

	/**
	 * Scrolls a list forward by about {@code fraction} of its height without a fling: the finger drags slowly from 80%
	 * of the list's height and rests before lifting, so consecutive screens of a list overlap (unlike {@link #swipe}).
	 */
	protected void dragListForward(By list, double fraction) {
		dragList(list, 0.8, 0.8 - fraction);
	}

	/** Mirror of {@link #dragListForward}: scrolls back towards the list's start, dragging down from 20%. */
	protected void dragListBackward(By list, double fraction) {
		dragList(list, 0.2, 0.2 + fraction);
	}

	/**
	 * Horizontal {@link #dragListForward}: scrolls a horizontal strip (e.g. a single-line chip row) towards its end by
	 * about {@code fraction} of its width, dragging left from 80% without a fling.
	 */
	protected void dragRowForward(By row, double fraction) {
		drag(row, true, 0.8, 0.8 - fraction);
	}

	private void dragList(By list, double from, double to) {
		drag(list, false, from, to);
	}

	/** Slow drag inside {@code view} along one axis, from / to as fractions of its height (or width). */
	private void drag(By view, boolean horizontal, double from, double to) {
		Rectangle r = visible(view).getRect();
		int fromX = r.x + r.width / 2, toX = fromX;
		int fromY = r.y + r.height / 2, toY = fromY;
		if (horizontal) {
			fromX = r.x + (int) (r.width * from);
			toX = r.x + (int) (r.width * to);
		} else {
			fromY = r.y + (int) (r.height * from);
			toY = r.y + (int) (r.height * to);
		}
		PointerInput finger = new PointerInput(PointerInput.Kind.TOUCH, "finger");
		Sequence drag = new Sequence(finger, 1)
				.addAction(finger.createPointerMove(Duration.ZERO, PointerInput.Origin.viewport(), fromX, fromY))
				.addAction(finger.createPointerDown(PointerInput.MouseButton.LEFT.asArg()))
				.addAction(finger.createPointerMove(Duration.ofMillis(1200), PointerInput.Origin.viewport(), toX, toY))
				.addAction(finger.createPointerMove(Duration.ofMillis(400), PointerInput.Origin.viewport(), toX, toY))
				.addAction(finger.createPointerUp(PointerInput.MouseButton.LEFT.asArg()));
		driver.perform(Collections.singletonList(drag));
	}

	private static String escape(String s) {
		return s.replace("\\", "\\\\").replace("\"", "\\\"");
	}
}
