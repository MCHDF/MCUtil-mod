package io.github.mchdf.mcutil.client.boss;

import io.github.mchdf.mcutil.net.Wire;

/** What a boss's bar looks like and what it says. For nearly every boss that is a {@link Skin}. */
interface Look {
	/** Paints one bar, every time anew from nothing. */
	interface Brush {
		/** {@code t} is the bar's own time, see {@link Moment#now}. */
		void paint(double t, Moment s);
	}

	/** Gets ready to paint a bar on this sheet. */
	Brush brush(Sheet on, boolean awakened);

	/** What is written around the bar at this moment. */
	Words words(Wire.Boss boss, Moment s);

	/** Pixels from the bar's left end to the outermost one of the face, which may lie in the margin. */
	int faceLeft(boolean awakened);

	/** How many milliseconds after the boss's death the words begin to go. */
	default double wordsStay(boolean awake) {
		return 300;
	}

	/** How many milliseconds after it the bar begins to fall apart. */
	default double barStays(boolean awake) {
		return 500;
	}
}
