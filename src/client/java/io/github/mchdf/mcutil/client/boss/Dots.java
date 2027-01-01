package io.github.mchdf.mcutil.client.boss;

import static io.github.mchdf.mcutil.client.boss.Noise.floor;
import static io.github.mchdf.mcutil.client.boss.Sheet.HEIGHT;
import static io.github.mchdf.mcutil.client.boss.Sheet.MARGIN;
import static io.github.mchdf.mcutil.client.boss.Sheet.WIDTH;

import java.util.Arrays;

/**
 * Paper for a bar in a few fixed colours. A pixel is the number of its colour, and nothing is ever mixed: what is faint is
 * dotted, always in the same places. Coordinates are those of the {@link Sheet} the finished picture is put on.
 */
final class Dots {
	static final int EMPTY = -1;
	/** In which order the pixels of every four by four are set while something grows stronger. */
	private static final int[] ORDER = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};

	/** Row by row, as in {@link Sheet#argb}. */
	final byte[] px = new byte[WIDTH * HEIGHT];
	private final byte[] spare = new byte[px.length];

	/** How strong something has to be to show at this pixel, between 0 and 1. */
	static double grain(int x, int y) {
		return (ORDER[(y & 3) * 4 + (x & 3)] + .5) / 16;
	}

	void clear() {
		Arrays.fill(px, (byte) EMPTY);
	}

	/** The number at this pixel, {@link #EMPTY} also outside. */
	int get(int x, int y) {
		int at = Sheet.index(x, y);
		return at < 0 ? EMPTY : px[at];
	}

	void dot(int x, int y, int color) {
		int at = Sheet.index(x, y);
		if (at >= 0) {
			px[at] = (byte) color;
		}
	}

	void dot(double x, double y, int color) {
		dot(floor(x), floor(y), color);
	}

	/** Something faint: of many such pixels only the share {@code strength} is set. */
	void dot(double x, double y, int color, double strength) {
		int i = floor(x);
		int j = floor(y);
		if (grain(i, j) < strength) {
			dot(i, j, color);
		}
	}

	void box(double x, double y, double w, double h, int color) {
		for (int j = 0; j < h; j++) {
			for (int i = 0; i < w; i++) {
				dot(x + i, y + j, color);
			}
		}
	}

	/** A cross of four pixels around one that stays as it is. */
	void cross(double x, double y, int color) {
		dot(x - 1, y, color);
		dot(x + 1, y, color);
		dot(x, y - 1, color);
		dot(x, y + 1, color);
	}

	/** Draws a line of one pixel around everything there is. */
	void outline(int color) {
		System.arraycopy(px, 0, spare, 0, px.length);
		for (int i = 0; i < px.length; i++) {
			if (spare[i] < 0 && beside(spare, i)) {
				px[i] = (byte) color;
			}
		}
	}

	/** Puts down what is drawn on another paper, with a line of the darkest colour around it. */
	void lay(Dots other) {
		for (int i = 0; i < px.length; i++) {
			if (other.px[i] >= 0) {
				px[i] = other.px[i];
			} else if (beside(other.px, i)) {
				px[i] = 0;
			}
		}
	}

	private static boolean beside(byte[] px, int i) {
		int x = i % WIDTH;
		return x > 0 && px[i - 1] >= 0 || x < WIDTH - 1 && px[i + 1] >= 0 || i >= WIDTH && px[i - WIDTH] >= 0
				|| i < px.length - WIDTH && px[i + WIDTH] >= 0;
	}

	/** Takes everything off the paper. The pixels handed back are good until the next change of the whole picture. */
	byte[] lift() {
		System.arraycopy(px, 0, spare, 0, px.length);
		clear();
		return spare;
	}

	/** Moves the whole picture. */
	void shift(int dx, int dy) {
		if (dx == 0 && dy == 0) {
			return;
		}
		byte[] old = lift();
		for (int i = 0; i < old.length; i++) {
			if (old[i] >= 0) {
				dot(i % WIDTH - MARGIN + dx, i / WIDTH + dy, old[i]);
			}
		}
	}
}
