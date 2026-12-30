package io.github.mchdf.mcutil.client.relic;

import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;

/** The few words a relic writes over the world, with the design's hard shadow. */
final class Caption {
	private static final int SHADOW = 0xFF150B0F;
	/** From the middle of a line down to where it stands. */
	private static final int HALF = 4;

	private Caption() {
	}

	/** Writes with the middle of the text at x, y. */
	static void write(Pixels px, PixelFont font, String text, double x, double y, int color) {
		int left = (int) Math.round(x);
		int line = (int) Math.round(y) + HALF;
		px.centered(font, text, left + 1, line + 1, SHADOW);
		px.centered(font, text, left, line, color);
	}
}
