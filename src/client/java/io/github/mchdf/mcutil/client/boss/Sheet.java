package io.github.mchdf.mcutil.client.boss;

import static io.github.mchdf.mcutil.client.boss.Noise.floor;
import static io.github.mchdf.mcutil.client.boss.Noise.round;

import io.github.mchdf.mcutil.client.pixel.Pixels;
import java.util.Arrays;

/**
 * The paper a boss bar is painted on. Unlike on {@link Pixels}, a pixel is either empty or solid: a faint one
 * mixes with what is there already and stands on its own where there is nothing, so sparks never turn murky.
 *
 * <p>Coordinates are those of the design, in which the bar is 280 wide; left of 0 there is a margin for wide
 * heads. Broken coordinates are rounded down.
 */
final class Sheet {
	/** The bar without the margin. */
	static final int REACH = 280;
	static final int MARGIN = 30;
	static final int WIDTH = REACH + MARGIN;
	static final int HEIGHT = 80;

	/** The trough the health lies in: {@code LEFT} to {@code RIGHT}, {@code TOP} to {@code BOTTOM}. */
	static final int LEFT = 48;
	static final int RIGHT = 256;
	static final int SPAN = RIGHT - LEFT;
	static final int TOP = 26;
	static final int DEPTH = 10;
	static final int BOTTOM = TOP + DEPTH;
	static final int MIDDLE = TOP + DEPTH / 2;

	private static final int SOLID = 0xFF000000;

	/** Row by row; 0 is empty, anything else is solid. */
	final int[] argb;
	private final int[] spare = new int[WIDTH * HEIGHT];

	/** What {@link #rails} calls for every pixel: {@code row} counts outwards from the trough. */
	interface Rail {
		void paint(int x, int y, int row, boolean above);
	}

	/** What {@link #scatter} calls for every pixel that was there. */
	interface Scatter {
		void move(int x, int y, int rgb);
	}

	interface Recolor {
		int of(int x, int y, int rgb);
	}

	/** Paints on this canvas, which has to be {@link #WIDTH} by {@link #HEIGHT}. */
	Sheet(Pixels canvas) {
		argb = canvas.argb;
	}

	void clear() {
		Arrays.fill(argb, 0);
	}

	/** Where a pixel is in {@link #argb}, -1 outside. */
	static int index(int x, int y) {
		return x < -MARGIN || y < 0 || x >= REACH || y >= HEIGHT ? -1 : y * WIDTH + x + MARGIN;
	}

	/** The pixel with its alpha, 0 where it is empty or outside. */
	int get(int x, int y) {
		int at = index(x, y);
		return at < 0 ? 0 : argb[at];
	}

	void dot(int x, int y, int rgb) {
		int at = index(x, y);
		if (at >= 0) {
			argb[at] = SOLID | rgb;
		}
	}

	void dot(double x, double y, int rgb) {
		dot(floor(x), floor(y), rgb);
	}

	void dot(double x, double y, int rgb, double strength) {
		int at = index(floor(x), floor(y));
		if (at >= 0) {
			argb[at] = SOLID | (strength >= 1 || argb[at] == 0 ? rgb : Tint.mix(argb[at], rgb, Math.max(0, strength)));
		}
	}

	void erase(int x, int y) {
		int at = index(x, y);
		if (at >= 0) {
			argb[at] = 0;
		}
	}

	void box(int x, int y, int w, int h, int rgb) {
		for (int j = 0; j < h; j++) {
			for (int i = 0; i < w; i++) {
				dot(x + i, y + j, rgb);
			}
		}
	}

	void box(double x, double y, int w, int h, int rgb) {
		box(floor(x), floor(y), w, h, rgb);
	}

	void line(double x, double y, double u, double v, int rgb) {
		line(x, y, u, v, rgb, 1);
	}

	/** A line with both ends, {@code thick} pixels high. */
	void line(double x, double y, double u, double v, int rgb, int thick) {
		double steps = Math.ceil(Math.max(Math.max(Math.abs(u - x), Math.abs(v - y)), 1));
		for (int k = 0; k <= steps; k++) {
			for (int q = 0; q < thick; q++) {
				dot(round(x + (u - x) * k / steps), round(y + (v - y) * k / steps) + q, rgb);
			}
		}
	}

	/** The rows right above and below the trough, {@code depth} on each side. */
	void rails(int depth, int from, int to, Rail rail) {
		for (int x = from; x < to; x++) {
			for (int row = 0; row < depth; row++) {
				rail.paint(x, TOP - 1 - row, row, true);
				rail.paint(x, BOTTOM + row, row, false);
			}
		}
	}

	/** Gives every pixel there is another colour. */
	void recolor(Recolor to) {
		for (int i = 0; i < argb.length; i++) {
			if (argb[i] != 0) {
				argb[i] = SOLID | to.of(i % WIDTH - MARGIN, i / WIDTH, argb[i] & 0xFFFFFF);
			}
		}
	}

	/** Draws a line of one pixel around everything there is. */
	void outline(int rgb) {
		System.arraycopy(argb, 0, spare, 0, argb.length);
		for (int i = 0; i < argb.length; i++) {
			int x = i % WIDTH;
			if (spare[i] == 0 && (x > 0 && spare[i - 1] != 0 || x < WIDTH - 1 && spare[i + 1] != 0
					|| i >= WIDTH && spare[i - WIDTH] != 0 || i < spare.length - WIDTH && spare[i + WIDTH] != 0)) {
				argb[i] = SOLID | rgb;
			}
		}
	}

	/** Moves the whole picture. */
	void shift(int dx, int dy) {
		if (dx != 0 || dy != 0) {
			scatter((x, y, rgb) -> dot(x + dx, y + dy, rgb));
		}
	}

	/** Takes everything off the paper. The pixels handed back are good until the next change of the whole picture. */
	int[] lift() {
		System.arraycopy(argb, 0, spare, 0, argb.length);
		clear();
		return spare;
	}

	/** Takes everything off the paper and hands it over pixel by pixel, to be put somewhere else or not at all. */
	void scatter(Scatter each) {
		int[] old = lift();
		for (int i = 0; i < old.length; i++) {
			if (old[i] != 0) {
				each.move(i % WIDTH - MARGIN, i / WIDTH, old[i] & 0xFFFFFF);
			}
		}
	}
}
