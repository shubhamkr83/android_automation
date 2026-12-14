package com.navo.qa.core;

import java.time.Duration;

import com.navo.qa.config.Config;

/**
 * One knob for every wait: {@code wait.scale} (default 1.0) multiplies all explicit waits, including the per-call
 * timeouts screens pass to {@link BaseScreen} helpers. Raise it for a slow phone or BrowserStack
 * ({@code -Dwait.scale=1.5}) instead of editing timeouts. Pointer gestures and polling intervals are not scaled.
 */
public final class Waits {

	private Waits() {
	}

	/** The configured factor; fails on a value that is not a positive number. */
	public static double scale() {
		return parseScale(Config.get().value("wait.scale"));
	}

	public static double parseScale(String raw) {
		if (raw == null) {
			return 1.0;
		}
		double s;
		try {
			s = Double.parseDouble(raw.trim());
		} catch (NumberFormatException e) {
			throw new IllegalStateException("wait.scale must be a number, got '" + raw + "'", e);
		}
		if (!(s > 0) || Double.isInfinite(s)) {
			throw new IllegalStateException("wait.scale must be a positive number, got '" + raw + "'");
		}
		return s;
	}

	public static Duration scaled(Duration d) {
		return scaled(d, scale());
	}

	public static Duration scaled(Duration d, double scale) {
		return scale == 1.0 ? d : Duration.ofNanos(Math.round(d.toNanos() * scale));
	}

	/** {@code System.nanoTime()} deadline for a wait of {@code d}, scaled. Pair with {@link BaseScreen#waitForAnyUntil}. */
	public static long deadline(Duration d) {
		return System.nanoTime() + scaled(d).toNanos();
	}
}
