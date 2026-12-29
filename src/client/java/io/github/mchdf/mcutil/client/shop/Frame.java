package io.github.mchdf.mcutil.client.shop;

/**
 * How the window lies on the screen. It was designed as 480 by 270 pixels that fill the screen. Each of them is a
 * whole number of screen pixels where that leaves the window large enough, and what is left over around it goes to
 * more of the wall. Letters are finer: two of their pixels take the place of three.
 *
 * @param scale  screen pixels to one of the window's
 * @param letter screen pixels to one of a letter's
 * @param left   where the window begins, in screen pixels, as {@code top}
 */
public record Frame(int screenWidth, int screenHeight, double scale, int letter, int left, int top) {
	static final int WIDTH = 480;
	static final int HEIGHT = 270;
	/** The largest letters, as a part of {@link #scale}, that still fit their places. */
	private static final double LARGEST_LETTER = .76;

	public static Frame fit(int screenWidth, int screenHeight) {
		double fit = Math.min((double) screenWidth / WIDTH, (double) screenHeight / HEIGHT);
		double whole = Math.floor(fit);
		double scale = Math.max(.25, whole >= 3 ? whole : fit);
		return new Frame(screenWidth, screenHeight, scale, Math.max(1, (int) (scale * LARGEST_LETTER)),
				(int) Math.round((screenWidth - WIDTH * scale) / 2), (int) Math.round((screenHeight - HEIGHT * scale) / 2));
	}

	int x(double x) {
		return left + (int) Math.round(x * scale);
	}

	int y(double y) {
		return top + (int) Math.round(y * scale);
	}

	/** A length in screen pixels. */
	int size(double length) {
		return (int) Math.round(length * scale);
	}

	/** The window's own x of a place on the screen. */
	double fromX(double screenX) {
		return (screenX - left) / scale;
	}

	double fromY(double screenY) {
		return (screenY - top) / scale;
	}

	/** The first column of the window's pixels that is on the screen, 0 or less. */
	int firstX() {
		return Math.min(0, (int) Math.floor(-left / scale));
	}

	int firstY() {
		return Math.min(0, (int) Math.floor(-top / scale));
	}

	/** One past the last column on the screen. */
	int endX() {
		return Math.max(WIDTH, (int) Math.ceil((screenWidth - left) / scale));
	}

	int endY() {
		return Math.max(HEIGHT, (int) Math.ceil((screenHeight - top) / scale));
	}
}
