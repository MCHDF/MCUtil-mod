package io.github.mchdf.mcutil.client.hud;

import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import java.util.List;

/** A short notice above the wave line: the server's action bar in the HUD's letters, each part in its own colour. */
public record Note(List<Part> parts) {
	/** The height of its canvas in GUI pixels, and that of the middle of the letters on it. */
	public static final int HEIGHT = 14;
	private static final double MIDDLE = 5.667;

	public record Part(String text, int color) {
	}

	/** How wide its canvas has to be, in GUI pixels: the text and room for its shadow. */
	public int width(int scale) {
		return length(new Print(null, scale)) / scale + 3;
	}

	private int length(Print print) {
		int length = 0;
		for (Part part : parts) {
			length += PixelFont.NORMAL.width(part.text) * print.dot();
		}
		return length;
	}

	/** Paints it on a canvas {@code scale} times as large as its size in GUI pixels. */
	public void paint(Pixels on, int scale) {
		Print print = new Print(on, scale);
		int x = on.width / 2 - length(print) / 2;
		for (Part part : parts) {
			x = print.write(PixelFont.NORMAL, part.text, x, MIDDLE, print.dot(), part.color);
		}
	}
}
