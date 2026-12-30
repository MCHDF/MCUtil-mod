package io.github.mchdf.mcutil.client.info;

import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;

/** The name of the room the player is in, on a dark plate right under the map. Measured in pixels of the screen. */
public record RoomName(String text, int scale) {
	public int width() {
		return PixelFont.NORMAL.width(text) * Fine.letter(scale) + 8 * scale;
	}

	public int height() {
		return 15 * Fine.letter(scale) + scale;
	}

	public void paint(Pixels on) {
		int letter = Fine.letter(scale);
		on.fill(0, 0, width(), height(), Colors.INK);
		on.text(PixelFont.NORMAL, text, 4 * scale, 25 * letter / 2, letter, Colors.TEXT);
	}
}
