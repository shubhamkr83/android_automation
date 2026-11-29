package com.navo.qa.core;

import java.awt.image.BufferedImage;

/**
 * Colour checks on element screenshots, for state the app shows only by colour (e.g. the selected category toggle
 * is a dark pill; the app sets no {@code selected} attribute).
 */
public final class Pixels {

	private Pixels() {
	}

	/** Mean perceived brightness (Rec. 601 luma) of every pixel, 0 (black) to 255 (white). */
	public static double meanLuminance(BufferedImage image) {
		long pixels = (long) image.getWidth() * image.getHeight();
		if (pixels == 0) {
			throw new IllegalArgumentException("Empty image");
		}
		double sum = 0;
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				int rgb = image.getRGB(x, y);
				sum += 0.299 * ((rgb >> 16) & 0xFF) + 0.587 * ((rgb >> 8) & 0xFF) + 0.114 * (rgb & 0xFF);
			}
		}
		return sum / pixels;
	}

	/**
	 * Index of the darkest value, or -1 unless it is darker than every other value by at least {@code margin}
	 * (no clear winner).
	 */
	public static int darkestIndex(double[] luminances, double margin) {
		int darkest = -1;
		for (int i = 0; i < luminances.length; i++) {
			if (darkest < 0 || luminances[i] < luminances[darkest]) {
				darkest = i;
			}
		}
		for (int i = 0; i < luminances.length; i++) {
			if (i != darkest && luminances[i] - luminances[darkest] < margin) {
				return -1;
			}
		}
		return darkest;
	}
}
