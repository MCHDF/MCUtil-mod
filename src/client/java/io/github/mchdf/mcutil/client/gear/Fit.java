package io.github.mchdf.mcutil.client.gear;

/**
 * How large the window is on this screen and where it begins, all in screen pixels. It is designed as 480 by 270
 * units; {@code unit} is the size of one of them and {@code dot} that of one pixel of a letter, which is finer.
 * Letters always get whole screen pixels, so they stay sharp even where the units have to give way.
 */
record Fit(double unit, int dot, int left, int top) {
	static final int WIDTH = 480;
	static final int HEIGHT = 270;
	/** Below this the letters would be too small to read, whatever GUI scale the player likes. */
	private static final int SMALLEST = 3;

	/** Fits the window into a screen of this size: as large as the GUI scale asks for, or as there is room. */
	static Fit of(int width, int height, int guiScale) {
		double room = Math.min((double) width / WIDTH, (double) height / HEIGHT);
		double unit = Math.min(room, Math.max(SMALLEST, guiScale));
		int dot = Math.max(1, (int) Math.round(unit * 2 / 3));
		return new Fit(unit, dot, (int) (width - WIDTH * unit) / 2, (int) (height - HEIGHT * unit) / 2);
	}

	/** Where this part of the window begins on the screen. */
	int x(Area part) {
		return (int) Math.round(left + part.x() * unit);
	}

	int y(Area part) {
		return (int) Math.round(top + part.y() * unit);
	}

	/** How many pixels of a letter make one unit. */
	double dotsPerUnit() {
		return unit / dot;
	}
}
