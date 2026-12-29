package io.github.mchdf.mcutil.client.info;

import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;

/**
 * A line of small letters on the card, around the middle of the screen and the row {@code middle}, which shows up
 * {@code from} seconds into the play. Its size is in pixels of the screen, {@code scale} of them to a GUI pixel.
 */
public record CardLine(String text, int middle, int color, double from) {
	public int width(int scale) {
		return PixelFont.NORMAL.width(text) * Fine.letter(scale) + scale * 2;
	}

	public int height(int scale) {
		return 14 * Fine.letter(scale) + scale;
	}

	/** The letters with a shadow to the lower right. */
	public void paint(Pixels on, int scale) {
		int letter = Fine.letter(scale);
		int x = scale;
		int y = 12 * letter;
		int[][] around = {{scale, scale}, {0, scale}, {scale, 0}, {-letter, 0}, {0, -letter}};
		for (int[] by : around) {
			on.text(PixelFont.NORMAL, text, x + by[0], y + by[1], letter, Colors.INK);
		}
		on.text(PixelFont.NORMAL, text, x, y, letter, color);
	}
}
