package io.github.mchdf.mcutil.client.info;

import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;

/** Small letters in pixels of the screen instead of the GUI: two thirds as large, as far as the GUI scale lets them. */
final class Fine {
	private Fine() {
	}

	/** How many pixels of the screen make one of the letters' pixels. */
	static int letter(int scale) {
		return Math.max(1, Math.round(scale * 2 / 3f));
	}

	/** Text with a dark edge all around, standing on the line {@code y}. Returns where it ends. */
	static int text(Pixels on, PixelFont font, String text, int x, int y, int letter, int color) {
		for (int dy = -1; dy <= 1; dy++) {
			for (int dx = -1; dx <= 1; dx++) {
				if (dx != 0 || dy != 0) {
					on.text(font, text, x + dx * letter, y + dy * letter, letter, Colors.INK);
				}
			}
		}
		return on.text(font, text, x, y, letter, color);
	}

	/** Multiplies the colours of everything drawn so far. */
	static void brighten(Pixels on, double by) {
		for (int i = 0; i < on.argb.length; i++) {
			int color = on.argb[i];
			if (color >>> 24 != 0) {
				on.argb[i] = color & 0xFF000000 | channel(color >> 16, by) << 16 | channel(color >> 8, by) << 8 | channel(color, by);
			}
		}
	}

	private static int channel(int value, double by) {
		return Math.min(255, (int) Math.round((value & 0xFF) * by));
	}
}
