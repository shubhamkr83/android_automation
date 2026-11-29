package com.navo.qa.unit;

import static org.testng.Assert.assertEquals;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import org.testng.annotations.Test;

import com.navo.qa.core.Pixels;

public class PixelsTest {

	private static BufferedImage filled(Color color) {
		BufferedImage img = new BufferedImage(4, 2, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = img.createGraphics();
		g.setColor(color);
		g.fillRect(0, 0, 4, 2);
		g.dispose();
		return img;
	}

	@Test
	public void luminanceOfBlackAndWhite() {
		assertEquals(Pixels.meanLuminance(filled(Color.BLACK)), 0.0, 0.01);
		assertEquals(Pixels.meanLuminance(filled(Color.WHITE)), 255.0, 0.01);
	}

	@Test
	public void selectedAndUnselectedToggleColoursAreToldApart() {
		// The app's selected (#2D2D2E) and unselected (#EFF1F5) toggle backgrounds.
		double selected = Pixels.meanLuminance(filled(new Color(0x2D, 0x2D, 0x2E)));
		double unselected = Pixels.meanLuminance(filled(new Color(0xEF, 0xF1, 0xF5)));
		assertEquals(Pixels.darkestIndex(new double[] { unselected, selected, unselected }, 40), 1);
	}

	@Test
	public void noClearDarkestGivesMinusOne() {
		assertEquals(Pixels.darkestIndex(new double[] { 200, 190, 210 }, 40), -1);
		assertEquals(Pixels.darkestIndex(new double[] { 200, 50, 60 }, 40), -1);
		assertEquals(Pixels.darkestIndex(new double[] { 200, 50, 210 }, 40), 1);
	}
}
