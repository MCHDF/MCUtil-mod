package io.github.mchdf.mcutil.client.hud;

import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;

/**
 * Writes on a canvas that has {@code scale} pixels to a GUI pixel, as many as the screen has. The design's letters
 * are finer than the GUI's grid, two of their pixels to three screen pixels, and only this way do they stay sharp.
 * Places are in GUI pixels, {@code middle} the height of the middle of the digits.
 */
record Print(Pixels on, int scale) {
	/** The digits of {@link PixelFont#NORMAL} and {@link PixelFont#BOLD} are this high. */
	private static final int DIGITS = 11;

	/** The screen pixels to one pixel of an ordinary letter. */
	int dot() {
		return Math.max(1, Math.round(scale * 2 / 3f));
	}

	/** The same for the big number. */
	int bigDot() {
		return Math.max(1, Math.round(scale * 4 / 3f));
	}

	void centered(PixelFont font, String text, double x, double middle, int dot, int color) {
		write(font, text, (int) Math.round(x * scale - font.width(text) * dot / 2.0), middle, dot, color);
	}

	void right(PixelFont font, String text, double x, double middle, int color) {
		write(font, text, (int) Math.round(x * scale) - font.width(text) * dot(), middle, dot(), color);
	}

	/** Writes from the screen pixel {@code x} on, with a shadow, and returns where the text ends. */
	int write(PixelFont font, String text, int x, double middle, int dot, int color) {
		int base = base(middle, dot, DIGITS);
		on.text(font, text, x + scale, base + scale, dot, Colors.INK);
		return on.text(font, text, x, base, dot, color);
	}

	/** The line, in screen pixels, that letters of this height stand on to have their middle there. */
	int base(double middle, int dot, int height) {
		return (int) Math.round(middle * scale + height * dot / 2.0);
	}
}
